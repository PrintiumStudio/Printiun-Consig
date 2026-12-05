package com.printium.consign.domain

object Money {
    fun add(a: Long, b: Long): Long = Math.addExact(a, b)
    fun subtract(a: Long, b: Long): Long = Math.subtractExact(a, b)
    fun gross(quantity: Long, priceCents: Long): Long {
        require(quantity >= 0 && priceCents >= 0)
        return Math.multiplyExact(quantity, priceCents)
    }
    fun net(gross: Long, discount: Long): Long {
        require(gross >= 0 && discount in 0..gross)
        return gross - discount
    }
    data class Split(val commission: Long, val printium: Long)
    fun split(base: Long, bps: Int): Split {
        require(base >= 0 && bps in 0..10000)
        // Quotient contribution is <= base; remainder contribution is bounded by 99,990,000.
        // No BigInteger.longValueExact (Android API 31+); all supported devices use integer cents.
        val whole = Math.multiplyExact(base / 10000, bps.toLong())
        val fraction = (base % 10000 * bps + 5000) / 10000
        val commission = Math.addExact(whole, fraction)
        return Split(commission, base - commission)
    }
    fun balance(due: Long, received: Long): Long {
        require(due >= 0 && received >= 0)
        return subtract(due, received)
    }
}
