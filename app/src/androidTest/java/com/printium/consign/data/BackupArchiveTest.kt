package com.printium.consign.data
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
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
internal class Pc06Harness{
    private val app:Context=ApplicationProvider.getApplicationContext()
    val root=File(app.cacheDir,"pc06-test-"+UUID.randomUUID()).apply{check(mkdir())}
    val context:Context=object:ContextWrapper(app){
        override fun getApplicationContext():Context=this
        override fun getFilesDir()=File(root,"files").apply{mkdirs()}
        override fun getNoBackupFilesDir()=File(root,"no-backup").apply{mkdirs()}
    }
    private val name="pc06-fixture-"+UUID.randomUUID()+".db"
    var db=Room.databaseBuilder(context,ConsignDatabase::class.java,name).build()
        private set
    val fixed=Clock.fixed(Instant.parse("2026-12-09T16:00:00Z"),ZoneOffset.UTC)
    var core=CoreRepository(db){fixed.millis()}
        private set
    val dao get()=db.coreDao()
    val gate get()=MaintenanceCoordinator.forDatabase(db)
    val photos=PhotoStore(context,db)
    val finance=FinanceOperationJournal(context,gate)
    val planning=PlanningOperationJournal(context,gate)
    val transport=object:BackupTransport{
        override fun input(uri:Uri)=file(uri).inputStream()
        override fun output(uri:Uri)=file(uri).outputStream()
    }
    fun file(uri:Uri)=File(root,requireNotNull(uri.lastPathSegment).also{require(it.matches(Regex("[A-Za-z0-9_.-]+")))})
    fun uri(name:String)=Uri.parse("content://pc06-fixture/"+name)
    val backup=BackupRepository(context,db,photos,finance,planning,gate,transport)
    val storage=BackupStorage(context,transport)
    val snapshots=BackupSnapshotRepository(db,photos,storage)
    val report=ReportReadRepository(db,Clock.fixed(Instant.parse("2027-01-01T12:00:00Z"),ZoneOffset.UTC))
    val filter=ReportFilter(PlanningWindow("2026-12-01","2026-12-31"))
    fun pass()="fixture-password-2026".toCharArray()
    suspend fun init(){core.initialize()}
    suspend fun photo(color:Int):Photo{
        val bitmap=Bitmap.createBitmap(16,16,Bitmap.Config.ARGB_8888);bitmap.eraseColor(color)
        val b=ByteArrayOutputStream();check(bitmap.compress(Bitmap.CompressFormat.JPEG,90,b));bitmap.recycle()
        return photos.withSynthetic(b.toByteArray(),"image/jpeg"){it}
    }
    suspend fun populate():Fixture{
        val f=fixture(core,dao)
        val p=photo(Color.RED);val q=photo(Color.BLUE)
        db.withTransaction{dao.insertPhoto(p);dao.insertPhoto(q);dao.updateProduct(dao.product(f.product)!!.copy(photoId=p.id))}
        val extra=success(core.createProduct("extra-product","SECOND","Second",200,null))
        db.withTransaction{dao.updateProduct(dao.product(extra)!!.copy(photoId=p.id))}
        val third=success(core.createProduct("third-product","THIRD","Third",100,20))
        db.withTransaction{dao.updateProduct(dao.product(third)!!.copy(photoId=q.id))}
        val s=closeTwenty(core,f);val pay=success(core.recordPayment("fixture-pay",s,100,"CASH"));success(core.reversePayment("fixture-reverse",pay,"fixture"))
        val other=success(core.createMerchant("second-merchant","Second Store"));val sid=success(core.createStand("second-stand",other,"SECOND-STAND",50,"2026-12-01"))
        val loc=requireNotNull(dao.standLocation(sid)).id
        success(core.produce("extra-production",extra,3));success(core.transfer("extra-delivery",extra,CoreRepository.CENTRAL,loc,3))
        val v=success(core.openVisit("draft",f.stand,"2026-12-08","2026-12-14"))
        val d=FinanceReadRepository(db).draft(v);success(core.saveCountDraft("draft-edit",v,d.visit.draftRevision,d.visit.stockRevision,listOf(CountEdit(f.product,20,0,0,0,0)),0))
        return f
    }
    suspend fun fingerprint()=withContext(Dispatchers.IO){photos.exclusive{gate.exclusive(true){snapshots.fingerprint()}}}
    suspend fun export(name:String="original.pcbackup"):Pair<Uri,BackupReceipt>{val uri=uri(name);val r=backup.export(uri,pass());assertTrue(r.verified);return uri to r}
    suspend fun inspect(uri:Uri)=backup.inspect(uri,pass())
    suspend fun prepare():Triple<StagedRestore,SafetyBackup,String>{
        populate()
        val (uri,original)=export()
        success(core.createProduct("after-backup","AFTER","After",500,100))
        val s=inspect(uri);val safety=backup.safety(s,uri("safety.pcbackup"),pass())
        return Triple(s,safety,original.digest)
    }
    fun cleanup(){db.close();context.deleteDatabase(name);root.deleteRecursively()}
}
internal suspend fun expectFailure(block:suspend()->Unit){
    var failed=false
    try{block()}catch(_:Exception){failed=true}
    assertTrue("Expected operation to fail safely",failed)
}
class BackupArchiveTest{
    private lateinit var h:Pc06Harness
    @Before fun setup(){h=Pc06Harness()}
    @After fun cleanup(){h.cleanup()}

