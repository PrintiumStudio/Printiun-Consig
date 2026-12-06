package com.printium.consign.domain

import org.junit.Test
import org.junit.Assert.*

class XmlInventoryParserTest {
    private val id="11111111-1111-4111-8111-111111111111"
    private fun xml(mode:String="INITIAL_INVENTORY",items:String=item(),extra:String="")="<consigniumInventory schemaVersion=\"1\" currency=\"USD\" mode=\"$mode\" importId=\"$id\" standCode=\"DEMO-01\" $extra>$items</consigniumInventory>"
    private fun item(sku:String="DEMO-1",qty:String="2",meaning:String="visible_minimum",extra:String="")="<item sku=\"$sku\" description=\"Estrela\" quantity=\"$qty\" quantityStatus=\"estimated\" quantityMeaning=\"$meaning\" priceCents=\"500\" priceStatus=\"inferred\" $extra/>"
    private fun parse(x:String)=XmlInventoryParser.parse(x.toByteArray(Charsets.UTF_8))
    private fun bad(x:String){assertTrue(runCatching{parse(x)}.isFailure)}
    @Test fun P01Initial(){assertEquals(2L,parse(xml()).items.single().quantity)}
    @Test fun P02Count(){assertEquals(XmlInventoryMode.COUNT_REVIEW,parse(xml("COUNT_REVIEW")).mode)}
    @Test fun P03Replenish(){assertEquals(10L,parse(xml("REPLENISHMENT_PLAN",item(meaning="proposed_transfer",extra="targetQty=\"10\""))).items.single().targetQty)}
    @Test fun P04Utf8(){assertEquals("DEMO-01",parse("\uFEFF<?xml version=\"1.0\" encoding=\"UTF-8\"?>"+xml()).standCode);assertTrue(runCatching{XmlInventoryParser.parse(byteArrayOf(-1))}.isFailure)}
    @Test fun P05Dtd(){bad("<!DOCTYPE a [<!ENTITY x SYSTEM \"file:///tmp/no\">]>"+xml())}
    @Test fun P06Namespace(){bad(xml(extra="xmlns=\"urn:bad\""));bad("<?other x?>"+xml())}
    @Test fun P07Malformed(){bad(xml()+"x");bad(xml(items=item(extra="unexpected=\"x\"")));bad(xml().dropLast(1))}
    @Test fun P08Limits(){bad(" ".repeat(XmlImportRules.MAX_BYTES+1));bad(xml(items=(1..101).joinToString(""){item("S$it")}));bad(xml(items=item().replace("/>","><item/></item>")))}
    @Test fun P09Duplicate(){bad(xml(items=item("sku")+item("SKU")))}
    @Test fun P10Fields(){bad(xml(items=item(qty="-1")));bad(xml(items=item(qty="9999999999999999999")));bad(xml().replace("USD","BRL"));bad(xml().replace(id,"bad"));bad(xml(extra="capturedAt=\"invalid\""))}
    @Test fun P11Escapes(){assertEquals("A & B",parse(xml(items=item().replace("Estrela","A &amp; B"))).items.single().description)}
    @Test fun P12Modes(){bad(xml("REPLENISHMENT_PLAN"));bad(xml(items=item().replace("estimated","bad")));bad(xml(items=item().replace(" priceCents=\"500\"","")));bad(xml(items=""))}
}
