package com.printium.consign.domain
import org.junit.Test
import org.junit.Assert.*
import com.printium.consign.data.*

class FinanceRulesTest{
    @Test fun PC04U11Split(){val t=SettlementRules.totals(listOf(SettlementRules.Line(20,500,0,100)),3000,0);assertEquals(3000L,t.commission);assertEquals(7000L,t.due)}
    @Test fun PC04U12Bps(){assertEquals(Money.Split(0,100),Money.split(100,0));assertEquals(Money.Split(100,0),Money.split(100,10000))}
    @Test fun PC04U13HalfUp(){assertEquals(Money.Split(1,0),Money.split(1,5000))}
    @Test fun PC04U14Aggregate(){val t=SettlementRules.totals(List(2){SettlementRules.Line(1,1,0,0)},5000,0);assertEquals(1L,t.commission)}
    @Test fun PC04U15Tax(){val t=SettlementRules.totals(listOf(SettlementRules.Line(20,500,1000,100)),3000,500);assertEquals(6300L,t.due);assertEquals(500L,t.tax)}
    @Test fun PC04U16Unknown(){assertNull(FinanceRules.margin(SettlementRules.totals(listOf(SettlementRules.Line(1,500,0,null)),3000,0)))}
    @Test fun PC04U17Margin(){assertEquals(250L,FinanceRules.margin(SettlementRules.totals(listOf(SettlementRules.Line(1,500,0,100)),3000,0)));assertThrows(ArithmeticException::class.java){Money.gross(Long.MAX_VALUE,2)}}
    @Test fun PC04U18Usd(){assertEquals(525L,CatalogRules.parseUsd("5,25"));assertThrows(IllegalArgumentException::class.java){CatalogRules.parseUsd("1.001")}}
    @Test fun PC04U19Status(){assertEquals("UNPAID",FinanceRules.status("CLOSED",10,0));assertEquals("PARTIAL",FinanceRules.status("CLOSED",10,1));assertEquals("PAID",FinanceRules.status("CLOSED",0,0));assertEquals("OVERPAID",FinanceRules.status("CLOSED",10,11));assertEquals("REVERSED",FinanceRules.status("REVERSED",10,0))}
    @Test fun PC04U20Fingerprint(){val a=FinanceRules.fingerprint(listOf("ab","c"));assertNotEquals(a,FinanceRules.fingerprint(listOf("a","bc")));assertEquals(a,FinanceRules.fingerprint(listOf("ab","c")));assertThrows(RuleViolation::class.java){FinanceRules.verify(a,"other")}}
}
