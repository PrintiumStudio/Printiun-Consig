package com.printium.consign.domain
import org.junit.Test
import org.junit.Assert.*
class ProductionEstimateTest{
    @Test fun PC07U17Known(){assertEquals(ProductionEstimate(35,125),ProductionRules.estimates(5,7,25))}
    @Test fun PC07U18Missing(){assertEquals(ProductionEstimate(null,0),ProductionRules.estimates(5,null,0));assertEquals(ProductionEstimate(0,null),ProductionRules.estimates(0,10,null))}
    @Test fun PC07U19Tenths(){assertEquals(33L,ProductionRules.estimates(3,1,11).tenthsGram)}
    @Test fun PC07U20Sum(){assertEquals(ProductionEstimate(35,65),ProductionRules.combined(listOf(ProductionEstimate(10,15),ProductionEstimate(25,50))))}
    @Test fun PC07U21Overflow(){assertThrows(ArithmeticException::class.java){ProductionRules.estimates(Long.MAX_VALUE,2,1)};assertThrows(ArithmeticException::class.java){ProductionRules.combined(listOf(ProductionEstimate(Long.MAX_VALUE,1),ProductionEstimate(1,1)))}}
    @Test fun PC07U22Bounds(){assertThrows(IllegalArgumentException::class.java){ProductionRules.estimates(-1,1,1)};assertThrows(IllegalArgumentException::class.java){ProductionRules.estimates(1,1000001,1)};assertThrows(IllegalArgumentException::class.java){ProductionRules.estimates(1,1,-1)}}
    @Test fun PC07U23Actual(){val plan=ProductionRules.estimates(20,5,12);val actual=PlanRequest("PRODUCTION",deliveries=listOf(TransferLine("p",3)),reason="finished");assertEquals(100L,plan.minutes);assertEquals(3L,actual.deliveries.single().qty)}
    @Test fun PC07U24Incomplete(){assertEquals(ProductionEstimate(null,3),ProductionRules.combined(listOf(ProductionEstimate(null,2),ProductionEstimate(2,1))))}
}
