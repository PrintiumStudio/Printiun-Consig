package com.printium.consign.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.printium.consign.data.*
import com.printium.consign.domain.*
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

class OperationsViewModel(private val core:CoreRepository,private val reads:MerchantReadRepository):ViewModel(){
    private val mutable=MutableStateFlow(OperationsState())
    val state=mutable.asStateFlow()
    private var readJob:Job?=null
    private var pendingKey:List<Any?>?=null
    private var pendingOp:String?=null
    private fun load(action:suspend ()->Unit){
        readJob?.cancel()
        mutable.update{it.copy(loading=true,message=null)}
        readJob=viewModelScope.launch{
            try{core.initialize();action()}catch(e:CancellationException){throw e}catch(_:Exception){mutable.update{it.copy(message="Não foi possível consultar. Tente novamente.")}}finally{mutable.update{it.copy(loading=false)}}
        }
    }
    fun list(f:MerchantFilter=MerchantFilter())=load{
        mutable.update{it.copy(filter=f)}
        reads.merchants(f).collect{rows->mutable.update{it.copy(merchants=rows,loading=false)}}
    }
    fun merchant(id:String,page:Int=0)=load{
        mutable.update{it.copy(merchant=null,stands=emptyList())}
        combine(reads.merchant(id),reads.stands(id,page)){m,s->m to s}.collect{(m,s)->mutable.update{it.copy(merchant=m,stands=s,loading=false)}}
    }
    fun stand(id:String,page:Int=0)=load{
        mutable.update{it.copy(stand=null,location=null,stock=emptyList(),visits=emptyList(),ledger=emptyList())}
        val loc=requireNotNull(reads.location(id))
        combine(reads.stand(id),reads.visits(id,page),reads.ledger(loc.id,page)){s,v,l->Triple(s,v,l)}.collect{(s,v,l)->
            val stock=reads.stock(loc.id,page)
            mutable.update{it.copy(stand=s,location=loc,visits=v,ledger=l,stock=stock,loading=false)}
        }
    }
    fun deliveryOptions(page:Int=0)=load{mutable.update{it.copy(options=reads.options(page),preview=null,loading=false)}}
    fun preview(from:String,to:String,page:Int=0)=load{mutable.update{it.copy(preview=reads.preview(from,to,page),loading=false)}}
    fun schedule(page:Int=0)=load{mutable.update{it.copy(schedule=reads.schedule(page),loading=false)}}
    fun clear(){mutable.update{it.copy(message=null)}}
    private fun write(key:List<Any?>,action:suspend(String)->OperationResult,done:()->Unit){
        if(mutable.value.busy)return
        if(key!=pendingKey){pendingKey=key;pendingOp=UUID.randomUUID().toString()}
        val op=requireNotNull(pendingOp)
        mutable.update{it.copy(busy=true,message=null)}
        viewModelScope.launch{
            try{when(val r=action(op)){
                is OperationResult.Success->{pendingKey=null;pendingOp=null;mutable.update{it.copy(message="Operação registrada.")};done()}
                is OperationResult.Rejected->mutable.update{it.copy(message=failureMessage(r.failure))}
            }}catch(e:CancellationException){throw e}catch(_:Exception){mutable.update{it.copy(message="Confira os dados e tente novamente.")}}finally{mutable.update{it.copy(busy=false)}}
        }
    }
    fun saveMerchant(old:Merchant?,d:MerchantDraft,done:()->Unit)=write(listOf("merchant",old,d),{if(old==null)core.createMerchant(it,d.name,d.commissionBps,d.visitDay,d.contact,d.address)else core.editMerchant(it,old,d)},done)
    fun merchantActive(m:Merchant,active:Boolean)=write(listOf("merchantActive",m,active),{core.setMerchantActive(it,m,active)},{merchant(m.id)})
    fun saveStand(merchantId:String,old:Stand?,d:StandDraft,done:()->Unit)=write(listOf("stand",merchantId,old,d),{if(old==null)core.createStand(it,merchantId,d.code,d.capacity,d.installedDate)else core.editStand(it,old,d)},done)
    fun standActive(s:Stand,active:Boolean)=write(listOf("standActive",s,active),{core.setStandActive(it,s,active)},{stand(s.id)})
    fun deliver(p:DeliveryPreview,lines:List<TransferLine>,reason:String,done:()->Unit)=write(listOf("delivery",p.from.id,p.to.id,p.fromRevision,p.toRevision,lines.sortedBy{it.productId},reason),{core.transferBatch(it,p.from.id,p.to.id,p.fromRevision,p.toRevision,lines,reason)},done)
    fun open(s:Stand,start:String,end:String)=write(listOf("open",s.id,start,end),{core.openVisit(it,s.id,start,end)},{stand(s.id)})
    fun cancel(v:Visit,reason:String)=write(listOf("cancel",v.id,reason),{core.cancelVisit(it,v.id,reason)},{stand(v.standId)})
    fun refresh(v:Visit,reason:String)=write(listOf("refresh",v.id,reason),{core.refreshVisit(it,v.id,reason)},{stand(v.standId)})
}
