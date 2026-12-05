package com.printium.consign.domain

import org.junit.Assert.*
import org.junit.Test

class MoneyTest {
    @Test fun split100() { assertEquals(Money.Split(3000,7000),Money.split(10000,3000)) }
    @Test fun roundHalfUp() { assertEquals(Money.Split(2,3),Money.split(5,3000)) }
    @Test fun zeroCommission() { assertEquals(Money.Split(0,100),Money.split(100,0)) }
    @Test fun fullCommission() { assertEquals(Money.Split(100,0),Money.split(100,10000)); assertEquals(Money.Split(Long.MAX_VALUE,0),Money.split(Long.MAX_VALUE,10000)) }
    @Test fun rejectNegativeBase() { assertThrows(IllegalArgumentException::class.java){Money.split(-1,3000)} }
    @Test fun rejectRate() { assertThrows(IllegalArgumentException::class.java){Money.split(100,10001)} }
    @Test fun grossExact() { assertEquals(10000L,Money.gross(20,500)) }
    @Test fun multiplyOverflow() { assertThrows(ArithmeticException::class.java){Money.gross(Long.MAX_VALUE,2)} }
    @Test fun addOverflow() { assertThrows(ArithmeticException::class.java){Money.add(Long.MAX_VALUE,1)} }
    @Test fun discountBound() { assertThrows(IllegalArgumentException::class.java){Money.net(100,101)} }
    @Test fun discountExact() { assertEquals(80L,Money.net(100,20)) }
    @Test fun excessVisible() { assertEquals(-100L,Money.balance(7000,7100)) }
}
