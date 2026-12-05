package com.printium.consign.domain

object InventoryRules {
    fun quantity(value: Long): Long = value.also { require(it in 1..CatalogRules.MAX_QTY) }
    fun low(active: Boolean, qty: Long, threshold: Long?): Boolean {
        require(qty >= 0); CatalogRules.threshold(threshold)
        return active && (qty == 0L || threshold != null && qty <= threshold)
    }
    fun delta(expected: Long, counted: Long, current: Long): Long {
        require(expected >= 0 && counted >= 0 && current >= 0)
        if (expected != current) throw RuleViolation(Failure.STALE_REVISION)
        val difference = Math.subtractExact(counted, expected)
        require(difference != 0L && difference in -CatalogRules.MAX_QTY..CatalogRules.MAX_QTY)
        return difference
    }
    fun total(values: Iterable<Long>): Long = values.fold(0L) { a, b -> require(b >= 0); Math.addExact(a,b) }
}
