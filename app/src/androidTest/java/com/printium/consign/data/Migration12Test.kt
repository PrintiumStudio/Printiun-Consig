package com.printium.consign.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.printium.consign.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Migration12Test {
    private lateinit var context:Context
    private val name="pc02-migration-test.db"
    private var room:ConsignDatabase?=null
    private val ddl=listOf(
        """CREATE TABLE IF NOT EXISTS `photos` (`id` TEXT NOT NULL, `relativePath` TEXT NOT NULL, `mime` TEXT NOT NULL, `sha256` TEXT NOT NULL, PRIMARY KEY(`id`))""",
        """CREATE UNIQUE INDEX IF NOT EXISTS `index_photos_relativePath` ON `photos` (`relativePath`)""",
        """CREATE TABLE IF NOT EXISTS `products` (`id` TEXT NOT NULL, `skuNormalized` TEXT NOT NULL, `name` TEXT NOT NULL, `category` TEXT NOT NULL, `variant` TEXT NOT NULL, `photoId` TEXT, `priceCents` INTEGER NOT NULL, `costCents` INTEGER, `active` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`photoId`) REFERENCES `photos`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )""",
        """CREATE UNIQUE INDEX IF NOT EXISTS `index_products_skuNormalized` ON `products` (`skuNormalized`)""",
        """CREATE INDEX IF NOT EXISTS `index_products_photoId` ON `products` (`photoId`)""",
        """CREATE TABLE IF NOT EXISTS `merchants` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `contact` TEXT NOT NULL, `address` TEXT NOT NULL, `commissionBps` INTEGER NOT NULL, `visitDay` INTEGER NOT NULL, `active` INTEGER NOT NULL, PRIMARY KEY(`id`))""",
        """CREATE TABLE IF NOT EXISTS `stands` (`id` TEXT NOT NULL, `merchantId` TEXT NOT NULL, `normalizedCode` TEXT NOT NULL, `capacity` INTEGER NOT NULL, `installedDate` TEXT NOT NULL, `active` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`merchantId`) REFERENCES `merchants`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )""",
        """CREATE UNIQUE INDEX IF NOT EXISTS `index_stands_normalizedCode` ON `stands` (`normalizedCode`)""",
        """CREATE INDEX IF NOT EXISTS `index_stands_merchantId` ON `stands` (`merchantId`)""",
        """CREATE TABLE IF NOT EXISTS `locations` (`id` TEXT NOT NULL, `type` TEXT NOT NULL, `standId` TEXT, PRIMARY KEY(`id`), FOREIGN KEY(`standId`) REFERENCES `stands`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )""",
        """CREATE UNIQUE INDEX IF NOT EXISTS `index_locations_standId` ON `locations` (`standId`)""",
        """CREATE TABLE IF NOT EXISTS `stock_movements` (`id` TEXT NOT NULL, `eventId` TEXT NOT NULL, `productId` TEXT NOT NULL, `fromLocationId` TEXT, `toLocationId` TEXT, `qty` INTEGER NOT NULL, `type` TEXT NOT NULL, `occurredAt` INTEGER NOT NULL, `referenceId` TEXT NOT NULL, `reason` TEXT NOT NULL, `reversalOf` TEXT, PRIMARY KEY(`id`), FOREIGN KEY(`productId`) REFERENCES `products`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT , FOREIGN KEY(`fromLocationId`) REFERENCES `locations`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT , FOREIGN KEY(`toLocationId`) REFERENCES `locations`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT , FOREIGN KEY(`reversalOf`) REFERENCES `stock_movements`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )""",
        """CREATE UNIQUE INDEX IF NOT EXISTS `index_stock_movements_eventId` ON `stock_movements` (`eventId`)""",
        """CREATE UNIQUE INDEX IF NOT EXISTS `index_stock_movements_reversalOf` ON `stock_movements` (`reversalOf`)""",
        """CREATE INDEX IF NOT EXISTS `index_stock_movements_referenceId` ON `stock_movements` (`referenceId`)""",
        """CREATE INDEX IF NOT EXISTS `index_stock_movements_productId` ON `stock_movements` (`productId`)""",
        """CREATE INDEX IF NOT EXISTS `index_stock_movements_fromLocationId` ON `stock_movements` (`fromLocationId`)""",
        """CREATE INDEX IF NOT EXISTS `index_stock_movements_toLocationId` ON `stock_movements` (`toLocationId`)""",
        """CREATE TABLE IF NOT EXISTS `stock_balances` (`locationId` TEXT NOT NULL, `productId` TEXT NOT NULL, `qty` INTEGER NOT NULL, PRIMARY KEY(`locationId`, `productId`), FOREIGN KEY(`locationId`) REFERENCES `locations`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT , FOREIGN KEY(`productId`) REFERENCES `products`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )""",
        """CREATE INDEX IF NOT EXISTS `index_stock_balances_productId` ON `stock_balances` (`productId`)""",
        """CREATE TABLE IF NOT EXISTS `visits` (`id` TEXT NOT NULL, `standId` TEXT NOT NULL, `periodStart` TEXT NOT NULL, `periodEnd` TEXT NOT NULL, `status` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `stockRevision` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`standId`) REFERENCES `stands`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )""",
        """CREATE INDEX IF NOT EXISTS `index_visits_standId_periodStart_periodEnd` ON `visits` (`standId`, `periodStart`, `periodEnd`)""",
        """CREATE TABLE IF NOT EXISTS `count_lines` (`visitId` TEXT NOT NULL, `productId` TEXT NOT NULL, `expectedQty` INTEGER NOT NULL, `countedQty` INTEGER NOT NULL, `soldQty` INTEGER NOT NULL, `lostQty` INTEGER NOT NULL, `damagedQty` INTEGER NOT NULL, `returnedQty` INTEGER NOT NULL, `unresolvedQty` INTEGER NOT NULL, PRIMARY KEY(`visitId`, `productId`), FOREIGN KEY(`visitId`) REFERENCES `visits`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT , FOREIGN KEY(`productId`) REFERENCES `products`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )""",
        """CREATE INDEX IF NOT EXISTS `index_count_lines_productId` ON `count_lines` (`productId`)""",
        """CREATE TABLE IF NOT EXISTS `settlements` (`id` TEXT NOT NULL, `visitId` TEXT NOT NULL, `periodStart` TEXT NOT NULL, `periodEnd` TEXT NOT NULL, `commissionBps` INTEGER NOT NULL, `grossCents` INTEGER NOT NULL, `adjustmentCents` INTEGER NOT NULL, `taxCents` INTEGER NOT NULL, `commissionCents` INTEGER NOT NULL, `printiumDueCents` INTEGER NOT NULL, `status` TEXT NOT NULL, `confirmedAt` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`visitId`) REFERENCES `visits`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )""",
        """CREATE UNIQUE INDEX IF NOT EXISTS `index_settlements_visitId` ON `settlements` (`visitId`)""",
        """CREATE TABLE IF NOT EXISTS `sale_lines` (`id` TEXT NOT NULL, `settlementId` TEXT NOT NULL, `productId` TEXT NOT NULL, `skuSnapshot` TEXT NOT NULL, `nameSnapshot` TEXT NOT NULL, `qty` INTEGER NOT NULL, `priceCents` INTEGER NOT NULL, `costCents` INTEGER, `discountCents` INTEGER NOT NULL, `netCents` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`settlementId`) REFERENCES `settlements`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT , FOREIGN KEY(`productId`) REFERENCES `products`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )""",
        """CREATE UNIQUE INDEX IF NOT EXISTS `index_sale_lines_settlementId_productId` ON `sale_lines` (`settlementId`, `productId`)""",
        """CREATE TABLE IF NOT EXISTS `payments` (`id` TEXT NOT NULL, `settlementId` TEXT NOT NULL, `amountCents` INTEGER NOT NULL, `method` TEXT NOT NULL, `paidAt` INTEGER NOT NULL, `reference` TEXT NOT NULL, `reversalOf` TEXT, PRIMARY KEY(`id`), FOREIGN KEY(`settlementId`) REFERENCES `settlements`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT , FOREIGN KEY(`reversalOf`) REFERENCES `payments`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )""",
        """CREATE UNIQUE INDEX IF NOT EXISTS `index_payments_reversalOf` ON `payments` (`reversalOf`)""",
        """CREATE INDEX IF NOT EXISTS `index_payments_settlementId` ON `payments` (`settlementId`)""",
        """CREATE TABLE IF NOT EXISTS `audit_events` (`id` TEXT NOT NULL, `operationId` TEXT NOT NULL, `entity` TEXT NOT NULL, `action` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, `reason` TEXT NOT NULL, `requestDigest` TEXT NOT NULL, `resultRef` TEXT NOT NULL, PRIMARY KEY(`id`))""",
        """CREATE UNIQUE INDEX IF NOT EXISTS `index_audit_events_operationId` ON `audit_events` (`operationId`)""",
        """CREATE TABLE IF NOT EXISTS `settings` (`id` INTEGER NOT NULL, `schemaVersion` INTEGER NOT NULL, `locale` TEXT NOT NULL, `timezone` TEXT NOT NULL, `defaultCommissionBps` INTEGER NOT NULL, `currency` TEXT NOT NULL, `backupEnabled` INTEGER NOT NULL, PRIMARY KEY(`id`))""",
        """CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)""",
        """INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, 'e02d4c5702d7d2765b71cfbe68b393b6')"""
    )
    private val rows=listOf(
        """INSERT INTO photos VALUES('photo','legacy.jpg','image/jpeg','legacyhash')""",
        """INSERT INTO products VALUES('p','LEGACY','Old','Cat','Blue','photo',500,100,1)""",
        """INSERT INTO merchants VALUES('m','Store','','',3000,1,1)""",
        """INSERT INTO stands VALUES('s','m','STAND',50,'2026-12-01',1)""",
        """INSERT INTO locations VALUES('00000000-0000-0000-0000-000000000001','CENTRAL',NULL)""",
        """INSERT INTO locations VALUES('loc','STAND','s')""",
        """INSERT INTO stock_movements VALUES('move','event','p',NULL,'00000000-0000-0000-0000-000000000001',5,'PRODUCTION',1,'ref','',NULL)""",
        """INSERT INTO stock_balances VALUES('00000000-0000-0000-0000-000000000001','p',5)""",
        """INSERT INTO visits VALUES('v','s','2026-12-01','2026-12-07','CLOSED',1,0)""",
        """INSERT INTO count_lines VALUES('v','p',1,0,1,0,0,0,0)""",
        """INSERT INTO settlements VALUES('set','v','2026-12-01','2026-12-07',3000,500,0,0,150,350,'CLOSED',1)""",
        """INSERT INTO sale_lines VALUES('sale','set','p','LEGACY','Old',1,500,100,0,500)""",
        """INSERT INTO payments VALUES('pay','set',100,'CASH',1,'',NULL)""",
        """INSERT INTO audit_events VALUES('audit','op','p','PRODUCT_CREATE',1,'','digest','p')""",
        """INSERT INTO settings VALUES(1,1,'pt-BR','America/New_York',3000,'USD',0)"""
    )
    @Before fun setup(){context=ApplicationProvider.getApplicationContext();context.deleteDatabase(name)}
    @After fun close(){room?.close();context.deleteDatabase(name)}
    private fun createV1(){
        val db=context.openOrCreateDatabase(name,Context.MODE_PRIVATE,null)
        db.use{ it.setForeignKeyConstraintsEnabled(true);it.beginTransaction();try{ddl.forEach(it::execSQL);rows.forEach(it::execSQL);it.version=1;it.setTransactionSuccessful()}finally{it.endTransaction()} }
    }
    private fun openV2Fixture(){
        val factory=androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory()
        val helper=factory.create(androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context).name(name).callback(object:androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(2){
            override fun onCreate(db:androidx.sqlite.db.SupportSQLiteDatabase){error("Expected v1 fixture")}
            override fun onUpgrade(db:androidx.sqlite.db.SupportSQLiteDatabase,oldVersion:Int,newVersion:Int){
                assertEquals(1,oldVersion);assertEquals(2,newVersion);CatalogMigration.V1_V2.migrate(db)
                db.execSQL("UPDATE room_master_table SET identity_hash='1fc97be3b97b79800432211280953d35' WHERE id=42")
            }
        }).build())
        try{val d=helper.writableDatabase;assertEquals(2,d.version);d.query("PRAGMA table_info(products)").use{c->val names=mutableSetOf<String>();while(c.moveToNext())names.add(c.getString(1));assertTrue(names.containsAll(listOf("reorderPointQty","catalogRevision")))};d.query("SELECT schemaVersion FROM settings").use{assertTrue(it.moveToFirst());assertEquals(2,it.getInt(0))};d.query("PRAGMA foreign_key_check").use{assertFalse(it.moveToFirst())}}finally{helper.close()}
    }
    private suspend fun open():ConsignDatabase=withContext(Dispatchers.IO){
        Room.databaseBuilder(context,ConsignDatabase::class.java,name).addMigrations(CatalogMigration.V1_V2,FinanceMigration.V2_V3).build().also{room=it;it.openHelper.writableDatabase}
    }
    private suspend fun count(db:ConsignDatabase,table:String):Long=withContext(Dispatchers.IO){db.openHelper.readableDatabase.query("SELECT COUNT(*) FROM "+table).use{it.moveToFirst();it.getLong(0)}}
    @Test fun I19V1Fixture():Unit=runBlocking{
        createV1();context.openOrCreateDatabase(name,Context.MODE_PRIVATE,null).use{d->assertEquals(1,d.version);listOf("photos","products","merchants","stands","locations","stock_movements","stock_balances","visits","count_lines","settlements","sale_lines","payments","audit_events","settings").forEach{table->d.rawQuery("SELECT COUNT(*) FROM "+table,null).use{it.moveToFirst();assertEquals(if(table=="locations")2 else 1,it.getInt(0))}}}
    }
    @Test fun I20V2Schema():Unit=runBlocking{
        createV1();withContext(Dispatchers.IO){openV2Fixture()};val db=open();withContext(Dispatchers.IO){
            val sql=db.openHelper.readableDatabase;assertEquals(3,sql.version)
            val names=mutableSetOf<String>();sql.query("SELECT name FROM sqlite_master WHERE type='table'").use{while(it.moveToNext())names.add(it.getString(0))}
            assertEquals(14,names.count{!it.startsWith("sqlite_")&&it!="room_master_table"&&it!="android_metadata"})
            sql.query("PRAGMA foreign_key_check").use{assertFalse(it.moveToFirst())}
        }
    }
    @Test fun I21Defaults():Unit=runBlocking{
        createV1();val dao=open().coreDao();val p=dao.product("p")!!;assertNull(p.reorderPointQty);assertEquals(0L,p.catalogRevision);assertEquals(3,dao.settings()!!.schemaVersion);assertEquals("photo",p.photoId)
    }
    @Test fun I22Stock():Unit=runBlocking{
        createV1();val dao=open().coreDao();assertEquals(5L,dao.balance(CoreRepository.CENTRAL,"p")!!);assertEquals("move",dao.movements().single().id)
    }
    @Test fun I23History():Unit=runBlocking{
        createV1();val dao=open().coreDao();assertEquals("Old",dao.sales("set").single().nameSnapshot);assertEquals(500L,dao.settlement("set")!!.grossCents);assertEquals(100L,dao.payments("set").single().amountCents);assertEquals("p",dao.audit("op")!!.resultRef)
    }
    @Test fun I24FailureReopen():Unit=runBlocking{
        createV1();val bad=Room.databaseBuilder(context,ConsignDatabase::class.java,name).build()
        try{withContext(Dispatchers.IO){assertThrows(IllegalStateException::class.java){bad.openHelper.writableDatabase}}}finally{bad.close()}
        val db=open();assertEquals(1L,count(db,"products"));db.close();room=null;val again=open();CoreRepository(again).initialize();assertEquals(1L,count(again,"products"));assertEquals(1,again.coreDao().centralCount())
    }
}
