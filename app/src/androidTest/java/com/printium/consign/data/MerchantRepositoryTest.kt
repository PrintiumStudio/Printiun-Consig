package com.printium.consign.data
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.printium.consign.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.*
import org.junit.Assert.*
import java.time.*
class MerchantRepositoryTest{
    private lateinit var db:ConsignDatabase
    private lateinit var repo:CoreRepository
    private lateinit var dao:CoreDao
    @Before fun setup(){db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(),ConsignDatabase::class.java).build();repo=CoreRepository(db);dao=db.coreDao()}
    @After fun cleanup(){db.close()}
    private fun rejected(f:Failure,r:OperationResult){assertEquals(OperationResult.Rejected(f),r)}
    @Test fun PC03I01CrudSearch(){runBlocking{val f=fixture(repo,dao);val m=dao.merchant(f.merchant)!!;success(repo.editMerchant("edit",m,MerchantDraft("New Shop","555","address",2500,3)));val rows=MerchantReadRepository(db).merchants(MerchantFilter("New",day=3)).first();assertEquals(f.merchant,rows.single().id);assertEquals(2500,rows.single().commissionBps);val start=System.nanoTime();repeat(20){MerchantReadRepository(db).merchants(MerchantFilter("New")).first()};android.util.Log.i("PC03_BENCH","20 queries, synthetic merchant rows="+rows.size+", elapsedMs="+((System.nanoTime()-start)/1000000))}}
    @Test fun PC03I02DuplicateNames(){runBlocking{val a=success(repo.createMerchant("a","Same"));val b=success(repo.createMerchant("b","Same"));assertNotEquals(a,b);assertEquals(2,MerchantReadRepository(db).merchants(MerchantFilter("Same")).first().size);assertEquals(2,MerchantReadRepository(db).sameName("same",""));assertEquals(1,MerchantReadRepository(db).sameName("Same",a))}}
    @Test fun PC03I03ConcurrentCas(){runBlocking{val f=fixture(repo,dao);val old=dao.merchant(f.merchant)!!;val results=coroutineScope{listOf(async{repo.editMerchant("a",old,MerchantDraft("A"))},async{repo.editMerchant("b",old,MerchantDraft("B"))}).awaitAll()};assertEquals(1,results.count{it.accepted});assertEquals(1,results.count{it==OperationResult.Rejected(Failure.STALE_REVISION)})}}
    @Test fun PC03I04CommissionOpen(){runBlocking{val f=fixture(repo,dao);success(repo.openVisit("v",f.stand,"2026-12-01","2026-12-07"));rejected(Failure.OPEN_VISIT,repo.editMerchant("rate",dao.merchant(f.merchant)!!,MerchantDraft("Shop",commissionBps=2000)));rejected(Failure.OPEN_VISIT,repo.updateCommission("old-rate",f.merchant,2000))}}
    @Test fun PC03I05Deactivate(){runBlocking{val f=fixture(repo,dao,0);val m=dao.merchant(f.merchant)!!;rejected(Failure.CANCEL_BLOCKED,repo.setMerchantActive("off",m,false));success(repo.setStandActive("standoff",dao.stand(f.stand)!!,false));success(repo.setMerchantActive("off",m,false));assertFalse(dao.merchant(f.merchant)!!.active)}}
    @Test fun PC03I06ReplayAudit(){runBlocking{val f=fixture(repo,dao);val m=dao.merchant(f.merchant)!!;val d=MerchantDraft("X");val a=repo.editMerchant("same",m,d);val b=repo.editMerchant("same",m,d);assertEquals(success(a),success(b));assertTrue((b as OperationResult.Success).replayed);assertNotNull(dao.audit("same"));rejected(Failure.DUPLICATE_CONFLICT,repo.editMerchant("same",m,d.copy(name="Y")))}}
}
