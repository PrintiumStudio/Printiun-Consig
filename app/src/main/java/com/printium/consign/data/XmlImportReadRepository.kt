package com.printium.consign.data

import androidx.room.withTransaction
import com.printium.consign.domain.*

data class XmlResolvedRow(val item:XmlInventoryItem,val product:Product?,val centralQty:Long,val standQty:Long,val count:CountLine?)
data class XmlImportSnapshot(val document:XmlInventoryDocument,val stand:Stand,val merchant:Merchant,val centralRevision:Long,
    val standRevision:Long,val occupied:Long,val open:Boolean,val visit:VisitDraft?,val rows:List<XmlResolvedRow>,val prior:AuditEvent?)
class XmlImportReadRepository(private val db:ConsignDatabase){
    private val dao=db.coreDao()
    suspend fun snapshot(doc:XmlInventoryDocument,standId:String?,visitId:String?):XmlImportSnapshot=db.withTransaction{
        val s=dao.standByCode(doc.standCode)?:throw RuleViolation(Failure.NOT_FOUND)
        require(standId==null||standId==s.id)
        val m=requireNotNull(dao.merchant(s.merchantId))
        require(s.active&&m.active)
        val loc=requireNotNull(dao.standLocation(s.id))
        val open=dao.standOpenVisits(s.id)>0
        val draft=if(doc.mode==XmlInventoryMode.COUNT_REVIEW){
            val v=FinanceReadRepository(db).draftUnsafe(requireNotNull(visitId))
            require(v.stand.id==s.id)
            v
        }else null
        val prior=if(doc.mode!=XmlInventoryMode.REPLENISHMENT_PLAN)
            dao.audit(XmlImportRules.operationId(doc.importId,doc.mode,s.id,visitId.orEmpty())) else null
        val rows=doc.items.map{item->
            val p=item.sku?.let{dao.productBySku(it)}
            XmlResolvedRow(item,p,p?.let{dao.balance(CoreRepository.CENTRAL,it.id)}?:0,p?.let{dao.balance(loc.id,it.id)}?:0,
                draft?.rows?.firstOrNull{it.product.id==p?.id}?.count)
        }
        XmlImportSnapshot(doc,s,m,dao.revision(CoreRepository.CENTRAL),dao.revision(loc.id),
            StandRules.total(dao.balances(loc.id).map{it.qty}),open,draft,rows,prior)
    }
}
