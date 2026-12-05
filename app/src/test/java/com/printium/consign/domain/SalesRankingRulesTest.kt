package com.printium.consign.domain
import org.junit.Test
import org.junit.Assert.*
import com.printium.consign.data.*
import java.time.*
class SalesRankingRulesTest{
    private val w=PlanningWindow("2026-11-01","2026-12-28")
    private fun product(id:String="p",sku:String=id,active:Boolean=true,central:Long=10,stand:Long=3,threshold:Long?=null)=PlanningProduct(id,sku,"Item","",active,0,threshold,central,stand,100)
    private fun exposure(start:String="2026-11-01",end:String="2026-11-07",sold:Long=7,expected:Long=10,counted:Long=3,id:String="v",valid:Boolean=true)=ExposureRow("p","s",id,start,end,expected,counted,sold,sold,valid)
    private fun sale(id:String="p",qty:Long=7,net:Long=3500)=PlanningSale(id,id,"Historic","s","m","v","2026-11-01","2026-11-07",qty,net)
    private fun snapshot(products:List<PlanningProduct>,evidence:Map<String,ObservedDemand> = emptyMap(),occupied:Long=3,capacity:Long=50)=PlanningStandSnapshot(Stand("s","m","S",capacity,"2026-11-01"),Merchant("m","Store","","",3000,1),"l",0,0,occupied,false,w,7,products,evidence)
    private fun row(p:PlanningProduct,need:Long,feasible:Long=need)=ReplenishmentLine(p,ObservedDemand(),need,need,feasible,minOf(feasible,p.centralQty),need-feasible,maxOf(0,feasible-p.centralQty),false)

    @Test fun PC05U01Status(){assertTrue(SalesRankingRules.qualifies("CLOSED","CLOSED"));assertFalse(SalesRankingRules.qualifies("REVERSED","CLOSED"));assertFalse(SalesRankingRules.qualifies("CLOSED","OPEN"))}
    @Test fun PC05U02Boundary(){val clock=Clock.fixed(Instant.parse("2026-12-05T01:00:00Z"),ZoneOffset.UTC);val x=SalesRankingRules.window(28,clock);assertEquals("2026-12-03",x.end);assertEquals(28L,SalesRankingRules.days(x.start,x.end));assertTrue(SalesRankingRules.rankedDate(x.end,x));assertFalse(SalesRankingRules.rankedDate("2026-12-04",x))}
    @Test fun PC05U03NoLossSale(){val e=SalesRankingRules.evidence(listOf(exposure(sold=0,counted=2)),w);assertEquals(0L,e.sold);assertEquals(7L,e.days)}
    @Test fun PC05U04Aggregate(){assertEquals(10L to 5000L,SalesRankingRules.total(listOf(sale(qty=7,net=3500),sale(qty=3,net=1500))))}
    @Test fun PC05U05Ties(){val rows=SalesRankingRules.rank(listOf(product("b","B"),product("a","A")),listOf(sale("b"),sale("a")),emptyList(),w,"QTY");assertEquals(listOf("a","b"),rows.map{it.product.id})}
    @Test fun PC05U06Inactive(){val r=SalesRankingRules.rank(listOf(product(active=false)),listOf(sale()),emptyList(),w,"NET");assertEquals(7L,r.single().qty);assertFalse(r.single().product.active)}
    @Test fun PC05U07ZeroVsMissing(){assertTrue(SalesRankingRules.rank(listOf(product()),emptyList(),emptyList(),w,"QTY").isEmpty());assertEquals(0L,SalesRankingRules.rank(listOf(product()),emptyList(),listOf(exposure(sold=0)),w,"QTY").single().qty)}
    @Test fun PC05U08OverlapOverflow(){val e=SalesRankingRules.evidence(listOf(exposure(),exposure(id="v2")),w);assertTrue(e.inconsistent);assertThrows(ArithmeticException::class.java){SalesRankingRules.total(listOf(sale(qty=Long.MAX_VALUE),sale(qty=1)))}}
}
