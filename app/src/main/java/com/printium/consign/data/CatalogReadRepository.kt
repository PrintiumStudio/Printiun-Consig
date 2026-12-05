package com.printium.consign.data

import com.printium.consign.domain.*

class CatalogReadRepository(private val db: ConsignDatabase) {
    private val dao = db.coreDao()
    fun catalog(filter: CatalogFilter): kotlinx.coroutines.flow.Flow<List<CatalogItem>> {
        require(filter.page >= 0 && filter.pageSize in 1..100)
        return dao.observeCatalog(CoreRepository.CENTRAL,CatalogRules.like(filter.query),
            CatalogRules.text(filter.category,200),filter.status.name,filter.sort.name,
            filter.pageSize,Math.multiplyExact(filter.page.toLong(),filter.pageSize.toLong()))
    }
    fun product(id:String)=dao.observeProduct(id)
    fun balances(id:String)=dao.observeLocationQuantities(id)
    fun ledger(id:String,filter:LedgerFilter=LedgerFilter()): kotlinx.coroutines.flow.Flow<List<StockMovement>> {
        require(filter.page>=0 && filter.from>=0 && filter.to>=filter.from)
        return dao.observeLedger(id,filter.location,filter.type,filter.from,filter.to,50,filter.page.toLong()*50)
    }
    suspend fun photo(id:String)=dao.photo(id)
}
