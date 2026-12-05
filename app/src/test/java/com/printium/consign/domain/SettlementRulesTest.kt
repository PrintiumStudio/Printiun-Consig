package com.printium.consign.domain

import org.junit.Assert.*
import org.junit.Test

class SettlementRulesTest {
    @Test fun taxSeparated() { val t=SettlementRules.totals(listOf(SettlementRules.Line(20,500,0,100)),3000,600); assertEquals(7000L,t.due); assertEquals(600L,t.tax); assertEquals(2000L,t.productionCost) }
    @Test fun discountBeforeCommission() { val t=SettlementRules.totals(listOf(SettlementRules.Line(2,500,100,100)),3000,0); assertEquals(900L,t.net); assertEquals(270L,t.commission) }
    @Test fun unknownCost() { assertNull(SettlementRules.totals(listOf(SettlementRules.Line(1,500,0,null)),3000,0).productionCost) }
    @Test fun mixedCostUnknown() { assertNull(SettlementRules.totals(listOf(SettlementRules.Line(1,500,0,100),SettlementRules.Line(1,500,0,null)),3000,0).productionCost) }
    @Test fun zeroQuantity() { assertThrows(IllegalArgumentException::class.java){SettlementRules.totals(listOf(SettlementRules.Line(0,500,0,100)),3000,0)} }
    @Test fun negativeTax() { assertThrows(IllegalArgumentException::class.java){SettlementRules.totals(emptyList(),3000,-1)} }
    @Test fun negativeCost() { assertThrows(IllegalArgumentException::class.java){SettlementRules.totals(listOf(SettlementRules.Line(1,500,0,-1)),3000,0)} }
    @Test fun singleDay() { SettlementRules.period("2026-12-01","2026-12-01") }
    @Test fun reversedPeriod() { assertThrows(IllegalArgumentException::class.java){SettlementRules.period("2026-12-02","2026-12-01")} }
    @Test fun invalidDate() { assertThrows(java.time.format.DateTimeParseException::class.java){SettlementRules.period("2026-02-30","2026-03-01")} }
    @Test fun paymentZero() { assertThrows(IllegalArgumentException::class.java){SettlementRules.payment(0)} }
    @Test fun cancelPaid() { assertEquals(Failure.CANCEL_BLOCKED,assertThrows(RuleViolation::class.java){SettlementRules.cancellable(1,true,"reason")}.failure) }
    @Test fun cancelNoPhysicalReturn() { assertEquals(Failure.CANCEL_BLOCKED,assertThrows(RuleViolation::class.java){SettlementRules.cancellable(0,false,"reason")}.failure) }
    @Test fun cancelValid() { SettlementRules.cancellable(0,true,"physical return confirmed") }
}
