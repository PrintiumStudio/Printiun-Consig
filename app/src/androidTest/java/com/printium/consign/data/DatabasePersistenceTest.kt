package com.printium.consign.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DatabasePersistenceTest {
    private lateinit var context: Context
    private lateinit var db: ConsignDatabase
    private val name="pc01-test-persistence.db"
    private fun open() = Room.databaseBuilder(context,ConsignDatabase::class.java,name).build()
    @Before fun setup() { context=ApplicationProvider.getApplicationContext(); context.deleteDatabase(name); db=open() }
    @After fun tearDown() { db.close(); context.deleteDatabase(name) }
    @Test fun schemaHasFourteenTables() { runBlocking {
        CoreRepository(db).initialize()
        val expected=setOf("products","photos","merchants","stands","locations","stock_movements","stock_balances","visits","count_lines","settlements","sale_lines","payments","audit_events","settings")
        val actual=mutableSetOf<String>()
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            db.openHelper.readableDatabase.query("SELECT name FROM sqlite_master WHERE type='table'").use{ c -> while(c.moveToNext()) actual.add(c.getString(0)) }
        }
        assertEquals(expected,actual.filterNot{it.startsWith("sqlite_") || it in setOf("room_master_table","android_metadata")}.toSet())
    } }
    @Test fun centralAndSettingsIdempotent() { runBlocking {
        val repo=CoreRepository(db); repo.initialize(); repo.initialize()
        assertEquals(1,db.coreDao().centralCount()); assertEquals(3000,db.coreDao().settings()?.defaultCommissionBps)
    } }
    @Test fun persistedBalancesAcrossReopen() { runBlocking {
        val f=fixture(CoreRepository(db),db.coreDao()); db.close(); db=open()
        assertEquals(50L,db.coreDao().balance(f.location,f.product)); assertEquals(1,db.coreDao().centralCount())
    } }
    @Test fun persistedSettlementAndPayment() { runBlocking {
        val repo=CoreRepository(db); val f=fixture(repo,db.coreDao()); val s=closeTwenty(repo,f); success(repo.recordPayment("payment",s,2000,"CASH")); db.close(); db=open()
        assertEquals(5000L,CoreRepository(db).paymentBalance(s))
    } }
    @Test fun foreignKeyRejectsOrphan() { runBlocking {
        var rejected=false
        try { db.coreDao().insertStand(Stand("bad","missing","BAD",5,"2026-12-01")) } catch(e:android.database.sqlite.SQLiteConstraintException) { rejected=true }
        assertTrue(rejected); assertNull(db.coreDao().stand("bad"))
    } }
    @Test fun schemaVersionOneAndPrivateFile() { runBlocking {
        CoreRepository(db).initialize()
        val version=kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO){ db.openHelper.readableDatabase.version }
        assertEquals(1,version); assertTrue(context.getDatabasePath(name).exists())
        assertTrue(context.getDatabasePath(name).canonicalPath.startsWith(context.applicationInfo.dataDir+"/"))
    } }
}
