package com.printium.consign.data
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import android.content.Context
import com.printium.consign.domain.*
import kotlinx.coroutines.*
import org.junit.*
import org.junit.Assert.*

class CountDraftRepositoryTest{
    private lateinit var db:ConsignDatabase
    private lateinit var repo:CoreRepository
    private lateinit var dao:CoreDao
    private lateinit var reads:FinanceReadRepository
    @Before fun setup(){db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(),ConsignDatabase::class.java).build();repo=CoreRepository(db);dao=db.coreDao();reads=FinanceReadRepository(db)}
    @After fun cleanup(){db.close()}
    private suspend fun visit(f:Fixture)=success(repo.openVisit("visit",f.stand,"2026-12-01","2026-12-07"))
    private suspend fun save(v:String,edits:List<CountEdit>,tax:Long=0):OperationResult{val d=reads.draft(v);return repo.saveCountDraft(java.util.UUID.randomUUID().toString(),v,d.visit.draftRevision,d.visit.stockRevision,edits,tax)}
    @Test fun PC04I01Partial(){runBlocking{val f=fixture(repo,dao);val v=visit(f);val n=dao.movements().size;success(save(v,listOf(CountEdit(f.product,20,0,0,0,0))));assertEquals(30L,dao.counts(v).single().unresolvedQty);assertEquals(n,dao.movements().size);assertNull(dao.settlementByVisit(v))}}
    @Test fun PC04I02TaxDiscount(){runBlocking{val f=fixture(repo,dao);val v=visit(f);success(save(v,listOf(CountEdit(f.product,30,20,0,0,0,100)),50));assertEquals(50L,reads.draft(v).visit.draftTaxCents);assertEquals(100L,dao.counts(v).single().draftDiscountCents)}}
    @Test fun PC04I03Reopen(){runBlocking{val c:Context=ApplicationProvider.getApplicationContext();val name="pc04-draft.db";c.deleteDatabase(name);var disk=Room.databaseBuilder(c,ConsignDatabase::class.java,name).build();try{val r=CoreRepository(disk);val f=fixture(r,disk.coreDao());val v=success(r.openVisit("v",f.stand,"2026-12-01","2026-12-07"));val d=FinanceReadRepository(disk).draft(v);success(r.saveCountDraft("draft",v,0,d.visit.stockRevision,listOf(CountEdit(f.product,30,0,0,0,0)),10));disk.close();disk=Room.databaseBuilder(c,ConsignDatabase::class.java,name).build();assertEquals(30L,disk.coreDao().counts(v).single().countedQty);assertEquals(10L,disk.coreDao().visit(v)!!.draftTaxCents)}finally{disk.close();c.deleteDatabase(name)}}}
    @Test fun PC04I04Cas(){runBlocking{val f=fixture(repo,dao);val v=visit(f);val d=reads.draft(v);val a=coroutineScope{listOf(async{repo.saveCountDraft("a",v,0,d.visit.stockRevision,listOf(CountEdit(f.product,20,0,0,0,0)),0)},async{repo.saveCountDraft("b",v,0,d.visit.stockRevision,listOf(CountEdit(f.product,21,0,0,0,0)),0)}).awaitAll()};assertEquals(1,a.count{it is OperationResult.Success});assertEquals(1,a.count{it==OperationResult.Rejected(Failure.STALE_REVISION)})}}
    @Test fun PC04I05StockStale(){runBlocking{val f=fixture(repo,dao);val v=visit(f);val d=reads.draft(v);success(repo.transfer("legacy",f.product,f.location,CoreRepository.CENTRAL,1));assertEquals(OperationResult.Rejected(Failure.STALE_REVISION),repo.saveCountDraft("draft",v,0,d.visit.stockRevision,emptyList(),0))}}
    @Test fun PC04I06Refresh(){runBlocking{val f=fixture(repo,dao);val v=visit(f);success(save(v,listOf(CountEdit(f.product,30,20,0,0,0,100)),50));success(repo.refreshVisit("refresh",v,"fixture"));val d=reads.draft(v);assertEquals(2L,d.visit.draftRevision);assertEquals(0L,d.visit.draftTaxCents);assertEquals(0L,d.rows.single().count.draftDiscountCents)}}
    @Test fun PC04I07ReplaySurplus(){runBlocking{val f=fixture(repo,dao);val v=visit(f);val d=reads.draft(v);val e=listOf(CountEdit(f.product,51,0,0,0,0));success(repo.saveCountDraft("same",v,0,d.visit.stockRevision,e,0));assertTrue((repo.saveCountDraft("same",v,0,d.visit.stockRevision,e,0) as OperationResult.Success).replayed);assertEquals(OperationResult.Rejected(Failure.DUPLICATE_CONFLICT),repo.saveCountDraft("same",v,0,d.visit.stockRevision,e,1));assertEquals(OperationResult.Rejected(Failure.UNRESOLVED_COUNT),repo.confirmSettlement("close",v,"wrong"))}}
}
