package com.printium.consign.data
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import android.content.Context
import com.printium.consign.domain.*
import kotlinx.coroutines.*
import org.junit.*
import org.junit.Assert.*
import java.time.*
class RotationRepositoryTest{
    private lateinit var db:ConsignDatabase
    private lateinit var repo:CoreRepository
    private lateinit var dao:CoreDao
    private lateinit var reads:PlanningReadRepository
    private val central=CoreRepository.CENTRAL
    private val w=PlanningWindow("2026-11-01","2026-11-30")
    @Before fun setup(){db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(),ConsignDatabase::class.java).build();repo=CoreRepository(db);dao=db.coreDao();reads=PlanningReadRepository(db,Clock.fixed(Instant.parse("2027-01-01T12:00:00Z"),ZoneOffset.UTC))}
    @After fun cleanup(){db.close()}
    private suspend fun stock(f:Fixture,n:Long=10){success(repo.produce("stock-"+f.product,f.product,n))}
    private suspend fun second(n:Long=10):String{val p=success(repo.createProduct("p2","SKU2","Second",500,100));success(repo.produce("prod2",p,n));return p}
    private suspend fun closed(f:Fixture,op:String,start:String,end:String,sold:Long):String{val v=success(repo.openVisit("visit-"+op,f.stand,start,end));val expected=dao.balance(f.location,f.product)?:0;return success(repo.closeVisit("close-"+op,v,listOf(CoreRepository.CountInput(f.product,expected-sold,sold,0,0,0,0))))}
    private suspend fun rotation(f:Fixture,returns:List<TransferLine>,deliveries:List<TransferLine>)=PlanRequest("ROTATION",f.stand,w,returns=returns,deliveries=deliveries,reason="fixture")
    private suspend fun replenish(f:Fixture,n:Long)=PlanRequest("REPLENISH",f.stand,w,targets=mapOf(f.product to ((dao.balance(f.location,f.product)?:0)+n)),deliveries=listOf(TransferLine(f.product,n)),reason="fixture")
    private suspend fun commit(r:PlanRequest,op:String="plan"):OperationResult{val fp=reads.preview(r).fingerprint;return when(r.kind){"REPLENISH"->repo.confirmReplenishment(op,fp,r);"ROTATION"->repo.confirmRotation(op,fp,r);else->repo.confirmProduction(op,fp,r)}}
    private suspend fun rejected(f:Failure,block:suspend()->Unit){try{block();fail("Expected "+f)}catch(e:RuleViolation){assertEquals(f,e.failure)}}

    @Test fun PC05I17Swap(){runBlocking{val f=fixture(repo,dao,50,50);val q=second();val r=rotation(f,listOf(TransferLine(f.product,5)),listOf(TransferLine(q,5)));val p=reads.preview(r);assertEquals(50L,p.after);val ref=success(commit(r));assertEquals(setOf("RETURN","TRANSFER"),reads.movements(ref).map{it.type}.toSet());assertEquals(45L,dao.balance(f.location,f.product));assertEquals(5L,dao.balance(f.location,q))}}
    @Test fun PC05I18Inactive(){runBlocking{val f=fixture(repo,dao);success(repo.updateProduct("inactive",f.product,"Inactive",500,100,false));val r=rotation(f,listOf(TransferLine(f.product,2)),emptyList());success(commit(r));assertEquals(2L,dao.balance(central,f.product));val bad=rotation(f,emptyList(),listOf(TransferLine(f.product,1)));assertThrows(IllegalArgumentException::class.java){runBlocking{reads.preview(bad)}}}}
    @Test fun PC05I19Insufficient(){runBlocking{val f=fixture(repo,dao);val q=second(1);val r=rotation(f,listOf(TransferLine(f.product,2)),listOf(TransferLine(q,2)));rejected(Failure.INSUFFICIENT_STOCK){reads.preview(r)};assertEquals(50L,dao.balance(f.location,f.product));assertNull(dao.audit("plan"))}}
    @Test fun PC05I20Capacity(){runBlocking{val f=fixture(repo,dao,50,50);val q=second();val r=rotation(f,listOf(TransferLine(f.product,1)),listOf(TransferLine(q,2)));rejected(Failure.CAPACITY){reads.preview(r)};assertEquals(50L,dao.balance(f.location,f.product));assertEquals(10L,dao.balance(central,q))}}
    @Test fun PC05I21Open(){runBlocking{val f=fixture(repo,dao);val r=rotation(f,listOf(TransferLine(f.product,2)),emptyList());val p=reads.preview(r);success(repo.openVisit("v",f.stand,"2026-11-01","2026-11-07"));assertEquals(OperationResult.Rejected(Failure.OPEN_VISIT),repo.confirmRotation("plan",p.fingerprint,r));assertNull(dao.audit("plan"))}}
    @Test fun PC05I22PreviewOnly(){runBlocking{val f=fixture(repo,dao);val n=dao.movements().size;val r=rotation(f,listOf(TransferLine(f.product,2)),emptyList());reads.preview(r);assertEquals(n,dao.movements().size);assertThrows(IllegalArgumentException::class.java){runBlocking{reads.preview(r.copy(deliveries=listOf(TransferLine(f.product,1))))}}}}
    @Test fun PC05I23Replay(){runBlocking{val f=fixture(repo,dao);val r=rotation(f,listOf(TransferLine(f.product,2)),emptyList());val p=reads.preview(r);val results=coroutineScope{listOf(async{repo.confirmRotation("same",p.fingerprint,r)},async{repo.confirmRotation("same",p.fingerprint,r)}).awaitAll()};assertTrue(results.all{it.accepted});assertEquals(2L,dao.balance(central,f.product));assertEquals(1,reads.history().size)}}
    @Test fun PC05I24AtomicFailure(){runBlocking{val f=fixture(repo,dao);val q=second();val r=rotation(f,listOf(TransferLine(f.product,2)),listOf(TransferLine(q,2)));val p=reads.preview(r);val n=dao.movements().size;db.withTransaction{db.openHelper.writableDatabase.execSQL("CREATE TRIGGER pc05_fail BEFORE INSERT ON stock_movements WHEN NEW.type='TRANSFER' BEGIN SELECT RAISE(ABORT,'fixture'); END")};assertEquals(OperationResult.Rejected(Failure.STORAGE_FAILURE),repo.confirmRotation("plan",p.fingerprint,r));assertEquals(n,dao.movements().size);assertEquals(50L,dao.balance(f.location,f.product));assertEquals(10L,dao.balance(central,q));assertNull(dao.audit("plan"))}}
}
