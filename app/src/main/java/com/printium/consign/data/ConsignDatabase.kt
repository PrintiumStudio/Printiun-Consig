package com.printium.consign.data

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(entities=[Photo::class, Product::class, Merchant::class, Stand::class, Location::class, StockMovement::class, StockBalance::class, Visit::class, CountLine::class, Settlement::class, SaleLine::class, Payment::class, AuditEvent::class, Settings::class], version=1, exportSchema=true)
abstract class ConsignDatabase : RoomDatabase() {
    internal abstract fun coreDao(): CoreDao
}
