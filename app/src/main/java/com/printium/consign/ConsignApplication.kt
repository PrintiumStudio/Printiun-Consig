package com.printium.consign

import android.app.Application
import com.printium.consign.data.*

class ConsignApplication : Application() {
    private val db by lazy { DatabaseProvider.get(this) }
    val repository by lazy { CoreRepository(db) }
    val catalog by lazy { CatalogReadRepository(db) }
    val operations by lazy { MerchantReadRepository(db) }
    val photos by lazy { PhotoStore(this,db) }
}
