package com.printium.consign.domain

import java.util.Locale

object CatalogRules {
    const val MAX_CENTS = 99_999_999L
    const val MAX_QTY = 1_000_000L
    fun sku(value: String): String = value.trim().uppercase(Locale.ROOT).also {
        require(it.matches(Regex("[A-Z0-9._-]{1,64}")) && value.none(Char::isISOControl))
    }
    fun text(value: String, max: Int, required: Boolean = false): String = value.trim().also {
        require(it.length <= max && (!required || it.isNotEmpty()) && value.none(Char::isISOControl))
    }
    fun cents(value: Long): Long = value.also { require(it in 0..MAX_CENTS) }
    fun parseUsd(raw: String): Long {
        val value = raw.trim()
        require(value.matches(Regex("[0-9]{1,6}([.,][0-9]{1,2})?")))
        val pieces = value.replace(',', '.').split('.')
        return cents(Math.addExact(Math.multiplyExact(pieces[0].toLong(), 100L),
            pieces.getOrNull(1)?.padEnd(2, '0')?.toLong() ?: 0L))
    }
    fun threshold(value: Long?): Long? = value.also { require(it == null || it in 0..MAX_QTY) }
    fun nextRevision(expected: Long, current: Long): Long {
        require(expected >= 0 && current >= 0)
        if (expected != current) throw RuleViolation(Failure.STALE_REVISION)
        return Math.addExact(current, 1L)
    }
    fun like(raw: String): String = "%" + text(raw, 200).replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%"
    fun draft(value: CatalogDraft): CatalogDraft = value.copy(
        sku = sku(value.sku), name = text(value.name, 120, true), category = text(value.category, 80),
        variant = text(value.variant, 80), priceCents = cents(value.priceCents),
        costCents = value.costCents?.let(::cents), reorderPointQty = threshold(value.reorderPointQty))
}
