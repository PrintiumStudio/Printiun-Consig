package com.printium.consign.ui
import com.printium.consign.data.XmlImportSnapshot
import com.printium.consign.domain.*

data class XmlReviewRow(val sku:String,val quantity:String,val price:String,val source:XmlStockSource,
    val reviewed:Boolean=false,val sold:String="0",val lost:String="0",val damaged:String="0",val returned:String="0",val target:String="")
data class XmlImportState(val mode:XmlInventoryMode=XmlInventoryMode.INITIAL_INVENTORY,val standId:String?=null,val visitId:String?=null,
    val snapshot:XmlImportSnapshot?=null,val edits:List<XmlReviewRow> = emptyList(),
    val reason:String="",val busy:Boolean=false,val message:String?=null,val completed:Boolean=false)
