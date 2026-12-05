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
class ProductionPlanningRepositoryTest{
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

    @Test fun PC05I25Consolidate(){runBlocking{val f=fixture(repo,dao,0);stock(f);val s=success(repo.createStand("s2",f.merchant,"S2",50,"2026-11-01"));val p=reads.productionNeed(listOf(f.stand,s),w,7,20,mapOf(f.stand to mapOf(f.product to 8),s to mapOf(f.product to 7)),mapOf(f.product to 2)).lines.single();assertEquals(15L,p.need);assertEquals(7L,p.produce)}}
    @Test fun PC05I26UniqueCapacity(){runBlocking{val f=fixture(repo,dao,0,5);assertThrows(IllegalArgumentException::class.java){runBlocking{reads.productionNeed(listOf(f.stand,f.stand),w,7,20,emptyMap(),emptyMap())}};val p=reads.productionNeed(listOf(f.stand),w,7,20,mapOf(f.stand to mapOf(f.product to 10)),emptyMap());assertEquals(5L,p.spaceShortage);assertEquals(5L,p.lines.single().produce)}}
    @Test fun PC05I27Actual(){runBlocking{val f=fixture(repo,dao,0);val r=PlanRequest("PRODUCTION",deliveries=listOf(TransferLine(f.product,7)),reason="finished");val ref=success(commit(r));assertEquals(7L,dao.balance(central,f.product));assertEquals("PRODUCTION",reads.movements(ref).single().type);assertTrue(dao.balances(f.location).isEmpty())}}
    @Test fun PC05I28Inactive(){runBlocking{val f=fixture(repo,dao,0);success(repo.updateProduct("inactive",f.product,"Inactive",500,100,false));val r=PlanRequest("PRODUCTION",deliveries=listOf(TransferLine(f.product,1)),reason="finished");assertThrows(IllegalArgumentException::class.java){runBlocking{reads.preview(r)}};assertThrows(IllegalArgumentException::class.java){runBlocking{reads.preview(r.copy(deliveries=listOf(TransferLine(f.product,0))))}}}}
    @Test fun PC05I29Stale(){runBlocking{val f=fixture(repo,dao,0);val r=PlanRequest("PRODUCTION",deliveries=listOf(TransferLine(f.product,1)),reason="finished");val p=reads.preview(r);stock(f);assertEquals(OperationResult.Rejected(Failure.STALE_REVISION),repo.confirmProduction("plan",p.fingerprint,r))}}
    @Test fun PC05I30Rollback(){runBlocking{val f=fixture(repo,dao,0);val q=second();val r=PlanRequest("PRODUCTION",deliveries=listOf(TransferLine(f.product,1),TransferLine(q,1)),reason="finished");val p=reads.preview(r);val n=dao.movements().size;db.withTransaction{db.openHelper.writableDatabase.execSQL("CREATE TRIGGER pc05_fail BEFORE INSERT ON stock_movements WHEN NEW.type='PRODUCTION' AND NEW.productId='"+listOf(f.product,q).maxOrNull()+"' BEGIN SELECT RAISE(ABORT,'fixture'); END")};assertEquals(OperationResult.Rejected(Failure.STORAGE_FAILURE),repo.confirmProduction("plan",p.fingerprint,r));assertEquals(n,dao.movements().size);assertNull(dao.audit("plan"))}}
    @Test fun PC05I31JournalBefore(){runBlocking{val c:Context=ApplicationProvider.getApplicationContext();val j=PlanningOperationJournal(c);j.read()?.let{j.clear(it.op)};val digest=FinanceRules.fingerprint(listOf("fixture"));val intent=j.begin("PRODUCTION",central,digest);try{val next=PlanningOperationJournal(c);assertEquals(intent,next.read());assertEquals(intent,next.begin("PRODUCTION",central,digest));assertNull(dao.audit(intent.op))}finally{j.clear(intent.op)}}}
    @Test fun PC05I32JournalAfter(){runBlocking{val f=fixture(repo,dao,0);val c:Context=ApplicationProvider.getApplicationContext();val j=PlanningOperationJournal(c);j.read()?.let{j.clear(it.op)};val r=PlanRequest("PRODUCTION",deliveries=listOf(TransferLine(f.product,2)),reason="finished");val p=reads.preview(r);val intent=j.begin("PRODUCTION",central,PlanningFingerprint.digest(r,listOf(p.fingerprint)));try{val ref=success(repo.confirmProduction(intent.op,p.fingerprint,r));val next=PlanningOperationJournal(c);assertEquals(intent,next.read());assertEquals(ref,reads.audit(intent.op)!!.resultRef);assertTrue((repo.confirmProduction(intent.op,p.fingerprint,r) as OperationResult.Success).replayed);assertEquals(2L,dao.balance(central,f.product));next.clear(intent.op);assertNull(j.read())}finally{j.clear(intent.op)}}}

}
