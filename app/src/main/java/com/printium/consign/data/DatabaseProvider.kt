package com.printium.consign.data

import android.content.Context
import androidx.room.Room

object DatabaseProvider {
    @Volatile private var instance: ConsignDatabase? = null
    fun get(context: Context): ConsignDatabase = instance ?: synchronized(this) {
        instance ?: Room.databaseBuilder(context.applicationContext, ConsignDatabase::class.java,
            "printium-consign.db").addMigrations(CatalogMigration.V1_V2,FinanceMigration.V2_V3).build().also { instance = it }
    }
}
