package com.printium.consign.domain

import org.junit.Test
import org.junit.Assert.*

class CatalogRulesTest {
    @Test fun U01SkuRoot(){assertEquals("FUT-01",CatalogRules.sku(" fut-01 "))}
    @Test fun U02SkuInvalid(){listOf("", "x".repeat(65), "x\ny","a/b","é").forEach{assertThrows(IllegalArgumentException::class.java){CatalogRules.sku(it)}}}
    @Test fun U03NormalizedCollision(){assertEquals(CatalogRules.sku("a_01"),CatalogRules.sku(" A_01 "));assertNotEquals(CatalogRules.sku("a_01"),CatalogRules.sku("a_02"))}
    @Test fun U04TextBounds(){assertEquals("A",CatalogRules.text(" A ",120,true));assertThrows(IllegalArgumentException::class.java){CatalogRules.text("",120,true)};assertThrows(IllegalArgumentException::class.java){CatalogRules.text("x".repeat(81),80)};assertThrows(IllegalArgumentException::class.java){CatalogRules.text("a\u0000",80)}}
    @Test fun U05ExactUsd(){assertEquals(0L,CatalogRules.parseUsd("0"));assertEquals(501L,CatalogRules.parseUsd("5.01"));assertEquals(550L,CatalogRules.parseUsd("5,5"));assertEquals(99_999_999L,CatalogRules.parseUsd("999999.99"))}
    @Test fun U06InvalidUsd(){listOf("-1","+1","1e3","1,234.56","0.001","NaN").forEach{assertThrows(IllegalArgumentException::class.java){CatalogRules.parseUsd(it)}}}
    @Test fun U07Overflow(){assertThrows(IllegalArgumentException::class.java){CatalogRules.parseUsd("999999999999999999")};assertThrows(ArithmeticException::class.java){CatalogRules.nextRevision(Long.MAX_VALUE,Long.MAX_VALUE)}}
    @Test fun U08ThresholdRevision(){assertNull(CatalogRules.threshold(null));assertEquals(0L,CatalogRules.threshold(0)!!);assertThrows(IllegalArgumentException::class.java){CatalogRules.threshold(1_000_001)};assertEquals(1L,CatalogRules.nextRevision(0,0));assertEquals(Failure.STALE_REVISION,assertThrows(RuleViolation::class.java){CatalogRules.nextRevision(0,1)}.failure)}
}
