package com.printium.consign.domain

data class CatalogDraft(val sku: String, val name: String, val category: String = "", val variant: String = "",
    val priceCents: Long, val costCents: Long? = null, val reorderPointQty: Long? = null, val active: Boolean = true)
enum class CatalogStatus { ALL, ACTIVE, INACTIVE, LOW, ZERO }
enum class CatalogSort { NAME, SKU, STOCK }
data class CatalogFilter(val query: String = "", val category: String = "", val status: CatalogStatus = CatalogStatus.ALL,
    val sort: CatalogSort = CatalogSort.NAME, val page: Int = 0, val pageSize: Int = 50)
data class CatalogItem(val id: String, val skuNormalized: String, val name: String, val category: String,
    val variant: String, val priceCents: Long, val costCents: Long?, val active: Boolean,
    val reorderPointQty: Long?, val catalogRevision: Long, val centralQty: Long)
data class LocationQuantity(val locationId: String, val label: String, val qty: Long)
data class LedgerFilter(val location: String = "", val type: String = "", val from: Long = 0,
    val to: Long = Long.MAX_VALUE, val page: Int = 0)
