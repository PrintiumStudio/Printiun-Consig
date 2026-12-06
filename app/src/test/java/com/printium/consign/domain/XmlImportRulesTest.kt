package com.printium.consign.domain

import org.junit.Test
import org.junit.Assert.*

class XmlImportRulesTest {
    private val id="11111111-1111-4111-8111-111111111111"
    private fun line()=XmlInitialLine(CatalogDraft("star","Estrela",priceCents=500),null,null,2,XmlStockSource.DECLARED_PHYSICAL_RECEIPT,true,true)
    private fun fails(block:()->Any?){assertTrue(runCatching(block).isFailure)}
    @Test fun R01Mapping(){assertEquals("STAR",XmlImportRules.initial(line()).draft.sku);fails{XmlImportRules.initialBatch(listOf(line(),line()))}}
    @Test fun R02Review(){fails{XmlImportRules.initial(line().copy(quantityReviewed=false))};fails{XmlImportRules.initial(line().copy(priceReviewed=false))}}
    @Test fun R03PriceBounds(){assertEquals(500L,XmlImportRules.initial(line()).draft.priceCents);fails{XmlImportRules.initial(line().copy(draft=line().draft.copy(priceCents=-1)))}}
    @Test fun R04Provenance(){fails{XmlImportRules.initial(line().copy(source=XmlStockSource.EXISTING_CENTRAL))};fails{XmlImportRules.initial(line().copy(qty=0))}}
    @Test fun R05Unresolved(){fails{XmlImportRules.classify(10,6,0,0,0,0)}}
    @Test fun R06Classified(){XmlImportRules.classify(10,6,3,1,0,0);fails{XmlImportRules.classify(10,11,0,0,0,0)}}
    @Test fun R07Money(){val t=SettlementRules.totals(listOf(SettlementRules.Line(3,500,0,null)),3000,0);assertEquals(450L,t.commission);assertEquals(1050L,t.due)}
    @Test fun R08Need(){assertEquals(4L,XmlImportRules.need(10,6));assertEquals(0L,XmlImportRules.need(10,12))}
    @Test fun R09Bounds(){fails{XmlImportRules.initialBatch((1..101).map{line().copy(draft=line().draft.copy(sku="S$it"))})};fails{XmlImportRules.need(1_000_001,0)}}
    @Test fun R10Keys(){val a=XmlImportRules.operationId(id,XmlInventoryMode.INITIAL_INVENTORY,"a");assertEquals(a,XmlImportRules.operationId(id,XmlInventoryMode.INITIAL_INVENTORY,"a"));assertNotEquals(a,XmlImportRules.operationId(id,XmlInventoryMode.INITIAL_INVENTORY,"b"))}
    @Test fun R11Revision(){fails{CatalogRules.nextRevision(1,2)};fails{XmlImportRules.initial(line().copy(existingId="p"))}}
    @Test fun R12NoFinancialFields(){fails{XmlImportRules.item(XmlInventoryMode.COUNT_REVIEW,mapOf("commissionBps" to "3000"))}}
}
