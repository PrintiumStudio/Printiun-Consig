package com.printium.consign.data
import androidx.room.withTransaction
import com.printium.consign.domain.*

class FinanceReadRepository(private val db:ConsignDatabase,private val clock:()->Long=System::currentTimeMillis){
    private val dao=db.coreDao()
    fun list(f:FinanceFilter){
        require(f.page>=0 && f.status in setOf("ALL","OPEN","CLOSED","CANCELLED","REVERSED"));SettlementRules.period(f.start,f.end)
    }
    fun visits(f:FinanceFilter):kotlinx.coroutines.flow.Flow<List<VisitSummary>>{
        list(f);return dao.observeFinanceVisits(CatalogRules.like(f.query),f.status,f.merchantId,f.standId,f.start,f.end,f.page.toLong()*50)
    }
    internal suspend fun draftUnsafe(id:String):VisitDraft{
        val v=dao.visit(id)?:throw RuleViolation(Failure.NOT_FOUND)
        val s=requireNotNull(dao.stand(v.standId));val m=requireNotNull(dao.merchant(s.merchantId));val loc=requireNotNull(dao.standLocation(s.id))
        FinanceRules.bounded(dao.countLineCount(id))
        return VisitDraft(v,m,s,dao.counts(id).map{DraftRow(it,requireNotNull(dao.product(it.productId)))},dao.revision(loc.id))
    }
    suspend fun draft(id:String)=db.withTransaction{draftUnsafe(id)}
    internal suspend fun reviewUnsafe(id:String):SettlementPreview{
        val d=draftUnsafe(id);require(d.visit.status=="OPEN")
        if(d.stale)throw RuleViolation(Failure.STALE_REVISION)
        if(d.rows.any{!CountDraftRules.ready(it.count)})throw RuleViolation(Failure.UNRESOLVED_COUNT)
        val t=SettlementRules.totals(d.rows.filter{it.count.soldQty>0}.map{SettlementRules.Line(it.count.soldQty,it.product.priceCents,it.count.draftDiscountCents,it.product.costCents)},d.merchant.commissionBps,d.visit.draftTaxCents)
        val v=d.visit;val m=d.merchant;val s=d.stand
        val f=listOf(v.id,v.periodStart,v.periodEnd,v.status,v.stockRevision.toString(),v.draftRevision.toString(),v.draftTaxCents.toString(),m.id,m.name,m.commissionBps.toString(),m.active.toString(),s.id,s.normalizedCode,s.active.toString(),s.capacity.toString())+d.rows.flatMap{r->
            val c=r.count;val p=r.product
            listOf(c.productId,c.expectedQty,c.countedQty,c.soldQty,c.lostQty,c.damagedQty,c.returnedQty,c.unresolvedQty,c.draftDiscountCents,p.catalogRevision,p.skuNormalized,p.name,p.priceCents,p.costCents,p.active).map{it.toString()}
        }+listOf(t.gross,t.discounts,t.net,t.tax,t.commission,t.due,t.productionCost).map{it.toString()}
        return SettlementPreview(d,t,FinanceRules.fingerprint(f))
    }
    suspend fun review(id:String)=db.withTransaction{reviewUnsafe(id)}
    internal suspend fun detailUnsafe(id:String):FinanceDetail{
        val s=dao.settlement(id)?:throw RuleViolation(Failure.NOT_FOUND);val v=requireNotNull(dao.visit(s.visitId))
        FinanceRules.bounded(dao.paymentCount(id));FinanceRules.bounded(dao.saleLineCount(id))
        val payments=dao.payments(id).sortedBy{it.id};val sales=dao.sales(id)
        val received=FinanceRules.received(payments);val balance=Money.balance(if(s.status=="REVERSED")0 else s.printiumDueCents,received)
        val f=FinanceRules.fingerprint(listOf(s.id,s.status,s.printiumDueCents.toString(),received.toString())+payments.flatMap{listOf(it.id,it.amountCents.toString(),it.method,it.paidAt.toString(),it.reference,it.reversalOf.orEmpty())})
        return FinanceDetail(s,v,sales,payments,received,balance,f)
    }
    suspend fun detail(id:String)=db.withTransaction{detailUnsafe(id)}
    suspend fun settlementForVisit(id:String)=db.withTransaction{dao.settlementByVisit(id)?.id}
    suspend fun audit(op:String)=db.withTransaction{dao.audit(op)}
    suspend fun receipt(id:String)=db.withTransaction{
        val d=detailUnsafe(id);val s=d.settlement
        ReceiptSnapshot(s.id,s.periodStart,s.periodEnd,s.merchantNameSnapshot,s.standCodeSnapshot,s.status,s.confirmedAt,clock(),s.commissionBps,s.grossCents,s.adjustmentCents,s.taxCents,s.commissionCents,s.printiumDueCents,d.received,d.balance,
        d.sales.map{PublicSale(it.skuSnapshot,it.nameSnapshot,it.qty,it.priceCents,it.discountCents,it.netCents)},
        d.payments.map{PublicPayment(it.id,it.amountCents,it.method,it.paidAt,it.reversalOf)})
    }
}
