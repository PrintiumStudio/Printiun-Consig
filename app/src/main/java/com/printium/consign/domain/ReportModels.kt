package com.printium.consign.domain
import com.printium.consign.data.*

data class ReportFilter(val window:PlanningWindow,val merchantId:String="",val standId:String="",val category:String="")
data class ReportSettlement(val id:String,val merchantId:String,val standId:String,val periodStart:String,val periodEnd:String,val status:String,val visitStatus:String,val commissionBps:Int,val grossCents:Long,val adjustmentCents:Long,val taxCents:Long,val commissionCents:Long,val printiumDueCents:Long,val merchantNameSnapshot:String?,val standCodeSnapshot:String?)
data class ReportSale(val settlementId:String,val productId:String,val skuSnapshot:String,val nameSnapshot:String,val qty:Long,val priceCents:Long,val costCents:Long?,val discountCents:Long,val netCents:Long,val category:String)
data class ReportPayment(val id:String,val settlementId:String,val amountCents:Long,val method:String,val paidAt:Long,val reversalOf:String?)
data class InventoryReportRow(val locationId:String,val label:String,val productId:String,val sku:String,val name:String,val category:String,val active:Boolean,val qty:Long,val central:Boolean,val threshold:Long?)
data class ReportMovement(val id:String,val sku:String,val type:String,val qty:Long,val occurredAt:Long,val referenceId:String,val source:String?,val destination:String?)
data class StandReport(val id:String,val label:String,val merchantId:String,val capacity:Long,val occupied:Long,val active:Boolean,val openVisits:Int)
data class FinanceReportRow(val settlement:ReportSettlement,val qty:Long,val net:Long,val received:Long,val balance:Long,val cost:Long?,val unknownCost:Int)
data class CashTotals(val receipts:Long=0,val reversals:Long=0){val net get()=Money.subtract(receipts,reversals)}
data class DashboardTotals(val qty:Long=0,val gross:Long=0,val discounts:Long=0,val net:Long=0,val tax:Long=0,val commission:Long=0,val due:Long=0,val received:Long=0,val outstanding:Long=0,val excess:Long=0,val cost:Long?=0,val unknownCost:Int=0,val unpaid:Int=0,val partial:Int=0,val paid:Int=0,val overpaid:Int=0)
data class StockTotals(val central:Long,val distributed:Long,val inactive:Long,val low:Int,val fullStands:Int)
data class WeeklySales(val week:String,val net:Long)
data class ProductSales(val id:String,val sku:String,val name:String,val qty:Long,val net:Long)
data class DashboardSnapshot(val filter:ReportFilter,val capturedAt:Long,val totals:DashboardTotals,val cash:CashTotals,val stock:StockTotals,val merchants:Int,val stands:Int,val activeProducts:Int,val openVisits:Int,val weekly:List<WeeklySales>,val top:List<ProductSales>)
data class ReportCell(val text:String?,val numeric:Boolean=false)
data class ReportSnapshot(val kind:String,val filter:ReportFilter,val capturedAt:Long,val public:Boolean,val headers:List<String>,val rows:List<List<ReportCell>>,val notes:List<String>,val digest:String)
