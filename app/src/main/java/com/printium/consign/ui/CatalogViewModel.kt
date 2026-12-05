package com.printium.consign.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.printium.consign.data.*
import com.printium.consign.domain.*
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

class CatalogViewModel(private val core:CoreRepository,private val reads:CatalogReadRepository,
    val photos:PhotoStore):ViewModel() {
    private val mutable=MutableStateFlow(CatalogState())
    val state=mutable.asStateFlow()
    private var listing:Job?=null
    private var detail:Job?=null
    private var pendingKey:List<Any?>?=null
    private var pendingOp:String?=null
    init { filter(CatalogFilter());viewModelScope.launch { try { photos.cleanup() } catch(e:CancellationException){throw e} catch(_:Exception){} } }
    fun filter(value:CatalogFilter) {
        listing?.cancel()
        mutable.update { it.copy(filter=value,loading=true,error=null) }
        listing=viewModelScope.launch {
            try {
                core.initialize()
                reads.catalog(value).collect { rows->mutable.update { it.copy(items=rows,loading=false,error=null) } }
            } catch(e:CancellationException){throw e} catch(_:Exception){mutable.update { it.copy(loading=false,error="Não foi possível consultar o catálogo.") }}
        }
    }
    fun select(id:String,ledgerFilter:LedgerFilter=LedgerFilter()) {
        detail?.cancel()
        mutable.update { it.copy(selectedId=id,detailLoading=true,detailError=null,product=null,photo=null,balances=emptyList(),ledger=emptyList(),ledgerFilter=ledgerFilter) }
        detail=viewModelScope.launch {
            try {
                combine(reads.product(id),reads.balances(id),reads.ledger(id,ledgerFilter)){ p,b,l->Triple(p,b,l) }
                    .collect { (p,b,l)->
                        InventoryRules.total(b.map{it.qty})
                        val photo=p?.photoId?.let { reads.photo(it) }
                        mutable.update { it.copy(product=p,balances=b,ledger=l,photo=photo,detailLoading=false,detailError=if(p==null)"Produto não encontrado." else null) }
                    }
            }catch(e:CancellationException){throw e}catch(_:Exception){mutable.update { it.copy(detailLoading=false,detailError="Não foi possível consultar o produto ou saldo.") }}
        }
    }
    private fun write(key:List<Any?>,action:suspend (String)->OperationResult,onSuccess:()->Unit={}) {
        if(mutable.value.busy)return
        if(pendingKey!=key){pendingKey=key;pendingOp=UUID.randomUUID().toString()}
        val op=requireNotNull(pendingOp)
        mutable.update { it.copy(busy=true,message=null) }
        viewModelScope.launch {
            try {
                when(val result=action(op)){
                    is OperationResult.Success->{pendingKey=null;pendingOp=null;mutable.update{it.copy(message="Operação registrada.")};onSuccess()}
                    is OperationResult.Rejected->mutable.update{it.copy(message=failureMessage(result.failure))}
                }
            }catch(e:CancellationException){throw e}catch(_:Exception){mutable.update{it.copy(message="Não foi possível registrar. Confira a imagem e os dados; tente novamente.")}}
            finally { mutable.update{it.copy(busy=false)} }
        }
    }
    fun save(old:Product?,input:EditorInput,uri:Uri?,remove:Boolean,done:()->Unit) {
        val draft=try{input.draft(old)}catch(_:IllegalArgumentException){mutable.update{it.copy(message="Confira os valores do produto.")};return}
        write(listOf("save",old?.id,old?.catalogRevision,draft,uri?.toString(),remove),{op->
            photos.withSelected(uri){ photo->
                if(old==null)core.createCatalogProduct(op,draft,photo)
                else core.editCatalogProduct(op,old.id,old.catalogRevision,draft,photo,remove)
            }
        },done)
    }
    fun activate(p:Product,active:Boolean)=write(listOf("active",p.id,p.catalogRevision,active),
        {core.setCatalogActive(it,p.id,p.catalogRevision,active)})
    fun produce(p:Product,qty:Long)=write(listOf("produce",p.id,qty),{core.produce(it,p.id,qty)})
    fun reconcile(p:Product,expected:Long,counted:Long,why:String)=write(listOf("adjust",p.id,expected,counted,why),
        {core.reconcileCentral(it,p.id,expected,counted,why)})
    fun clearMessage(){mutable.update{it.copy(message=null)}}
}
