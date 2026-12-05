package com.printium.consign.data
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.printium.consign.domain.*
import kotlinx.coroutines.*
import org.junit.*
import org.junit.Assert.*

class FinanceMigrationTest{
    private lateinit var context:Context
    private val name="pc04-migration.db"
    private var room:ConsignDatabase?=null
    private val ddl=listOf(
        """CREATE TABLE IF NOT EXISTS `photos` (`id` TEXT NOT NULL, `relativePath` TEXT NOT NULL, `mime` TEXT NOT NULL, `sha256` TEXT NOT NULL, PRIMARY KEY(`id`))""",
        """CREATE UNIQUE INDEX IF NOT EXISTS `index_photos_relativePath` ON `photos` (`relativePath`)""",
        """CREATE TABLE IF NOT EXISTS `products` (`id` TEXT NOT NULL, `skuNormalized` TEXT NOT NULL, `name` TEXT NOT NULL, `category` TEXT NOT NULL, `variant` TEXT NOT NULL, `photoId` TEXT, `priceCents` INTEGER NOT NULL, `costCents` INTEGER, `active` INTEGER NOT NULL, `reorderPointQty` INTEGER, `catalogRevision` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`id`), FOREIGN KEY(`photoId`) REFERENCES `photos`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )""",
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
        """INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '1fc97be3b97b79800432211280953d35')"""
    )
    private val rows=listOf(
        """INSERT INTO photos VALUES('photo','legacy.jpg','image/jpeg','legacyhash')""",
        """INSERT INTO products (id,skuNormalized,name,category,variant,photoId,priceCents,costCents,active,reorderPointQty,catalogRevision) VALUES('p','LEGACY','Old','Cat','Blue','photo',500,100,1,NULL,0)""",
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
        """INSERT INTO settings VALUES(1,2,'pt-BR','America/New_York',3000,'USD',0)"""
    )

    @Before fun setup(){context=ApplicationProvider.getApplicationContext();context.deleteDatabase(name)}
    @After fun cleanup(){room?.close();context.deleteDatabase(name)}
    private fun createV2(){context.openOrCreateDatabase(name,Context.MODE_PRIVATE,null).use{d->d.setForeignKeyConstraintsEnabled(true);d.beginTransaction();try{ddl.forEach(d::execSQL);rows.forEach(d::execSQL);d.version=2;d.setTransactionSuccessful()}finally{d.endTransaction()}}}
    private suspend fun open():ConsignDatabase=withContext(Dispatchers.IO){Room.databaseBuilder(context,ConsignDatabase::class.java,name).addMigrations(CatalogMigration.V1_V2,FinanceMigration.V2_V3).build().also{room=it;it.openHelper.writableDatabase}}
    @Test fun PC04I22V2Fixture(){runBlocking{createV2();context.openOrCreateDatabase(name,Context.MODE_PRIVATE,null).use{d->assertEquals(2,d.version);for(table in listOf("products","photos","merchants","stands","locations","stock_movements","stock_balances","visits","count_lines","settlements","sale_lines","payments","audit_events","settings")){d.rawQuery("SELECT COUNT(*) FROM "+table,null).use{c->assertTrue(c.moveToFirst());assertEquals(if(table=="locations")2 else 1,c.getInt(0))}}}}}
    @Test fun PC04I23Defaults(){runBlocking{createV2();val d=open().coreDao();assertEquals(3,d.settings()!!.schemaVersion);assertEquals(0L,d.visit("v")!!.draftRevision);assertEquals(0L,d.visit("v")!!.draftTaxCents);assertEquals(0L,d.counts("v").single().draftDiscountCents);assertNull(d.settlement("set")!!.merchantNameSnapshot);assertNull(d.settlement("set")!!.standCodeSnapshot)}}
    @Test fun PC04I24Chain(){runBlocking{createV2();val db=open();withContext(Dispatchers.IO){val sql=db.openHelper.readableDatabase;assertEquals(3,sql.version);sql.query("PRAGMA foreign_key_check").use{assertFalse(it.moveToFirst())};sql.query("SELECT COUNT(*) FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' AND name NOT IN ('android_metadata','room_master_table')").use{assertTrue(it.moveToFirst());assertEquals(14,it.getInt(0))}};val d=db.coreDao();assertEquals(0L,d.product("p")!!.catalogRevision);assertNull(d.product("p")!!.reorderPointQty)}}
    @Test fun PC04I25History(){runBlocking{createV2();val d=open().coreDao();assertEquals(5L,d.balance(CoreRepository.CENTRAL,"p"));assertEquals("move",d.movements().single().id);assertEquals(500L,d.settlement("set")!!.grossCents);assertEquals("Old",d.sales("set").single().nameSnapshot);assertEquals(100L,d.payments("set").single().amountCents);assertEquals("p",d.audit("op")!!.resultRef)}}
    @Test fun PC04I26Failure(){runBlocking{createV2();val bad=Room.databaseBuilder(context,ConsignDatabase::class.java,name).build();try{withContext(Dispatchers.IO){assertThrows(IllegalStateException::class.java){bad.openHelper.writableDatabase}}}finally{bad.close()};assertEquals("Old",open().coreDao().sales("set").single().nameSnapshot)}}
    @Test fun PC04I27JournalBefore(){runBlocking{val j=FinanceOperationJournal(context);val existing=j.read();if(existing!=null)j.clear(existing.op);val fp=FinanceRules.fingerprint(listOf("fixture"));val intent=j.begin("PAYMENT","set",fp);try{val restarted=FinanceOperationJournal(context);assertEquals(intent,restarted.read());assertEquals(intent,restarted.begin("PAYMENT","set",fp));assertThrows(IllegalArgumentException::class.java){runBlocking{restarted.begin("PAYMENT","set",FinanceRules.fingerprint(listOf("other")))}}}finally{j.clear(intent.op)}}}
    @Test fun PC04I28JournalAfter(){runBlocking{createV2();val db=open();val r=CoreRepository(db);val j=FinanceOperationJournal(context);val old=j.read();if(old!=null)j.clear(old.op);val fp=FinanceReadRepository(db).detail("set").fingerprint;val intent=j.begin("PAYMENT","set",fp);try{val first=success(r.confirmPayment(intent.op,"set",fp,100,"CASH","",false));val restarted=FinanceOperationJournal(context);assertEquals(intent,restarted.read());assertEquals(first,db.coreDao().audit(intent.op)!!.resultRef);assertTrue((r.confirmPayment(intent.op,"set",fp,100,"CASH","",false) as OperationResult.Success).replayed);assertEquals(2,db.coreDao().payments("set").size);restarted.clear(intent.op);assertNull(j.read())}finally{j.clear(intent.op)}}}
}
