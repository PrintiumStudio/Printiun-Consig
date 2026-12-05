package com.printium.consign.domain
import org.junit.Test
import org.junit.Assert.*
import com.printium.consign.data.*
import java.time.*
class ProductionRulesTest{
    private val w=PlanningWindow("2026-11-01","2026-12-28")
    private fun product(id:String="p",sku:String=id,active:Boolean=true,central:Long=10,stand:Long=3,threshold:Long?=null)=PlanningProduct(id,sku,"Item","",active,0,threshold,central,stand,100)
    private fun exposure(start:String="2026-11-01",end:String="2026-11-07",sold:Long=7,expected:Long=10,counted:Long=3,id:String="v",valid:Boolean=true)=ExposureRow("p","s",id,start,end,expected,counted,sold,sold,valid)
    private fun sale(id:String="p",qty:Long=7,net:Long=3500)=PlanningSale(id,id,"Historic","s","m","v","2026-11-01","2026-11-07",qty,net)
    private fun snapshot(products:List<PlanningProduct>,evidence:Map<String,ObservedDemand> = emptyMap(),occupied:Long=3,capacity:Long=50)=PlanningStandSnapshot(Stand("s","m","S",capacity,"2026-11-01"),Merchant("m","Store","","",3000,1),"l",0,0,occupied,false,w,7,products,evidence)
    private fun row(p:PlanningProduct,need:Long,feasible:Long=need)=ReplenishmentLine(p,ObservedDemand(),need,need,feasible,minOf(feasible,p.centralQty),need-feasible,maxOf(0,feasible-p.centralQty),false)

    @Test fun PC05U25Unique(){assertEquals(listOf("a","b"),ProductionRules.selected(listOf("b","a")));assertThrows(IllegalArgumentException::class.java){ProductionRules.selected(listOf("a","a"))}}
    @Test fun PC05U26BeforeCentral(){val p=product(central=10);val r=ProductionRules.consolidate(listOf("s1" to listOf(row(p,8)),"s2" to listOf(row(p,7))),emptyMap()).lines.single();assertEquals(15L,r.need);assertEquals(5L,r.produce)}
    @Test fun PC05U27Reserve(){assertEquals(7L,ProductionRules.need(15,10,2))}
    @Test fun PC05U28SingleCentral(){val p=product(central=10);val r=ProductionRules.consolidate(listOf("s1" to listOf(row(p,8)),"s2" to listOf(row(p,7))),mapOf("p" to 2)).lines.single();assertEquals(7L,r.deliveryShortage);assertEquals(0L,r.reserveShortage)}
    @Test fun PC05U29Sufficient(){assertEquals(0L,ProductionRules.need(10,20,5))}
    @Test fun PC05U30Estimate(){assertNull(ProductionRules.estimate(5,null));assertEquals(50L,ProductionRules.estimate(5,10));assertThrows(ArithmeticException::class.java){ProductionRules.need(Long.MAX_VALUE,0,1)}}
    @Test fun PC05U31Actual(){val r=PlanRequest("PRODUCTION",deliveries=listOf(TransferLine("p",3)),reason="finished");assertEquals(3L,r.deliveries.single().qty);assertNotEquals(ProductionRules.need(15,10,2),r.deliveries.single().qty)}
    @Test fun PC05U32Fingerprint(){val r=PlanRequest("PRODUCTION",deliveries=listOf(TransferLine("p",3)),reason="done");val h=PlanningFingerprint.digest(r,listOf("1"));assertNotEquals(h,PlanningFingerprint.digest(r,listOf("2")));assertThrows(RuleViolation::class.java){PlanningFingerprint.verify(h,"bad")}}
}
