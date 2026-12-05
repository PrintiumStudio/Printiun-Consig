package com.printium.consign.data
import android.content.Context
import android.net.Uri
import android.graphics.Color
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import com.printium.consign.domain.*
import kotlinx.coroutines.*
import org.junit.*
import org.junit.Assert.*
import java.io.*
import java.time.*
import java.util.UUID
class FinalUpgradeTest{
    private lateinit var context:Context
    private lateinit var name:String
    private var db:ConsignDatabase?=null
    private val ddl1=listOf(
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
    private val ddl2=listOf(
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
    private val rows1=listOf(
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
    private val rows2=listOf(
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
    @Before fun setup(){context=ApplicationProvider.getApplicationContext();name="pc07-upgrade-"+UUID.randomUUID()+".db"}
    @After fun cleanup(){db?.close();context.deleteDatabase(name)}
    private suspend fun legacy(version:Int):ConsignDatabase=withContext(Dispatchers.IO){
        context.openOrCreateDatabase(name,Context.MODE_PRIVATE,null).use{d->d.setForeignKeyConstraintsEnabled(true);d.beginTransaction();try{(if(version==1)ddl1 else ddl2).forEach(d::execSQL);(if(version==1)rows1 else rows2).forEach(d::execSQL);d.version=version;d.setTransactionSuccessful()}finally{d.endTransaction()}}
        open()
    }
    private suspend fun open():ConsignDatabase=withContext(Dispatchers.IO){Room.databaseBuilder(context,ConsignDatabase::class.java,name).addMigrations(CatalogMigration.V1_V2,FinanceMigration.V2_V3).build().also{db=it;assertEquals(3,it.openHelper.writableDatabase.version)}}
    @Test fun PC07I33V1(){runBlocking{val d=legacy(1).coreDao();assertEquals("LEGACY",d.product("p")!!.skuNormalized);assertEquals(3,d.settings()!!.schemaVersion);assertEquals(5L,d.balance(CoreRepository.CENTRAL,"p"))}}
    @Test fun PC07I34V2(){runBlocking{val d=legacy(2).coreDao();assertEquals(0L,d.visit("v")!!.draftRevision);assertEquals(0L,d.counts("v").single().draftDiscountCents);assertNull(d.settlement("set")!!.merchantNameSnapshot)}}
    @Test fun PC07I35Reopen(){runBlocking{val d=legacy(2);val expected=BackupTableCodec.tables.associate{it.name to BackupTableCodec.count(d.openHelper.writableDatabase,it)};d.close();db=null;val next=open();assertEquals(expected,BackupTableCodec.tables.associate{it.name to BackupTableCodec.count(next.openHelper.writableDatabase,it)});assertEquals(14,expected.size)}}
    @Test fun PC07I36History(){runBlocking{val d=legacy(1).coreDao();assertEquals("Old",d.sales("set").single().nameSnapshot);assertEquals(500L,d.settlement("set")!!.grossCents);assertEquals(100L,d.payments("set").single().amountCents);assertEquals("p",d.audit("op")!!.resultRef)}}
    @Test fun PC07I37Dedup(){runBlocking{val h=Pc06Harness();try{val f=h.populate();val before=h.fingerprint();assertEquals(h.dao.product(f.product)!!.photoId,h.dao.productBySku("SECOND")!!.photoId);assertEquals(2,before.photos.size)}finally{h.cleanup()}}}
    private suspend fun upgradeEvidence(mode:String){
        val context:Context=ApplicationProvider.getApplicationContext()
        val db=DatabaseProvider.get(context);val core=CoreRepository(db);val dao=db.coreDao();val photos=PhotoStore(context,db)
        if(mode=="seed"){
            val f=fixture(core,dao);val set=closeTwenty(core,f);success(core.recordPayment("upgrade-pay",set,100,"CASH"))
            val bmp=android.graphics.Bitmap.createBitmap(32,32,android.graphics.Bitmap.Config.ARGB_8888);bmp.eraseColor(Color.BLUE)
            val raw=ByteArrayOutputStream();check(bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG,85,raw));bmp.recycle()
            photos.withSynthetic(raw.toByteArray(),"image/jpeg"){p->db.withTransaction{dao.insertPhoto(p);dao.updateProduct(dao.product(f.product)!!.copy(photoId=p.id))}}
        }else require(mode=="verify")
        val product=dao.productBySku("TEST-SKU")!!;assertNotNull(product.photoId)
        val set=dao.audit("close")!!.resultRef;assertEquals(100L,dao.payments(set).single().amountCents)
        val storage=BackupStorage(context);val snapshot=withContext(Dispatchers.IO){photos.exclusive{MaintenanceCoordinator.forDatabase(db).exclusive{BackupSnapshotRepository(db,photos,storage).fingerprint()}}}
        assertTrue(snapshot.tables.all{it.count>0});assertEquals(1,snapshot.photos.size)
        android.util.Log.i("PC07_UPGRADE","mode=$mode digest="+snapshot.digest)
    }
    @Test fun PC07I38Replay(){runBlocking{
        val mode=androidx.test.platform.app.InstrumentationRegistry.getArguments().getString("pc07Upgrade")
        if(mode!=null){upgradeEvidence(mode);return@runBlocking}
        val first=open();val core=CoreRepository(first);core.initialize();val p=success(core.createProduct("same","REPLAY","Fixture",500,100));first.close();db=null;val next=open();assertEquals(OperationResult.Success(p,true),CoreRepository(next).createProduct("same","REPLAY","Fixture",500,100))}}
    @Test fun PC07I39Draft(){runBlocking{val h=Pc06Harness();try{h.populate();val before=h.fingerprint().digest;val(u,r)=h.export();assertEquals(before,r.digest);val s=h.inspect(u);try{assertEquals(2L,s.review.incomingCounts.getValue("visits"));assertEquals(2L,s.review.incomingCounts.getValue("payments"));assertEquals(before,s.review.incomingDigest)}finally{h.backup.discard(s)}}finally{h.cleanup()}}}
    @Test fun PC07I40Contract(){runBlocking{val d=legacy(1);d.openHelper.writableDatabase.query("PRAGMA foreign_key_check").use{assertFalse(it.moveToFirst())};assertEquals("com.printium.consign",context.packageName);assertEquals(14,BackupTableCodec.tables.size);assertEquals(3,d.coreDao().settings()!!.schemaVersion)}}
}
