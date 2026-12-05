package com.printium.consign.data
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import android.content.Context
import com.printium.consign.domain.*
import kotlinx.coroutines.*
import org.junit.*
import org.junit.Assert.*
import java.time.*
class ReplenishmentRepositoryTest{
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

    @Test fun PC05I09Delivery(){runBlocking{val f=fixture(repo,dao,0);stock(f);val r=replenish(f,4);val ref=success(commit(r));assertEquals(4L,dao.balance(f.location,f.product));assertEquals(6L,dao.balance(central,f.product));assertEquals(10L,dao.allBalances().sumOf{it.qty});assertEquals("TRANSFER",reads.movements(ref).single().type)}}
    @Test fun PC05I10SharedCapacity(){runBlocking{val f=fixture(repo,dao,0,5);stock(f);val q=second();val s=reads.standSnapshot(f.stand,w);val rows=ReplenishmentRules.plan(s,7,20,mapOf(f.product to 4,q to 4));assertEquals(5L,rows.sumOf{it.proposed});assertEquals(3L,rows.sumOf{it.spaceShortage})}}
    @Test fun PC05I11Shortage(){runBlocking{val f=fixture(repo,dao,0);stock(f,2);val r=replenish(f,3);rejected(Failure.INSUFFICIENT_STOCK){reads.preview(r)};assertEquals(2L,dao.balance(central,f.product));assertNull(dao.audit("plan"))}}
    @Test fun PC05I12Stale(){runBlocking{val f=fixture(repo,dao,0);stock(f);val r=replenish(f,4);val p=reads.preview(r);success(repo.produce("new",f.product,1));assertEquals(OperationResult.Rejected(Failure.STALE_REVISION),repo.confirmReplenishment("plan",p.fingerprint,r));assertNull(dao.audit("plan"))}}
    @Test fun PC05I13Catalog(){runBlocking{val f=fixture(repo,dao,0);stock(f);val r=replenish(f,4);val p=reads.preview(r);success(repo.updateProduct("edit",f.product,"New",500,100,true));assertEquals(OperationResult.Rejected(Failure.STALE_REVISION),repo.confirmReplenishment("plan",p.fingerprint,r))}}
    @Test fun PC05I14Open(){runBlocking{val f=fixture(repo,dao,0);stock(f);val r=replenish(f,4);success(repo.openVisit("v",f.stand,"2026-11-01","2026-11-07"));rejected(Failure.OPEN_VISIT){reads.preview(r)};assertTrue(repo.transfer("legacy",f.product,central,f.location,1).accepted)}}
    @Test fun PC05I15Replay(){runBlocking{val f=fixture(repo,dao,0);stock(f);val r=replenish(f,4);val p=reads.preview(r);val first=success(repo.confirmReplenishment("same",p.fingerprint,r));assertTrue((repo.confirmReplenishment("same",p.fingerprint,r) as OperationResult.Success).replayed);assertEquals(OperationResult.Rejected(Failure.DUPLICATE_CONFLICT),repo.confirmReplenishment("same",p.fingerprint,r.copy(reason="changed")));assertEquals(1,reads.movements(first).size)}}
    @Test fun PC05I16Rollback(){runBlocking{val f=fixture(repo,dao,0,5);stock(f);val r=replenish(f,6);val n=dao.movements().size;rejected(Failure.CAPACITY){reads.preview(r)};assertEquals(n,dao.movements().size);assertNull(dao.audit("plan"));assertEquals(10L,dao.balance(central,f.product))}}
}
