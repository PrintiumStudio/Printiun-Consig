package com.printium.consign.domain

import java.time.OffsetDateTime
import java.util.UUID

object XmlImportRules {
    const val MAX_BYTES=1_048_576
    const val MAX_ROWS=100
    fun uuid(raw:String):String = UUID.fromString(raw).toString().also { require(it==raw) }
    fun date(raw:String):String = raw.also { OffsetDateTime.parse(it) }
    fun number(raw:String,max:Long=CatalogRules.MAX_QTY):Long {
        require(raw.matches(Regex("0|[1-9][0-9]{0,8}")))
        return raw.toLong().also{require(it in 0..max)}
    }
    fun item(mode:XmlInventoryMode,a:Map<String,String>):XmlInventoryItem {
        val allowed=setOf("sku","description","category","variant","quantity","quantityStatus","quantityMeaning","priceCents","priceStatus","targetQty","note")
        require(a.keys.all{it in allowed})
        fun req(key:String)=requireNotNull(a[key])
        val q=number(req("quantity"))
        val status=req("quantityStatus").also{require(it in setOf("estimated","confirmed","unresolved"))}
        val meaning=req("quantityMeaning")
        require(if(mode==XmlInventoryMode.REPLENISHMENT_PLAN)meaning=="proposed_transfer" else meaning in setOf("visible_minimum","physical_count"))
        val priceStatus=req("priceStatus").also{require(it in setOf("observed","inferred","confirmed","unknown"))}
        val price=a["priceCents"]?.let{number(it,CatalogRules.MAX_CENTS)}
        require((price==null)==(priceStatus=="unknown"))
        val target=a["targetQty"]?.let{number(it)}
        require((target!=null)==(mode==XmlInventoryMode.REPLENISHMENT_PLAN))
        return XmlInventoryItem(a["sku"]?.let(CatalogRules::sku),CatalogRules.text(req("description"),120,true),
            CatalogRules.text(a["category"].orEmpty(),80),CatalogRules.text(a["variant"].orEmpty(),80),
            q,status,meaning,price,priceStatus,target,CatalogRules.text(a["note"].orEmpty(),200))
    }
    fun document(mode:XmlInventoryMode,importId:String,standCode:String,capturedAt:String?,items:List<XmlInventoryItem>):XmlInventoryDocument {
        require(items.size in 1..MAX_ROWS)
        val skus=items.mapNotNull{it.sku}
        require(skus.distinct().size==skus.size)
        return XmlInventoryDocument(uuid(importId),mode,CatalogRules.sku(standCode),capturedAt?.let(::date),items.toList())
    }
    fun initial(line:XmlInitialLine):XmlInitialLine {
        require(line.quantityReviewed && line.priceReviewed)
        require(line.qty in 1..CatalogRules.MAX_QTY)
        require((line.existingId==null)==(line.expectedProductRevision==null))
        if(line.existingId==null)require(line.source==XmlStockSource.DECLARED_PHYSICAL_RECEIPT)
        return line.copy(draft=CatalogRules.draft(line.draft))
    }
    fun initialBatch(lines:List<XmlInitialLine>):List<XmlInitialLine> {
        require(lines.size in 1..MAX_ROWS)
        val normalized=lines.map(::initial).sortedBy{it.draft.sku}
        require(normalized.map{it.draft.sku}.distinct().size==normalized.size)
        val ids=normalized.mapNotNull{it.existingId}
        require(ids.distinct().size==ids.size)
        return normalized
    }
    fun classify(expected:Long,counted:Long,sold:Long,lost:Long,damaged:Long,returned:Long) {
        require(expected in 0..CatalogRules.MAX_QTY)
        StockRules.reconcile(StockRules.Count(expected,counted,sold,lost,damaged,returned,0))
    }
    fun need(target:Long,current:Long):Long {
        require(target in 0..CatalogRules.MAX_QTY && current>=0)
        return maxOf(0,target-current)
    }
    fun operationId(importId:String,mode:XmlInventoryMode,standId:String,visitId:String=""):String {
        require(standId.isNotBlank() && (mode==XmlInventoryMode.COUNT_REVIEW)==visitId.isNotBlank())
        return "SPI01:"+FinanceRules.fingerprint(listOf(uuid(importId),mode.name,standId,visitId))
    }
}
