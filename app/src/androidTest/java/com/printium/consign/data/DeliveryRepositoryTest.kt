package com.printium.consign.data
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.printium.consign.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.*
import org.junit.Assert.*
import java.time.*
class DeliveryRepositoryTest{
    private lateinit var db:ConsignDatabase
    private lateinit var repo:CoreRepository
    private lateinit var dao:CoreDao
    @Before fun setup(){db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(),ConsignDatabase::class.java).build();repo=CoreRepository(db);dao=db.coreDao()}
    @After fun cleanup(){db.close()}
    private fun rejected(f:Failure,r:OperationResult){assertEquals(OperationResult.Rejected(f),r)}
    private val central=CoreRepository.CENTRAL
    private suspend fun batch(op:String,from:String,to:String,lines:List<TransferLine>)=repo.transferBatch(op,from,to,dao.revision(from),dao.revision(to),lines,"fixture")
    @Test fun PC03I13Batch(){runBlocking{val f=fixture(repo,dao,0);val p=success(repo.createProduct("p2","P2","Second",200,null));success(repo.produce("prod1",f.product,10));success(repo.produce("prod2",p,10));success(batch("batch",central,f.location,listOf(TransferLine(f.product,4),TransferLine(p,3))));assertEquals(4L,dao.balance(f.location,f.product));assertEquals(3L,dao.balance(f.location,p))}}
    @Test fun PC03I14Rollback(){runBlocking{val f=fixture(repo,dao,0,5);success(repo.produce("prod",f.product,10));val n=dao.movements().size;rejected(Failure.CAPACITY,batch("over",central,f.location,listOf(TransferLine(f.product,6))));assertEquals(10L,dao.balance(central,f.product));assertEquals(n,dao.movements().size);assertNull(dao.audit("over"))}}
    @Test fun PC03I15ReturnInactive(){runBlocking{val f=fixture(repo,dao);success(repo.updateProduct("inactive",f.product,"Modelo fictício",500,100,false));val r=success(batch("return",f.location,central,listOf(TransferLine(f.product,2))));assertEquals("RETURN",dao.deliveryMovements(r,0).single().type);assertEquals(2L,dao.balance(central,f.product))}}
    @Test fun PC03I16BetweenStands(){runBlocking{val f=fixture(repo,dao);val s=success(repo.createStand("s2",f.merchant,"S2",50,"2026-12-05"));val to=dao.standLocation(s)!!.id;success(batch("move",f.location,to,listOf(TransferLine(f.product,10))));assertEquals(40L,dao.balance(f.location,f.product));assertEquals(10L,dao.balance(to,f.product));success(repo.openVisit("v",s,"2026-12-01","2026-12-07"));rejected(Failure.OPEN_VISIT,batch("blocked",to,central,listOf(TransferLine(f.product,1))))}}
    @Test fun PC03I17StaleReplay(){runBlocking{val f=fixture(repo,dao);val a=dao.revision(f.location);val b=dao.revision(central);val lines=listOf(TransferLine(f.product,1));val r=repo.transferBatch("same",f.location,central,a,b,lines,"fixture");assertTrue(r.accepted);assertTrue((repo.transferBatch("same",f.location,central,a,b,lines,"fixture") as OperationResult.Success).replayed);rejected(Failure.STALE_REVISION,repo.transferBatch("new",f.location,central,a,b,lines,"fixture"))}}
    @Test fun PC03I18Ledger(){runBlocking{val f=fixture(repo,dao);val ref=success(batch("batch",f.location,central,listOf(TransferLine(f.product,3))));val m=dao.deliveryMovements(ref,0).single();assertEquals(ref,m.referenceId);assertEquals(3L,m.qty);assertEquals("fixture",m.reason);assertEquals(50L,dao.allBalances().sumOf{it.qty});assertNotNull(dao.audit("batch"))}}
}
