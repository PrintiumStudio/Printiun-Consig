package com.printium.consign.domain

import org.junit.Test
import org.junit.Assert.*

class InventoryRulesTest {
    @Test fun U09Positive(){assertEquals(1L,InventoryRules.quantity(1));assertEquals(1_000_000L,InventoryRules.quantity(1_000_000))}
    @Test fun U10Zero(){assertTrue(InventoryRules.low(true,0,null));assertFalse(InventoryRules.low(false,0,5))}
    @Test fun U11NullThreshold(){assertFalse(InventoryRules.low(true,1,null))}
    @Test fun U12Equal(){assertTrue(InventoryRules.low(true,5,5))}
    @Test fun U13Below(){assertTrue(InventoryRules.low(true,4,5));assertFalse(InventoryRules.low(true,6,5))}
    @Test fun U14Delta(){assertEquals(-3L,InventoryRules.delta(10,7,10));assertEquals(3L,InventoryRules.delta(7,10,7));assertThrows(ArithmeticException::class.java){InventoryRules.total(listOf(Long.MAX_VALUE,1))}}
    @Test fun U15NoChange(){assertThrows(IllegalArgumentException::class.java){InventoryRules.delta(3,3,3)};assertEquals(Failure.STALE_REVISION,assertThrows(RuleViolation::class.java){InventoryRules.delta(3,4,5)}.failure)}
    @Test fun U16Bounds(){listOf(-1L,0L,1_000_001L).forEach{assertThrows(IllegalArgumentException::class.java){InventoryRules.quantity(it)}};assertThrows(IllegalArgumentException::class.java){InventoryRules.delta(0,-1,0)}}
}
