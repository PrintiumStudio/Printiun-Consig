package com.printium.consign.ui

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.printium.consign.data.*
import com.printium.consign.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

class XmlImportViewModel(private val core:CoreRepository,private val reads:XmlImportReadRepository):ViewModel(){
    private val mutable=MutableStateFlow(XmlImportState())
    val state=mutable.asStateFlow()
    fun begin(mode:XmlInventoryMode,standId:String?=null,visitId:String?=null){
        if(!mutable.value.busy)mutable.value=XmlImportState(mode,standId,visitId)
    }
    fun discard(){if(!mutable.value.busy)mutable.value=XmlImportState()}
    private fun run(block:suspend()->Unit){
        if(mutable.value.busy)return
        mutable.update{it.copy(busy=true,message=null)}
        viewModelScope.launch{
            try{block()}catch(e:CancellationException){throw e}catch(e:RuleViolation){mutable.update{it.copy(message=failureMessage(e.failure))}}
            catch(_:Exception){mutable.update{it.copy(message="XML ou dados inválidos. Confira o arquivo, o expositor e as quantidades.")}}
            finally{mutable.update{it.copy(busy=false)}}
        }
    }
    private fun display(snap:XmlImportSnapshot){
        val edits=snap.rows.map{r->XmlReviewRow(r.item.sku.orEmpty(),r.item.quantity.toString(),
            r.product?.priceCents?.toString()?:r.item.priceCents?.toString().orEmpty(),
            if(r.product==null)XmlStockSource.DECLARED_PHYSICAL_RECEIPT else XmlStockSource.EXISTING_CENTRAL,
            target=r.item.targetQty?.toString().orEmpty())}
        mutable.update{it.copy(snapshot=snap,edits=edits,completed=snap.prior!=null,message=snap.prior?.let{a->"Importação já registrada: "+a.resultRef})}
    }
    fun load(resolver:ContentResolver,uri:Uri)=run{
        val s=mutable.value
        mutable.update{it.copy(snapshot=null,edits=emptyList(),completed=false,reason="")}
        val doc=XmlDocumentReader.read(resolver,uri)
        require(doc.mode==s.mode)
        display(reads.snapshot(doc,s.standId,s.visitId))
    }
    fun edit(i:Int,value:XmlReviewRow){
        if(!mutable.value.busy&&!mutable.value.completed)mutable.update{s->s.copy(edits=s.edits.mapIndexed{j,r->if(i==j)value else r})}
    }
    fun reason(value:String){if(!mutable.value.busy)mutable.update{it.copy(reason=value.take(200))}}
    fun mapSkus()=run{
        val s=mutable.value
        val snap=requireNotNull(s.snapshot)
        require(!s.completed)
        val mapped=snap.document.items.zip(s.edits).map{(item,e)->item.copy(sku=CatalogRules.sku(e.sku))}
        val doc=XmlImportRules.document(snap.document.mode,snap.document.importId,snap.document.standCode,snap.document.capturedAt,mapped)
        display(reads.snapshot(doc,s.standId,s.visitId))
    }
    private fun rows(s:XmlImportState):List<Pair<XmlResolvedRow,XmlReviewRow>>{
        val snap=requireNotNull(s.snapshot)
        require(!s.completed&&snap.rows.size==s.edits.size)
        val pairs=snap.rows.zip(s.edits)
        require(pairs.all{(r,e)->e.reviewed&&r.item.sku==CatalogRules.sku(e.sku)})
        return pairs
    }
    fun confirmInitial(done:(String)->Unit)=run{
        val s=mutable.value;val snap=requireNotNull(s.snapshot)
        require(s.mode==XmlInventoryMode.INITIAL_INVENTORY)
        val lines=rows(s).map{(r,e)->
            val p=r.product
            val draft=if(p!=null)CatalogDraft(p.skuNormalized,p.name,p.category,p.variant,p.priceCents,p.costCents,p.reorderPointQty,p.active)
            else CatalogDraft(CatalogRules.sku(e.sku),r.item.description,r.item.category,r.item.variant,XmlImportRules.number(e.price,CatalogRules.MAX_CENTS))
            XmlInitialLine(draft,p?.id,p?.catalogRevision,XmlImportRules.number(e.quantity),e.source,true,true)
        }
        val result=core.importInitialXml(XmlInitialRequest(snap.document.importId,snap.stand.id,snap.stand.normalizedCode,snap.centralRevision,snap.standRevision,snap.stand.capacity,lines,s.reason))
        finish(result){done(snap.stand.id)}
    }
    fun confirmCount(done:(String)->Unit)=run{
        val s=mutable.value;val snap=requireNotNull(s.snapshot);val visit=requireNotNull(snap.visit)
        require(s.mode==XmlInventoryMode.COUNT_REVIEW)
        val lines=rows(s).map{(r,e)->
            val p=requireNotNull(r.product);val c=requireNotNull(r.count)
            val edit=CountEdit(p.id,XmlImportRules.number(e.quantity),XmlImportRules.number(e.sold),XmlImportRules.number(e.lost),
                XmlImportRules.number(e.damaged),XmlImportRules.number(e.returned),c.draftDiscountCents)
            XmlImportRules.classify(c.expectedQty,edit.counted,edit.sold,edit.lost,edit.damaged,edit.returned)
            XmlCountLine(edit,p.catalogRevision,true)
        }
        val result=core.importCountXml(XmlCountRequest(snap.document.importId,snap.stand.id,visit.visit.id,visit.visit.draftRevision,visit.visit.stockRevision,lines,s.reason))
        finish(result){done(visit.visit.id)}
    }
    fun replenish(done:(String,Map<String,Long>)->Unit)=run{
        val s=mutable.value;val snap=requireNotNull(s.snapshot)
        require(s.mode==XmlInventoryMode.REPLENISHMENT_PLAN&&!snap.open)
        val targets=rows(s).associate{(r,e)->val p=requireNotNull(r.product);require(p.active);p.id to XmlImportRules.number(e.target)}
        require(targets.size==snap.rows.size)
        mutable.update{it.copy(completed=true,message="Metas revisadas; nenhuma transferência registrada.")}
        done(snap.stand.id,targets)
    }
    private fun finish(result:OperationResult,done:()->Unit){
        when(result){
            is OperationResult.Success->{mutable.update{it.copy(completed=true,message="Registrado: "+result.reference)};done()}
            is OperationResult.Rejected->mutable.update{it.copy(message=failureMessage(result.failure))}
        }
    }
}
