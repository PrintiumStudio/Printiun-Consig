package com.printium.consign.data
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object FinanceMigration {
    val V2_V3=object:Migration(2,3){
        override fun migrate(db:SupportSQLiteDatabase){
            db.execSQL("ALTER TABLE visits ADD COLUMN draftRevision INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE visits ADD COLUMN draftTaxCents INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE count_lines ADD COLUMN draftDiscountCents INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE settlements ADD COLUMN merchantNameSnapshot TEXT")
            db.execSQL("ALTER TABLE settlements ADD COLUMN standCodeSnapshot TEXT")
            db.execSQL("UPDATE settings SET schemaVersion=3 WHERE id=1")
        }
    }
}
