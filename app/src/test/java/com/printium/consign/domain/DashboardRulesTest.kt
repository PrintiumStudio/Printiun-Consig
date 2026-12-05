package com.printium.consign.domain
import org.junit.Test
import org.junit.Assert.*
import java.time.*
import java.io.*
import javax.crypto.Cipher
class DashboardRulesTest{
    private val w=PlanningWindow("2026-12-01","2026-12-31")
    private val f=ReportFilter(w)
    private val s=ReportSettlement("s","m","stand",w.start,w.end,"CLOSED","CLOSED",3000,10000,1000,500,2700,6300,"Store","Stand")
    private val l=ReportSale("s","p","SKU","Item",20,500,100,1000,9000,"")
    private val pay=ReportPayment("p","s",2000,"CASH",100,null)
    private fun row(set:ReportSettlement=s,line:ReportSale=l,payments:List<ReportPayment> = listOf(pay))=DashboardRules.reconcile(set,listOf(line),payments)

    @Test fun PC06U01Window(){val c=Clock.fixed(Instant.parse("2026-12-05T01:00:00Z"),ZoneOffset.UTC);val x=DashboardRules.window(7,c);assertEquals("2026-12-03",x.end);assertEquals(7L,SalesRankingRules.days(x.start,x.end))}
    @Test fun PC06U02Period(){assertTrue(DashboardRules.cohort(s,w));assertFalse(DashboardRules.cohort(s.copy(periodEnd="2027-01-01"),w))}
    @Test fun PC06U03Reversed(){assertFalse(DashboardRules.cohort(s.copy(status="REVERSED",visitStatus="REVERSED"),w));assertEquals(0L,DashboardRules.totals(listOf(row(s.copy(status="REVERSED",visitStatus="REVERSED"),payments=emptyList()))).net)}
    @Test fun PC06U04Net(){val t=DashboardRules.totals(listOf(row()));assertEquals(10000L,t.gross);assertEquals(1000L,t.discounts);assertEquals(9000L,t.net)}
    @Test fun PC06U05Commission(){val t=DashboardRules.totals(listOf(row()));assertEquals(2700L,t.commission);assertEquals(6300L,t.due)}
    @Test fun PC06U06Tax(){assertEquals(500L,DashboardRules.totals(listOf(row())).tax);assertEquals(6300L,row().settlement.printiumDueCents)}
    @Test fun PC06U07UnknownCost(){val t=DashboardRules.totals(listOf(row(line=l.copy(costCents=null))));assertNull(t.cost);assertEquals(1,t.unknownCost)}
    @Test fun PC06U08Balances(){val t=DashboardRules.totals(listOf(row(),row(payments=listOf(pay.copy(amountCents=6400)))));assertEquals(4300L,t.outstanding);assertEquals(100L,t.excess);assertEquals(1,t.partial);assertEquals(1,t.overpaid)}
    @Test fun PC06U09Cash(){val p=pay.copy(paidAt=5);val reverse=p.copy(id="r",paidAt=15,reversalOf=p.id);assertEquals(-2000L,DashboardRules.cash(listOf(p,reverse),10,20).net);assertEquals(0L,row(payments=listOf(p,reverse)).received)}
    @Test fun PC06U10Stock(){val r=InventoryReportRow("c","Central","p","S","Item","",true,0,true,null);assertEquals(0,DashboardRules.stock(listOf(r),emptyList()).low);assertEquals(1,DashboardRules.stock(listOf(r.copy(threshold=0)),emptyList()).low);assertThrows(ArithmeticException::class.java){DashboardRules.stock(listOf(r.copy(qty=Long.MAX_VALUE),r.copy(qty=1)),emptyList())}}
}
