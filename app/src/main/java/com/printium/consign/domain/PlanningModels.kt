package com.printium.consign.domain

import com.printium.consign.data.*
import java.time.LocalDate

data class PlanningWindow(val start:String,val end:String)
data class RankingFilter(val window:PlanningWindow,val merchantId:String="",val standId:String="",val category:String="",val query:String="",val sort:String="QTY",val page:Int=0)
data class PlanningSale(val productId:String,val skuSnapshot:String,val nameSnapshot:String,val standId:String,val merchantId:String,val visitId:String,val periodStart:String,val periodEnd:String,val qty:Long,val netCents:Long)
data class ExposureRow(val productId:String,val standId:String,val visitId:String,val periodStart:String,val periodEnd:String,val expectedQty:Long,val countedQty:Long,val soldQty:Long,val confirmedSold:Long,val validStatus:Boolean)
data class ObservedDemand(val sold:Long=0,val days:Long=0,val visits:Int=0,val censored:Boolean=false,val inconsistent:Boolean=false,val lastEnd:String?=null)
data class PlanningProduct(val id:String,val sku:String,val name:String,val category:String,val active:Boolean,val revision:Long,val threshold:Long?,val centralQty:Long,val standQty:Long,val costCents:Long?)
data class SalesRank(val product:PlanningProduct,val qty:Long,val netCents:Long,val evidence:ObservedDemand,val distributedQty:Long?=null,val historicalLabels:List<String> = emptyList())
data class PlanningStandOption(val id:String,val label:String,val merchantId:String,val capacity:Long,val open:Boolean)
data class PlanningStandSnapshot(val stand:Stand,val merchant:Merchant,val locationId:String,val centralRevision:Long,val standRevision:Long,val occupied:Long,val open:Boolean,val window:PlanningWindow,val horizon:Int,val products:List<PlanningProduct>,val demand:Map<String,ObservedDemand>)
data class ReplenishmentLine(val product:PlanningProduct,val evidence:ObservedDemand,val target:Long?,val need:Long,val feasible:Long,val proposed:Long,val spaceShortage:Long,val centralShortage:Long,val thresholdWarning:Boolean)
data class RotationCandidate(val product:PlanningProduct,val evidence:ObservedDemand,val reason:String)
data class ProductionNeed(val productId:String,val sku:String,val name:String,val need:Long,val central:Long,val reserve:Long,val produce:Long,val deliveryShortage:Long,val reserveShortage:Long)
data class ProductionPlan(val lines:List<ProductionNeed>,val blocked:List<String>,val spaceShortage:Long)
data class PlanRequest(val kind:String,val standId:String="",val window:PlanningWindow?=null,val horizon:Int=7,val buffer:Int=20,val targets:Map<String,Long> = emptyMap(),val returns:List<TransferLine> = emptyList(),val deliveries:List<TransferLine> = emptyList(),val reason:String)
data class PlanBalance(val product:PlanningProduct,val returned:Long,val delivered:Long,val produced:Long,val centralAfter:Long,val standAfter:Long)
data class PlanPreview(val request:PlanRequest,val fingerprint:String,val centralRevision:Long,val standRevision:Long?,val occupied:Long?,val after:Long?,val capacity:Long?,val balances:List<PlanBalance>)
data class PlanHistory(val id:String,val action:String,val timestamp:Long,val reason:String,val resultRef:String)
data class PlanMovement(val id:String,val productId:String,val sku:String,val name:String,val fromLocationId:String?,val toLocationId:String?,val qty:Long,val type:String,val referenceId:String)

data class DistributedStock(val productId:String,val qty:Long)
data class ProductionEstimate(val minutes:Long?,val tenthsGram:Long?)
