package com.printium.consign.data
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import android.content.Context
import com.printium.consign.domain.*
import kotlinx.coroutines.*
import org.junit.*
import org.junit.Assert.*

class SettlementFinanceTest{
    private lateinit var db:ConsignDatabase
    private lateinit var repo:CoreRepository
    private lateinit var dao:CoreDao
    private lateinit var reads:FinanceReadRepository
    @Before fun setup(){db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(),ConsignDatabase::class.java).build();repo=CoreRepository(db);dao=db.coreDao();reads=FinanceReadRepository(db)}
    @After fun cleanup(){db.close()}
    private suspend fun visit(f:Fixture)=success(repo.openVisit("visit",f.stand,"2026-12-01","2026-12-07"))
    private suspend fun save(v:String,edits:List<CountEdit>,tax:Long=0):OperationResult{val d=reads.draft(v);return repo.saveCountDraft(java.util.UUID.randomUUID().toString(),v,d.visit.draftRevision,d.visit.stockRevision,edits,tax)}
    private suspend fun ready(f:Fixture):SettlementPreview{val v=visit(f);success(save(v,listOf(CountEdit(f.product,28,20,0,2,0)),500));return reads.review(v)}
    @Test fun PC04I08MultiSku(){runBlocking{val f=fixture(repo,dao,20,50);val p=success(repo.createProduct("p2","SKU2","Second",500,100));success(repo.produce("prod2",p,10));success(repo.transfer("move2",p,CoreRepository.CENTRAL,f.location,10));val v=visit(f);success(save(v,listOf(CountEdit(f.product,10,10,0,0,0),CountEdit(p,0,10,0,0,0))));val preview=reads.review(v);val id=success(repo.confirmSettlement("close",v,preview.fingerprint));assertEquals(7000L,reads.detail(id).balance);assertEquals(2,dao.sales(id).size)}}
    @Test fun PC04I09Classified(){runBlocking{val f=fixture(repo,dao);val v=visit(f);success(save(v,listOf(CountEdit(f.product,40,4,2,1,3))));val id=success(repo.confirmSettlement("close",v,reads.review(v).fingerprint));assertEquals(4L,dao.sales(id).single().qty);assertEquals(setOf("SALE","LOSS","DAMAGE","RETURN"),dao.movements().filter{it.referenceId==id}.map{it.type}.toSet())}}
    @Test fun PC04I10ZeroSale(){runBlocking{val f=fixture(repo,dao);val v=visit(f);success(save(v,listOf(CountEdit(f.product,50,0,0,0,0))));val id=success(repo.confirmSettlement("close",v,reads.review(v).fingerprint));assertEquals(0L,reads.detail(id).balance);assertTrue(dao.sales(id).isEmpty())}}
    @Test fun PC04I11Snapshot(){runBlocking{val f=fixture(repo,dao);val p=ready(f);val id=success(repo.confirmSettlement("close",p.draft.visit.id,p.fingerprint));success(repo.editMerchant("rename",dao.merchant(f.merchant)!!,MerchantDraft("Renamed")));assertEquals("Comércio fictício",reads.receipt(id).merchantName);assertEquals("TEST-STAND",reads.receipt(id).standCode)}}
    @Test fun PC04I12Stale(){runBlocking{val f=fixture(repo,dao);val p=ready(f);success(repo.editMerchant("rename",dao.merchant(f.merchant)!!,MerchantDraft("New")));assertEquals(OperationResult.Rejected(Failure.STALE_REVISION),repo.confirmSettlement("close",p.draft.visit.id,p.fingerprint));assertNull(dao.settlementByVisit(p.draft.visit.id))}}
    @Test fun PC04I13Rollback(){runBlocking{val f=fixture(repo,dao);val v=visit(f);success(save(v,listOf(CountEdit(f.product,49,0,0,0,1))));val preview=reads.review(v);dao.putBalance(StockBalance(CoreRepository.CENTRAL,f.product,Long.MAX_VALUE));val n=dao.movements().size;assertEquals(OperationResult.Rejected(Failure.INVALID_INPUT),repo.confirmSettlement("close",v,preview.fingerprint));assertNull(dao.settlementByVisit(v));assertEquals(50L,dao.balance(f.location,f.product));assertEquals(n,dao.movements().size)}}
    @Test fun PC04I14Replay(){runBlocking{val f=fixture(repo,dao);val p=ready(f);val id=success(repo.confirmSettlement("close",p.draft.visit.id,p.fingerprint));assertTrue((repo.confirmSettlement("close",p.draft.visit.id,p.fingerprint) as OperationResult.Success).replayed);assertTrue(repo.confirmSettlement("other",p.draft.visit.id,p.fingerprint) is OperationResult.Rejected);assertEquals(20L,dao.sales(id).single().qty);assertEquals(28L,dao.balance(f.location,f.product))}}
}
