package com.printium.consign.ui

import com.printium.consign.data.*
import com.printium.consign.domain.*

data class OperationsState(val filter:MerchantFilter=MerchantFilter(),val merchants:List<Merchant> = emptyList(),val merchant:Merchant?=null,val stands:List<Stand> = emptyList(),val stand:Stand?=null,val location:Location?=null,val stock:List<StandStock> = emptyList(),val visits:List<Visit> = emptyList(),val ledger:List<StockMovement> = emptyList(),val options:List<LocationOption> = emptyList(),val preview:DeliveryPreview?=null,val schedule:List<ScheduledVisit> = emptyList(),val occupied:Long=0,val optionsPage:Int=0,val previewPage:Int=0,val busy:Boolean=false,val loading:Boolean=false,val message:String?=null)
