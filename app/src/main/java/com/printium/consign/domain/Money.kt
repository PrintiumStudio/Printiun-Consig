package com.printium.consign.domain

import java.math.BigInteger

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
        val commission = BigInteger.valueOf(base).multiply(BigInteger.valueOf(bps.toLong()))
            .add(BigInteger.valueOf(5000)).divide(BigInteger.valueOf(10000)).longValueExact()
        return Split(commission, base - commission)
    }
    fun balance(due: Long, received: Long): Long {
        require(due >= 0 && received >= 0)
        return subtract(due, received)
    }
}
