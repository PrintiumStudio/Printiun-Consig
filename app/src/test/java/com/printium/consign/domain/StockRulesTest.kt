package com.printium.consign.domain

import org.junit.Assert.*
import org.junit.Test

class StockRulesTest {
    @Test fun debitExact() { assertEquals(0L,StockRules.debit(5,5)) }
    @Test fun debitInsufficient() { assertEquals(Failure.INSUFFICIENT_STOCK,assertThrows(RuleViolation::class.java){StockRules.debit(1,2)}.failure) }
    @Test fun zeroMovement() { assertThrows(IllegalArgumentException::class.java){StockRules.credit(0,0)} }
    @Test fun negativeBalance() { assertThrows(IllegalArgumentException::class.java){StockRules.credit(-1,1)} }
    @Test fun creditOverflow() { assertThrows(ArithmeticException::class.java){StockRules.credit(Long.MAX_VALUE,1)} }
    @Test fun capacityEqual() { StockRules.capacity(20,30,50) }
    @Test fun capacityExceeded() { assertEquals(Failure.CAPACITY,assertThrows(RuleViolation::class.java){StockRules.capacity(49,2,50)}.failure) }
    @Test fun sameLocation() { assertThrows(IllegalArgumentException::class.java){StockRules.distinct("a","a")} }
    @Test fun classifiedCount() { StockRules.reconcile(StockRules.Count(50,28,20,0,2,0,0)) }
    @Test fun unresolvedCount() { assertEquals(Failure.UNRESOLVED_COUNT,assertThrows(RuleViolation::class.java){StockRules.reconcile(StockRules.Count(5,4,0,0,0,0,1))}.failure) }
}
