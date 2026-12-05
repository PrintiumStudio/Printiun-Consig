package com.printium.consign.domain

import java.time.LocalDate

object SettlementRules {
    data class Line(val quantity: Long, val price: Long, val discount: Long, val cost: Long?)
    data class Totals(val gross: Long, val discounts: Long, val net: Long, val tax: Long,
        val commission: Long, val due: Long, val productionCost: Long?)
    fun totals(lines: List<Line>, bps: Int, tax: Long): Totals {
        require(tax >= 0)
        var gross = 0L; var discounts = 0L; var cost = 0L; var unknownCost = false
        for (line in lines) {
            require(line.quantity > 0 && (line.cost == null || line.cost >= 0))
            val amount = Money.gross(line.quantity, line.price)
            Money.net(amount, line.discount)
            gross = Money.add(gross, amount)
            discounts = Money.add(discounts, line.discount)
            if (line.cost == null) unknownCost = true
            else cost = Money.add(cost, Money.gross(line.quantity, line.cost))
        }
        val net = Money.net(gross, discounts)
        val split = Money.split(net, bps)
        return Totals(gross, discounts, net, tax, split.commission, split.printium,
            if (unknownCost) null else cost)
    }
    fun period(start: String, end: String) {
        val first = LocalDate.parse(start); val last = LocalDate.parse(end)
        require(first.toString() == start && last.toString() == end && !last.isBefore(first))
    }
    fun payment(amount: Long) { require(amount > 0) }
    fun cancellable(received: Long, returned: Boolean, reason: String) {
        require(reason.isNotBlank())
        if (received != 0L || !returned) throw RuleViolation(Failure.CANCEL_BLOCKED)
    }
}
