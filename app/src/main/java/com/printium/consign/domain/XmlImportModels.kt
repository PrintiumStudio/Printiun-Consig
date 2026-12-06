package com.printium.consign.domain

enum class XmlInventoryMode { INITIAL_INVENTORY, COUNT_REVIEW, REPLENISHMENT_PLAN }
enum class XmlStockSource { EXISTING_CENTRAL, DECLARED_PHYSICAL_RECEIPT }
data class XmlInventoryItem(
    val sku:String?, val description:String, val category:String, val variant:String,
    val quantity:Long, val quantityStatus:String, val quantityMeaning:String,
    val priceCents:Long?, val priceStatus:String, val targetQty:Long?, val note:String
)
data class XmlInventoryDocument(val importId:String,val mode:XmlInventoryMode,val standCode:String,
    val capturedAt:String?,val items:List<XmlInventoryItem>)
data class XmlInitialLine(val draft:CatalogDraft,val existingId:String?,val expectedProductRevision:Long?,
    val qty:Long,val source:XmlStockSource,val quantityReviewed:Boolean,val priceReviewed:Boolean)
data class XmlCountLine(val edit:CountEdit,val expectedProductRevision:Long,val quantityReviewed:Boolean)

data class XmlInitialRequest(val importId:String,val standId:String,val standCode:String,
    val centralRevision:Long,val standRevision:Long,val capacity:Long,
    val rows:List<XmlInitialLine>,val reason:String)
data class XmlCountRequest(val importId:String,val standId:String,val visitId:String,
    val draftRevision:Long,val stockRevision:Long,val rows:List<XmlCountLine>,val reason:String)
