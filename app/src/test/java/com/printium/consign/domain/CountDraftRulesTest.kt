package com.printium.consign.domain
import org.junit.Test
import org.junit.Assert.*
import com.printium.consign.data.*

class CountDraftRulesTest{
    private val row=CountLine("v","p",50,0,0,0,0,0,50)
    private fun edit(counted:Long=0,sold:Long=0,lost:Long=0,damaged:Long=0,returned:Long=0,discount:Long=0)=CountDraftRules.apply(row,CountEdit("p",counted,sold,lost,damaged,returned,discount),500)
    @Test fun PC04U01Zero(){val r=CountDraftRules.apply(row.copy(expectedQty=0),CountEdit("p",0,0,0,0,0),500);assertTrue(CountDraftRules.ready(r))}
    @Test fun PC04U02Partial(){assertEquals(30L,edit(20).unresolvedQty)}
    @Test fun PC04U03Missing(){val r=edit(49);assertEquals(0L,r.soldQty);assertFalse(CountDraftRules.ready(r))}
    @Test fun PC04U04Sold(){val r=edit(30,20);assertTrue(CountDraftRules.ready(r));assertEquals(20L,r.soldQty)}
    @Test fun PC04U05Loss(){val r=edit(49,lost=1);assertTrue(CountDraftRules.ready(r));assertEquals(0L,r.soldQty)}
    @Test fun PC04U06Damage(){assertTrue(CountDraftRules.ready(edit(49,damaged=1)))}
    @Test fun PC04U07Return(){assertTrue(CountDraftRules.ready(edit(49,returned=1)))}
    @Test fun PC04U08Surplus(){val r=edit(51);assertFalse(CountDraftRules.ready(r));assertEquals(1L,CountDraftRules.surplus(r))}
    @Test fun PC04U09Bounds(){assertThrows(IllegalArgumentException::class.java){edit(-1)};assertThrows(ArithmeticException::class.java){edit(Long.MAX_VALUE,1)}}
    @Test fun PC04U10Discount(){assertThrows(IllegalArgumentException::class.java){edit(50,discount=1)};assertThrows(IllegalArgumentException::class.java){edit(49,1,discount=501)};assertEquals(500L,edit(49,1,discount=500).draftDiscountCents)}
}
