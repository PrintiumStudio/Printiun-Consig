package com.printium.consign.data

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object CatalogMigration {
    val V1_V2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE products ADD COLUMN reorderPointQty INTEGER")
            db.execSQL("ALTER TABLE products ADD COLUMN catalogRevision INTEGER NOT NULL DEFAULT 0")
            db.execSQL("UPDATE settings SET schemaVersion=2 WHERE id=1")
        }
    }
}
