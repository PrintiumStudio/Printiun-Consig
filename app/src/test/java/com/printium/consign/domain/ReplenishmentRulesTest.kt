package com.printium.consign.domain
import org.junit.Test
import org.junit.Assert.*
import com.printium.consign.data.*
import java.time.*
class ReplenishmentRulesTest{
    private val w=PlanningWindow("2026-11-01","2026-12-28")
    private fun product(id:String="p",sku:String=id,active:Boolean=true,central:Long=10,stand:Long=3,threshold:Long?=null)=PlanningProduct(id,sku,"Item","",active,0,threshold,central,stand,100)
    private fun exposure(start:String="2026-11-01",end:String="2026-11-07",sold:Long=7,expected:Long=10,counted:Long=3,id:String="v",valid:Boolean=true)=ExposureRow("p","s",id,start,end,expected,counted,sold,sold,valid)
    private fun sale(id:String="p",qty:Long=7,net:Long=3500)=PlanningSale(id,id,"Historic","s","m","v","2026-11-01","2026-11-07",qty,net)
    private fun snapshot(products:List<PlanningProduct>,evidence:Map<String,ObservedDemand> = emptyMap(),occupied:Long=3,capacity:Long=50)=PlanningStandSnapshot(Stand("s","m","S",capacity,"2026-11-01"),Merchant("m","Store","","",3000,1),"l",0,0,occupied,false,w,7,products,evidence)
    private fun row(p:PlanningProduct,need:Long,feasible:Long=need)=ReplenishmentLine(p,ObservedDemand(),need,need,feasible,minOf(feasible,p.centralQty),need-feasible,maxOf(0,feasible-p.centralQty),false)

    @Test fun PC05U09Minimum(){assertNull(ReplenishmentRules.target(ObservedDemand(7,7,1),7,20));assertNull(ReplenishmentRules.target(ObservedDemand(7,14,1),7,20))}
    @Test fun PC05U10Aligned(){val e=SalesRankingRules.evidence(listOf(exposure(start="2026-10-28",end="2026-11-03"),exposure(id="v2")),w);assertEquals(7L,e.sold);assertEquals(7L,e.days)}
    @Test fun PC05U11Ceiling(){assertEquals(9L,ReplenishmentRules.target(ObservedDemand(14,14,2),7,20))}
    @Test fun PC05U12ManualZero(){assertEquals(8L,ReplenishmentRules.target(ObservedDemand(),7,20,8));assertEquals(0L,ReplenishmentRules.target(ObservedDemand(0,14,2),7,20))}
    @Test fun PC05U13Censored(){val e=SalesRankingRules.evidence(listOf(exposure(counted=0)),w);assertTrue(e.censored);assertEquals(7L,e.sold)}
    @Test fun PC05U14Shortage(){val s=snapshot(listOf(product(central=4)),mapOf("p" to ObservedDemand(14,14,2)));val r=ReplenishmentRules.plan(s,7,20,emptyMap()).single();assertEquals(6L,r.need);assertEquals(4L,r.proposed);assertEquals(2L,r.centralShortage)}
    @Test fun PC05U15Capacity(){val s=snapshot(listOf(product("a",stand=0),product("b",stand=0)),occupied=0,capacity=5);val rows=ReplenishmentRules.plan(s,7,20,mapOf("a" to 4,"b" to 4));assertEquals(5L,rows.sumOf{it.proposed});assertEquals(3L,rows.sumOf{it.spaceShortage})}
    @Test fun PC05U16Priority(){val s=snapshot(listOf(product("b",stand=0,threshold=9),product("a",stand=0)),mapOf("b" to ObservedDemand(14,14,2)),occupied=0,capacity=1);val r=ReplenishmentRules.plan(s,7,20,mapOf("a" to 9));assertEquals("b",r.first().product.id);assertTrue(r.first().thresholdWarning);assertThrows(IllegalArgumentException::class.java){ReplenishmentRules.target(ObservedDemand(),29,20)}}
}
