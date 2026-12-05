package com.printium.consign.domain
import org.junit.Test
import org.junit.Assert.*

class TransferRulesTest{
    private val line=TransferLine("p",1)
    @Test fun PC03U17Distinct(){assertThrows(IllegalArgumentException::class.java){TransferRules.lines("x","x",listOf(line))}}
    @Test fun PC03U18Batch(){assertThrows(IllegalArgumentException::class.java){TransferRules.lines("x","y",emptyList())};assertThrows(IllegalArgumentException::class.java){TransferRules.lines("x","y",(1..101).map{TransferLine(it.toString(),1)})}}
    @Test fun PC03U19Duplicate(){assertThrows(IllegalArgumentException::class.java){TransferRules.lines("x","y",listOf(line,line))}}
    @Test fun PC03U20Quantity(){assertThrows(IllegalArgumentException::class.java){TransferRules.lines("x","y",listOf(line.copy(qty=0)))}}
    @Test fun PC03U21Overflow(){assertThrows(ArithmeticException::class.java){TransferRules.capacity(Long.MAX_VALUE,listOf(line),Long.MAX_VALUE)}}
    @Test fun PC03U22Capacity(){TransferRules.capacity(4,listOf(line),5);assertEquals(Failure.CAPACITY,assertThrows(RuleViolation::class.java){TransferRules.capacity(5,listOf(line),5)}.failure)}
    @Test fun PC03U23Sort(){assertEquals(listOf(line,TransferLine("z",2)),TransferRules.lines("x","y",listOf(TransferLine("z",2),line)))}
    @Test fun PC03U24Stale(){TransferRules.revision(2,2);assertEquals(Failure.STALE_REVISION,assertThrows(RuleViolation::class.java){TransferRules.revision(2,3)}.failure)}
}
