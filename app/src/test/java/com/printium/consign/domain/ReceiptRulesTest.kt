package com.printium.consign.domain
import org.junit.Test
import org.junit.Assert.*
import com.printium.consign.data.*

class ReceiptRulesTest{
    private val r=ReceiptSnapshot("id","2026-12-01","2026-12-07","Store","STAND","CLOSED",0,1000,3000,10000,0,500,3000,7000,2000,5000,listOf(PublicSale("SKU","Item",20,500,0,10000)),emptyList())
    @Test fun PC04U21Bilingual(){val s=ReceiptRules.lines(r).joinToString();assertTrue(s.contains("Comprovante de acerto / Settlement receipt"));assertTrue(s.contains("Comissão / Commission"))}
    @Test fun PC04U22Money(){assertEquals("USD 70.00",ReceiptRules.money(7000))}
    @Test fun PC04U23Privacy(){val s=ReceiptRules.lines(r).joinToString().lowercase();assertFalse(s.contains("custo"));assertFalse(s.contains("margin"))}
    @Test fun PC04U24Legacy(){assertTrue(ReceiptRules.lines(r.copy(merchantName=null)).any{it.contains("Historical name unavailable")})}
    @Test fun PC04U25Void(){assertTrue(ReceiptRules.lines(r.copy(status="REVERSED",balance=0)).any{it.contains("VOID")})}
    @Test fun PC04U26Excess(){val lines=ReceiptRules.lines(r.copy(balance=-50,payments=listOf(PublicPayment("rev",100,"CASH",0,"p"))));assertTrue(lines.any{it.contains("Overpaid: USD 0.50")});assertTrue(lines.any{it.contains("Reversal")})}
    @Test fun PC04U27Wrap(){val s="x".repeat(200);assertEquals(s,ReceiptRules.wrap(s,72).joinToString(""));assertTrue(ReceiptRules.wrap(s,72).all{it.length<=72})}
    @Test fun PC04U28Limit(){assertThrows(IllegalArgumentException::class.java){ReceiptRules.pages(List(4301){"x"})}}
    @Test fun PC04U29Name(){assertFalse(ReceiptRules.filename(r.copy(id="../bad")).contains("/"));assertTrue(ReceiptRules.filename(r).endsWith(".pdf"))}
    @Test fun PC04U30Time(){assertEquals(ReceiptRules.lines(r),ReceiptRules.lines(r));assertTrue(ReceiptRules.date(0).contains("America/New_York"));assertNotEquals(ReceiptRules.lines(r),ReceiptRules.lines(r.copy(issuedAt=2000)))}
}
