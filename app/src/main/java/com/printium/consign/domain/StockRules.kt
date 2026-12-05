package com.printium.consign.domain

object StockRules {
    fun debit(balance: Long, quantity: Long): Long {
        require(balance >= 0 && quantity > 0)
        if (quantity > balance) throw RuleViolation(Failure.INSUFFICIENT_STOCK)
        return balance - quantity
    }
    fun credit(balance: Long, quantity: Long): Long {
        require(balance >= 0 && quantity > 0)
        return Math.addExact(balance, quantity)
    }
    fun capacity(total: Long, added: Long, limit: Long) {
        require(total >= 0 && added >= 0 && limit > 0)
        if (Math.addExact(total, added) > limit) throw RuleViolation(Failure.CAPACITY)
    }
    fun distinct(from: String?, to: String?) {
        require((from != null || to != null) && from != to)
    }
    data class Count(val expected: Long, val counted: Long, val sold: Long,
        val lost: Long, val damaged: Long, val returned: Long, val unresolved: Long)
    fun reconcile(c: Count) {
        val quantities = listOf(c.counted, c.sold, c.lost, c.damaged, c.returned, c.unresolved)
        require(c.expected >= 0 && quantities.all { it >= 0 })
        if (quantities.fold(0L, Math::addExact) != c.expected || c.unresolved != 0L)
            throw RuleViolation(Failure.UNRESOLVED_COUNT)
    }
}
