package com.printium.consign.ui
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.printium.consign.data.*
import com.printium.consign.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.util.UUID

class FinanceViewModel(private val core:CoreRepository,private val reads:FinanceReadRepository,private val journal:FinanceOperationJournal,private val pdf:ReceiptPdfWriter):ViewModel(){
    private val mutable=MutableStateFlow(FinanceState())
    val state=mutable.asStateFlow()
    private var job:Job?=null
    private var generation=0L
    private var draftKey:List<Any?>?=null
    private var draftOp:String?=null
    private fun message(e:Exception)=if(e is RuleViolation)failureMessage(e.failure) else "Não foi possível concluir. Confira os dados e tente novamente."
    private fun load(block:suspend()->Unit){
        val g=++generation;job?.cancel();mutable.update{it.copy(loading=true,message=null)}
        job=viewModelScope.launch{try{core.initialize();block()}catch(e:CancellationException){throw e}catch(e:Exception){mutable.update{it.copy(message=message(e))}}finally{if(g==generation)mutable.update{it.copy(loading=false)}}}
    }
    fun list(f:FinanceFilter=FinanceFilter())=load{
        recover()
        mutable.update{it.copy(filter=f)}
        reads.visits(f).collect{rows->mutable.update{it.copy(visits=rows,loading=false)}}
    }
    fun select(id:String,done:(Boolean)->Unit)=load{
        val d=reads.draft(id)
        val settlement=reads.settlementForVisit(id)
        if(settlement!=null){mutable.update{it.copy(detail=reads.detail(settlement),draft=null,preview=null)};done(true)}
        else{mutable.update{it.copy(draft=d,detail=null,preview=null)};done(false)}
    }
    fun review(id:String,done:()->Unit)=load{mutable.update{it.copy(preview=reads.review(id))};done()}
    fun detail(id:String)=load{mutable.update{it.copy(detail=reads.detail(id))}}
    fun receipt(id:String,done:()->Unit)=load{mutable.update{it.copy(receipt=reads.receipt(id))};done()}
    private suspend fun recover(){
        val i=journal.read()?:run{mutable.update{it.copy(pending=null)};return}
        val a=reads.audit(i.op)
        if(a!=null){journal.clear(i.op);mutable.update{it.copy(pending=null,message="Operação anterior confirmada: "+a.resultRef)}}
        else mutable.update{it.copy(pending=i,message="Confirmação anterior pendente. Reconfirme os mesmos dados ou descarte a intenção.")}
    }
    fun discardPending(){
        if(mutable.value.busy)return
        viewModelScope.launch{mutable.update{it.copy(busy=true)}
            try{val i=journal.read();if(i!=null){val a=reads.audit(i.op);journal.clear(i.op);mutable.update{it.copy(pending=null,message=if(a==null)"Intenção descartada, sem alteração financeira." else "Operação já registrada: "+a.resultRef)}}}
            catch(e:CancellationException){throw e}catch(e:Exception){mutable.update{it.copy(message=message(e))}}finally{mutable.update{it.copy(busy=false)}}
        }
    }
    private fun write(block:suspend()->Unit){
        if(mutable.value.busy)return
        mutable.update{it.copy(busy=true,message=null)}
        viewModelScope.launch{try{block()}catch(e:CancellationException){throw e}catch(e:Exception){mutable.update{it.copy(message=message(e))}}finally{mutable.update{it.copy(busy=false)}}}
    }
    fun save(d:VisitDraft,edits:List<CountEdit>,tax:Long)=write{
        val key=listOf(d.visit.id,d.visit.draftRevision,d.visit.stockRevision,edits,tax)
        if(key!=draftKey){draftKey=key;draftOp=UUID.randomUUID().toString()}
        when(val r=core.saveCountDraft(requireNotNull(draftOp),d.visit.id,d.visit.draftRevision,d.visit.stockRevision,edits,tax)){
            is OperationResult.Success->{draftKey=null;draftOp=null;mutable.update{it.copy(draft=reads.draft(d.visit.id),preview=null,message="Rascunho salvo.")}}
            is OperationResult.Rejected->mutable.update{it.copy(message=failureMessage(r.failure))}
        }
    }
    fun refresh(d:VisitDraft,reason:String)=write{
        when(val r=core.refreshVisit(UUID.randomUUID().toString(),d.visit.id,reason)){
            is OperationResult.Success->mutable.update{it.copy(draft=reads.draft(d.visit.id),preview=null,message="Contagem reiniciada.")}
            is OperationResult.Rejected->mutable.update{it.copy(message=failureMessage(r.failure))}
        }
    }
    private fun irreversible(kind:String,target:String,fields:List<String>,action:suspend(String)->OperationResult,done:suspend(String)->Unit)=write{
        val digest=FinanceRules.fingerprint(listOf(kind,target)+fields)
        val intent=journal.begin(kind,target,digest);mutable.update{it.copy(pending=intent)}
        val prior=reads.audit(intent.op)
        if(prior!=null){journal.clear(intent.op);mutable.update{it.copy(pending=null)};done(prior.resultRef)}
        else when(val r=action(intent.op)){
            is OperationResult.Success->{journal.clear(intent.op);mutable.update{it.copy(pending=null,message="Operação registrada.")};done(r.reference)}
            is OperationResult.Rejected->{if(r.failure==Failure.STORAGE_FAILURE){val found=reads.audit(intent.op);if(found!=null){journal.clear(intent.op);mutable.update{it.copy(pending=null)};done(found.resultRef)}else mutable.update{it.copy(message="Resultado incerto. Confira a intenção pendente antes de repetir.")}}else{journal.clear(intent.op);mutable.update{it.copy(pending=null,message=if(r.failure==Failure.EXCESS_CONFIRMATION)"Confirme o valor excedente." else failureMessage(r.failure))}}}
        }
    }
    fun close(p:SettlementPreview,done:()->Unit)=irreversible("CLOSE",p.draft.visit.id,listOf(p.fingerprint),{core.confirmSettlement(it,p.draft.visit.id,p.fingerprint)}){id->mutable.update{it.copy(detail=reads.detail(id),preview=null)};done()}
    fun pay(d:FinanceDetail,amount:Long,method:String,reference:String,excess:Boolean,done:()->Unit)=irreversible("PAYMENT",d.settlement.id,listOf(d.fingerprint,amount.toString(),method,reference,excess.toString()),{core.confirmPayment(it,d.settlement.id,d.fingerprint,amount,method,reference,excess)}){mutable.update{it.copy(detail=reads.detail(d.settlement.id))};done()}
    fun reverse(d:FinanceDetail,payment:String,reason:String)=irreversible("REVERSE",d.settlement.id,listOf(d.fingerprint,payment,reason),{core.confirmReversal(it,d.settlement.id,payment,d.fingerprint,reason)}){mutable.update{it.copy(detail=reads.detail(d.settlement.id))}}
    fun cancel(d:FinanceDetail,returned:Boolean,reason:String)=irreversible("CANCEL",d.settlement.id,listOf(d.fingerprint,returned.toString(),reason),{core.confirmCancellation(it,d.settlement.id,d.fingerprint,returned,reason)}){mutable.update{it.copy(detail=reads.detail(d.settlement.id))}}
    fun export(r:ReceiptSnapshot,uri:Uri)=write{pdf.export(r,uri);mutable.update{it.copy(message="PDF salvo.")}}
}
