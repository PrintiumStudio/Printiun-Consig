package com.printium.consign.domain

import com.printium.consign.data.*

data class CountEdit(val productId:String,val counted:Long,val sold:Long,val lost:Long,val damaged:Long,val returned:Long,val discount:Long=0)
data class DraftRow(val count:CountLine,val product:Product)
data class FinanceFilter(val query:String="",val status:String="ALL",val start:String="0000-01-01",val end:String="9999-12-31",val merchantId:String="",val standId:String="",val page:Int=0)
data class VisitSummary(val id:String,val standId:String,val merchantId:String,val merchantName:String,val standCode:String,val periodStart:String,val periodEnd:String,val status:String,val settlementId:String?)
data class VisitDraft(val visit:Visit,val merchant:Merchant,val stand:Stand,val rows:List<DraftRow>,val currentStockRevision:Long){
    val stale:Boolean get()=visit.stockRevision!=currentStockRevision
}
data class SettlementPreview(val draft:VisitDraft,val totals:SettlementRules.Totals,val fingerprint:String)
data class FinanceDetail(val settlement:Settlement,val visit:Visit,val sales:List<SaleLine>,val payments:List<Payment>,val received:Long,val balance:Long,val fingerprint:String)
data class PublicSale(val sku:String,val name:String,val qty:Long,val price:Long,val discount:Long,val net:Long)
data class PublicPayment(val id:String,val amount:Long,val method:String,val timestamp:Long,val reversedOriginal:String?)
data class ReceiptSnapshot(val id:String,val start:String,val end:String,val merchantName:String?,val standCode:String?,val status:String,val confirmedAt:Long,val issuedAt:Long,val bps:Int,val gross:Long,val discount:Long,val tax:Long,val commission:Long,val due:Long,val received:Long,val balance:Long,val sales:List<PublicSale>,val payments:List<PublicPayment>)
