package com.printium.consign.domain
import org.junit.Test
import org.junit.Assert.*

class StandRulesTest{
    @Test fun PC03U09Code(){assertEquals("A-1",StandRules.code(" a-1 "))}
    @Test fun PC03U10InvalidCode(){assertThrows(IllegalArgumentException::class.java){StandRules.code("a/b")}}
    @Test fun PC03U11Date(){assertEquals("2026-12-05",StandRules.date("2026-12-05"));assertThrows(java.time.format.DateTimeParseException::class.java){StandRules.date("2026-02-30")}}
    @Test fun PC03U12Positive(){assertEquals(1L,StandRules.capacity(1));assertThrows(IllegalArgumentException::class.java){StandRules.capacity(0)}}
    @Test fun PC03U13Limit(){assertEquals(1000000L,StandRules.capacity(1000000));assertThrows(IllegalArgumentException::class.java){StandRules.capacity(1000001)}}
    @Test fun PC03U14Occupied(){assertEquals(5L,StandRules.total(listOf(2L,3L)));StandRules.checkCapacity(5,5);assertEquals(Failure.CAPACITY,assertThrows(RuleViolation::class.java){StandRules.checkCapacity(6,5)}.failure)}
    @Test fun PC03U15Overflow(){assertThrows(ArithmeticException::class.java){StandRules.total(listOf(Long.MAX_VALUE,1))}}
    @Test fun PC03U16Deactivate(){StandRules.canDeactivate(0,0);assertEquals(Failure.CANCEL_BLOCKED,assertThrows(RuleViolation::class.java){StandRules.canDeactivate(1,0)}.failure);assertEquals(Failure.OPEN_VISIT,assertThrows(RuleViolation::class.java){StandRules.canDeactivate(0,1)}.failure)}
}
