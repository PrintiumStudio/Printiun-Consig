package com.printium.consign.domain
import org.junit.Test
import org.junit.Assert.*
import com.printium.consign.data.*
import java.time.*
class RotationRulesTest{
    private val w=PlanningWindow("2026-11-01","2026-12-28")
    private fun product(id:String="p",sku:String=id,active:Boolean=true,central:Long=10,stand:Long=3,threshold:Long?=null)=PlanningProduct(id,sku,"Item","",active,0,threshold,central,stand,100)
    private fun exposure(start:String="2026-11-01",end:String="2026-11-07",sold:Long=7,expected:Long=10,counted:Long=3,id:String="v",valid:Boolean=true)=ExposureRow("p","s",id,start,end,expected,counted,sold,sold,valid)
    private fun sale(id:String="p",qty:Long=7,net:Long=3500)=PlanningSale(id,id,"Historic","s","m","v","2026-11-01","2026-11-07",qty,net)
    private fun snapshot(products:List<PlanningProduct>,evidence:Map<String,ObservedDemand> = emptyMap(),occupied:Long=3,capacity:Long=50)=PlanningStandSnapshot(Stand("s","m","S",capacity,"2026-11-01"),Merchant("m","Store","","",3000,1),"l",0,0,occupied,false,w,7,products,evidence)
    private fun row(p:PlanningProduct,need:Long,feasible:Long=need)=ReplenishmentLine(p,ObservedDemand(),need,need,feasible,minOf(feasible,p.centralQty),need-feasible,maxOf(0,feasible-p.centralQty),false)

    @Test fun PC05U17Threshold(){assertEquals("SLOW",RotationRules.reason(product(),ObservedDemand(0,28,2)));assertEquals("INSUFFICIENT",RotationRules.reason(product(),ObservedDemand(0,27,2)))}
    @Test fun PC05U18Missing(){assertEquals("INSUFFICIENT",RotationRules.reason(product(),ObservedDemand()));assertEquals("OBSERVED_SALES",RotationRules.reason(product(),ObservedDemand(1,28,2)))}
    @Test fun PC05U19Inactive(){val p=product(active=false);assertEquals("INACTIVE",RotationRules.reason(p,ObservedDemand()));RotationRules.checkProduct(p,1,0);assertThrows(IllegalArgumentException::class.java){RotationRules.checkProduct(p,0,1)}}
    @Test fun PC05U20Duplicate(){assertThrows(IllegalArgumentException::class.java){RotationRules.lines(listOf(TransferLine("p",1)),listOf(TransferLine("p",1)))}}
    @Test fun PC05U21Capacity(){assertEquals(50L,RotationRules.after(50,50,listOf(TransferLine("p",5)),listOf(TransferLine("q",5))));assertThrows(RuleViolation::class.java){RotationRules.after(50,50,listOf(TransferLine("p",1)),listOf(TransferLine("q",2)))}}
    @Test fun PC05U22Insufficient(){assertThrows(RuleViolation::class.java){RotationRules.checkProduct(product(stand=1),2,0)};assertThrows(RuleViolation::class.java){RotationRules.checkProduct(product(central=1),0,2)}}
    @Test fun PC05U23Bounds(){assertThrows(IllegalArgumentException::class.java){RotationRules.lines(emptyList(),listOf(TransferLine("p",0)))};assertThrows(IllegalArgumentException::class.java){RotationRules.lines(emptyList(),List(101){TransferLine("p"+it,1)})}}
    @Test fun PC05U24Canonical(){val a=PlanRequest("ROTATION","s",returns=listOf(TransferLine("b",1),TransferLine("a",2)),reason="test");assertEquals(PlanningFingerprint.digest(a,emptyList()),PlanningFingerprint.digest(a.copy(returns=a.returns.reversed()),emptyList()))}
}
