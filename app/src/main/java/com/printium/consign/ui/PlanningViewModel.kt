package com.printium.consign.ui
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.printium.consign.data.*
import com.printium.consign.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

class PlanningViewModel(private val core:CoreRepository,private val reads:PlanningReadRepository,private val journal:PlanningOperationJournal):ViewModel(){
    private val mutable=MutableStateFlow(PlanningState())
    val state=mutable.asStateFlow()
    private var job:Job?=null
    private var generation=0L
    private fun error(e:Exception)=if(e is RuleViolation)message(e.failure) else "Dados inválidos ou indisponíveis. Atualize e confira os limites."
    private fun message(f:Failure)=when(f){Failure.OPEN_VISIT->"Visita aberta: finalize a contagem antes de movimentar.";Failure.STALE_REVISION->"Dados alterados. Atualize e revise novamente.";Failure.CAPACITY->"Capacidade insuficiente.";Failure.INSUFFICIENT_STOCK->"Estoque insuficiente.";Failure.PLANNING_LIMIT->"Limite de dados atingido; reduza a janela ou seleção.";else->failureMessage(f)}
    private fun load(block:suspend()->Unit){
        if(mutable.value.busy)return
        val g=++generation;job?.cancel();mutable.update{it.copy(loading=true,message=null)}
        job=viewModelScope.launch{try{core.initialize();block()}catch(e:CancellationException){throw e}catch(e:Exception){mutable.update{it.copy(message=error(e))}}finally{if(g==generation)mutable.update{it.copy(loading=false)}}}
    }
    fun home(page:Int=0)=load{
        val rows=reads.stands(page);val f=mutable.value.filter?:RankingFilter(reads.defaultWindow())
        mutable.update{it.copy(stands=rows,standPage=page,filter=f,preview=null)}
        recover()
    }
    private suspend fun recover(){
        val i=journal.read()
        if(i==null){mutable.update{it.copy(pending=null)};return}
        val a=reads.audit(i.op)
        if(a!=null){journal.clear(i.op);mutable.update{it.copy(pending=null,message="Operação anterior confirmada: "+a.resultRef)}}
        else mutable.update{it.copy(pending=i,message="Intenção pendente. Reconfirme os mesmos dados ou descarte explicitamente.")}
    }
    fun discard(){
        if(mutable.value.busy)return
        write{val i=journal.read();if(i!=null){val a=reads.audit(i.op);journal.clear(i.op);mutable.update{it.copy(pending=null,message=if(a==null)"Intenção descartada, sem alteração." else "Operação já registrada: "+a.resultRef)}}}
    }
    fun rank(f:RankingFilter?=null)=load{
        val filter=f?:mutable.value.filter?:RankingFilter(reads.defaultWindow())
        val ranks=reads.ranking(filter);mutable.update{it.copy(filter=filter,ranks=ranks)}
    }
    fun window(days:Int,includeToday:Boolean)=rank((mutable.value.filter?:RankingFilter(reads.defaultWindow())).copy(window=reads.defaultWindow(days,includeToday),page=0))
    fun stand(id:String,w:PlanningWindow?=null,done:()->Unit={})=load{
        val s=reads.standSnapshot(id,w?:mutable.value.filter?.window?:reads.defaultWindow())
        val rows=ReplenishmentRules.plan(s,s.horizon,20,emptyMap())
        mutable.update{it.copy(snapshot=s,horizon=s.horizon,buffer=20,targets=emptyMap(),replenishment=rows,candidates=RotationRules.candidates(s),preview=null)}
        done()
    }
    fun targets(horizon:Int,buffer:Int,targets:Map<String,Long>)=load{
        val old=requireNotNull(mutable.value.snapshot)
        val s=reads.standSnapshot(old.stand.id,old.window)
        val rows=ReplenishmentRules.plan(s,horizon,buffer,targets)
        mutable.update{it.copy(snapshot=s,horizon=horizon,buffer=buffer,targets=targets,replenishment=rows,candidates=RotationRules.candidates(s),preview=null)}
    }
    fun production(ids:List<String>,horizon:Int,buffer:Int,reserves:Map<String,Long>)=load{
        val w=mutable.value.filter?.window?:reads.defaultWindow()
        val s=mutable.value.snapshot
        val manual=if(s!=null&&s.stand.id in ids)mapOf(s.stand.id to mutable.value.targets)else emptyMap()
        val plan=reads.productionNeed(ids,w,horizon,buffer,manual,reserves)
        mutable.update{it.copy(production=plan,products=reads.productionProducts(),preview=null)}
    }
    fun productionProducts()=load{mutable.update{it.copy(products=reads.productionProducts(),preview=null)}}
    fun preview(r:PlanRequest,done:()->Unit)=load{mutable.update{it.copy(preview=reads.preview(r))};done()}
    fun history(page:Int=0)=load{mutable.update{it.copy(history=reads.history(page),historyPage=page,movements=emptyList())}}
    fun historyDetail(ref:String)=load{mutable.update{it.copy(movements=reads.movements(ref))}}
    private fun write(block:suspend()->Unit){
        if(mutable.value.busy)return
        job?.cancel();mutable.update{it.copy(busy=true,loading=false,message=null)}
        viewModelScope.launch{try{block()}catch(e:CancellationException){throw e}catch(e:Exception){mutable.update{it.copy(message=error(e))}}finally{mutable.update{it.copy(busy=false)}}}
    }
    fun confirm(p:PlanPreview,done:()->Unit)=write{
        val r=p.request;val digest=PlanningFingerprint.digest(r,listOf(p.fingerprint))
        val intent=journal.begin(r.kind,r.standId.ifEmpty{CoreRepository.CENTRAL},digest)
        mutable.update{it.copy(pending=intent)}
        val prior=reads.audit(intent.op)
        val result=if(prior!=null)OperationResult.Success(prior.resultRef,true)else when(r.kind){
            "REPLENISH"->core.confirmReplenishment(intent.op,p.fingerprint,r)
            "ROTATION"->core.confirmRotation(intent.op,p.fingerprint,r)
            else->core.confirmProduction(intent.op,p.fingerprint,r)
        }
        when(result){
            is OperationResult.Success->{journal.clear(intent.op);mutable.update{it.copy(pending=null,preview=null,history=reads.history(),historyPage=0,movements=reads.movements(result.reference),message="Registrado: "+result.reference)};done()}
            is OperationResult.Rejected->{
                if(result.failure!=Failure.STORAGE_FAILURE){journal.clear(intent.op);mutable.update{it.copy(pending=null)}}
                mutable.update{it.copy(message=message(result.failure))}
            }
        }
    }
}
