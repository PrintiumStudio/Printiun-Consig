package com.printium.consign.domain
import org.junit.Test
import org.junit.Assert.*
import java.time.*
import java.io.*
import javax.crypto.Cipher
class ReportRulesTest{
    private val w=PlanningWindow("2026-12-01","2026-12-31")
    private val f=ReportFilter(w)
    private val s=ReportSettlement("s","m","stand",w.start,w.end,"CLOSED","CLOSED",3000,10000,1000,500,2700,6300,"Store","Stand")
    private val l=ReportSale("s","p","SKU","Item",20,500,100,1000,9000,"")
    private val pay=ReportPayment("p","s",2000,"CASH",100,null)
    private fun row(set:ReportSettlement=s,line:ReportSale=l,payments:List<ReportPayment> = listOf(pay))=DashboardRules.reconcile(set,listOf(line),payments)

    private fun snap(kind:String="SALES",public:Boolean=false,filter:ReportFilter=f,header:String="SKU",value:String="A")=ReportRules.snapshot(kind,filter,0,public,listOf(header),listOf(listOf(ReportRules.text(value))),emptyList())
    @Test fun PC06U11Filter(){val c=Clock.fixed(Instant.parse("2027-01-01T12:00:00Z"),ZoneOffset.UTC);ReportRules.filter(f,c);assertThrows(IllegalArgumentException::class.java){ReportRules.filter(f.copy(window=PlanningWindow("2027-01-02","2027-01-03")),c)}}
    @Test fun PC06U12Independent(){val a=l.copy(qty=10,discountCents=500,netCents=4500);val r=DashboardRules.reconcile(s,listOf(a,a.copy(productId="q")),listOf(pay,pay.copy(id="p2")));assertEquals(20L,r.qty);assertEquals(4000L,r.received)}
    @Test fun PC06U13Mismatch(){assertThrows(IllegalArgumentException::class.java){row(line=l.copy(netCents=8999))}}
    @Test fun PC06U14Legacy(){assertTrue(ReportRules.history(null).contains("Historical"));assertEquals("Store",ReportRules.history("Store"))}
    @Test fun PC06U15CashCohort(){assertEquals(2000L,row().received);assertEquals(0L,DashboardRules.cash(listOf(pay),200,300).net)}
    @Test fun PC06U16PublicScope(){assertThrows(IllegalArgumentException::class.java){snap("MERCHANT",true)};assertTrue(snap("MERCHANT",true,f.copy(merchantId="m")).public)}
    @Test fun PC06U17Privacy(){assertThrows(IllegalArgumentException::class.java){snap("MERCHANT",true,f.copy(merchantId="m"),"Custo USD")};assertThrows(IllegalArgumentException::class.java){snap("MERCHANT",true,f.copy(merchantId="m"),"Margin")}}
    @Test fun PC06U18Snapshot(){val rows=mutableListOf(listOf(ReportRules.text("old")));val r=ReportRules.snapshot("SALES",f,0,false,listOf("SKU"),rows,emptyList());rows[0]=listOf(ReportRules.text("new"));assertEquals("old",r.rows.single().single().text);assertNotEquals(r.digest,snap(value="new").digest)}
    @Test fun PC06U19Pages(){val lines=ReportPdfRules.wrap("abcdef"){it.length<=2};assertEquals(listOf("ab","cd","ef"),lines);assertEquals(2,ReportPdfRules.pages(listOf(lines,lines),4).size)}
    @Test fun PC06U20Limits(){assertThrows(IllegalArgumentException::class.java){ReportRules.bounded(10001)};assertThrows(IllegalArgumentException::class.java){ReportPdfRules.pages(List(101){listOf("line")},1)};assertEquals("PRINTIUM-SALES-0.pdf",CsvRules.filename(snap(),"pdf"))}
}
