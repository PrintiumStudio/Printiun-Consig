package com.printium.consign.domain

import com.printium.consign.data.Merchant
import com.printium.consign.data.Stand
import java.time.LocalDate

data class MerchantDraft(val name:String,val contact:String="",val address:String="",val commissionBps:Int=3000,val visitDay:Int=1)
data class StandDraft(val code:String,val capacity:Long,val installedDate:String)
data class TransferLine(val productId:String,val qty:Long)
data class MerchantFilter(val query:String="",val status:String="ALL",val day:Int=0,val page:Int=0)
data class StandStock(val productId:String,val skuNormalized:String,val name:String,val qty:Long,val active:Boolean)
data class LocationOption(val id:String,val label:String,val standId:String?)
data class DeliveryPreview(val from:LocationOption,val to:LocationOption,val fromRevision:Long,val toRevision:Long,val available:List<StandStock>,val destinationQty:Long,val capacity:Long?)
data class ScheduledVisit(val merchant:Merchant,val stand:Stand,val date:LocalDate)