    @Test fun PC06I21AllTables(){runBlocking{h.populate();val (u,r)=h.export();val s=h.inspect(u);try{assertEquals(14,s.manifest.tables.size);assertTrue(s.manifest.tables.all{it.count>0});assertEquals(r.digest,s.manifest.digest)}finally{h.backup.discard(s)}}}
    @Test fun PC06I22PhotoBytes(){runBlocking{h.populate();val (u,_)=h.export();val s=h.inspect(u);try{val ps=s.manifest.photos;assertEquals(2,ps.size);ps.forEach{e->val file=File(s.dir,e.name);assertEquals(e.hash,BackupRules.digestFile(file));assertArrayEquals(h.photos.exclusive{h.photos.original(Photo("x",e.name,"image/jpeg",e.hash))},file.readBytes())}}finally{h.backup.discard(s)}}}
    @Test fun PC06I23Shared(){runBlocking{val f=h.populate();val p=h.dao.product(f.product)!!.photoId;assertEquals(p,h.dao.productBySku("SECOND")!!.photoId);val (u,_)=h.export();val s=h.inspect(u);try{assertEquals(2,s.manifest.photos.size)}finally{h.backup.discard(s)}}}
    @Test fun PC06I24Orphan(){runBlocking{h.populate();val orphan=h.photo(Color.GREEN);val (u,_)=h.export();val s=h.inspect(u);try{assertFalse(s.manifest.photos.any{it.name==orphan.relativePath})}finally{h.backup.discard(s)}}}
    @Test fun PC06I25Wrong(){runBlocking{h.populate();val (u,r)=h.export();expectFailure{h.backup.inspect(u,"incorrect-password".toCharArray())};assertEquals(r.digest,h.fingerprint().digest)}}
    @Test fun PC06I26Tamper(){runBlocking{h.populate();val (u,r)=h.export();val f=h.file(u);val bytes=f.readBytes();bytes[55]=(bytes[55].toInt() xor 1).toByte();f.writeBytes(bytes);expectFailure{h.inspect(u)};assertEquals(r.digest,h.fingerprint().digest)}}
    @Test fun PC06I27Truncated(){runBlocking{h.populate();val (u,_)=h.export();val f=h.file(u);val b=f.readBytes();f.writeBytes(b.copyOf(b.size-1));expectFailure{h.inspect(u)}}}
    @Test fun PC06I28Manifest(){runBlocking{h.populate();val (u,_)=h.export();val s=h.inspect(u);try{val m=s.manifest;assertThrows(IllegalArgumentException::class.java){BackupRules.manifest(m.copy(tables=m.tables+m.tables.first()),BackupTableCodec.tables.map{it.name})};assertThrows(IllegalArgumentException::class.java){BackupRules.photo("../bad",m.photos.first().hash,"image/jpeg",1)}}finally{h.backup.discard(s)}}}
    @Test fun PC06I29Bounded(){runBlocking{h.init();val b=ByteArrayOutputStream();assertThrows(IllegalArgumentException::class.java){h.storage.copy(ByteArrayInputStream(ByteArray(11)),b,10)};assertThrows(IllegalArgumentException::class.java){h.storage.space(Long.MAX_VALUE-1)}}}
    @Test fun PC06I30VerifyCopy(){runBlocking{h.populate();val (u,r)=h.export();assertEquals(r.digest,h.backup.verify(u,h.pass()).digest);assertEquals("a4fd6a192e9f8d646db55ab1753a7e68ec61cb12b5655bfe079b48d87fd8c9e5",BackupRules.hex(BackupCrypto.derive("Senha longa ç 123".toCharArray(),ByteArray(16),1)));assertTrue(h.file(u).readBytes().copyOfRange(0,8).contentEquals("PCBACK01".toByteArray()))}}
}
