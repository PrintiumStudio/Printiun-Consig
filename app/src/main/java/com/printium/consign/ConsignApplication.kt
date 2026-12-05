package com.printium.consign

import android.app.Application
import com.printium.consign.data.*

class ConsignApplication : Application() {
    private val db by lazy { DatabaseProvider.get(this) }
    val repository by lazy { CoreRepository(db) }
    val catalog by lazy { CatalogReadRepository(db) }
    val operations by lazy { MerchantReadRepository(db) }
    val finance by lazy { FinanceReadRepository(db) }
    val financeJournal by lazy { FinanceOperationJournal(this) }
    val receiptWriter by lazy { ReceiptPdfWriter(this) }
    val planning by lazy { PlanningReadRepository(db) }
    val planningJournal by lazy { PlanningOperationJournal(this) }
    val photos by lazy { PhotoStore(this,db) }
}
