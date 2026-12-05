package com.printium.consign.data
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import android.content.Context
import com.printium.consign.domain.*
import kotlinx.coroutines.*
import org.junit.*
import org.junit.Assert.*

class PaymentLedgerTest{
    private lateinit var db:ConsignDatabase
    private lateinit var repo:CoreRepository
    private lateinit var dao:CoreDao
    private lateinit var reads:FinanceReadRepository
    @Before fun setup(){db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(),ConsignDatabase::class.java).build();repo=CoreRepository(db);dao=db.coreDao();reads=FinanceReadRepository(db)}
    @After fun cleanup(){db.close()}
    private suspend fun visit(f:Fixture)=success(repo.openVisit("visit",f.stand,"2026-12-01","2026-12-07"))
    private suspend fun save(v:String,edits:List<CountEdit>,tax:Long=0):OperationResult{val d=reads.draft(v);return repo.saveCountDraft(java.util.UUID.randomUUID().toString(),v,d.visit.draftRevision,d.visit.stockRevision,edits,tax)}
    private suspend fun pay(id:String,op:String,amount:Long,allow:Boolean=false)=repo.confirmPayment(op,id,reads.detail(id).fingerprint,amount,"CASH","fixture",allow)
    @Test fun PC04I15PartialTotalExcess(){runBlocking{val f=fixture(repo,dao);val id=closeTwenty(repo,f);success(pay(id,"p1",2000));assertEquals(5000L,reads.detail(id).balance);success(pay(id,"p2",5000));assertEquals(0L,reads.detail(id).balance);success(pay(id,"p3",100,true));assertEquals(-100L,reads.detail(id).balance)}}
    @Test fun PC04I16NoExcess(){runBlocking{val f=fixture(repo,dao);val id=closeTwenty(repo,f);assertEquals(OperationResult.Rejected(Failure.EXCESS_CONFIRMATION),pay(id,"p",7001));assertTrue(dao.payments(id).isEmpty())}}
    @Test fun PC04I17Stale(){runBlocking{val f=fixture(repo,dao);val id=closeTwenty(repo,f);val old=reads.detail(id);success(pay(id,"p1",100));assertEquals(OperationResult.Rejected(Failure.STALE_REVISION),repo.confirmPayment("p2",id,old.fingerprint,100,"CASH","",false))}}
    @Test fun PC04I18Reverse(){runBlocking{val f=fixture(repo,dao);val id=closeTwenty(repo,f);val p=success(pay(id,"p",100));success(repo.confirmReversal("rev",id,p,reads.detail(id).fingerprint,"fixture"));assertEquals(0L,reads.detail(id).received);assertEquals(OperationResult.Rejected(Failure.DUPLICATE_CONFLICT),repo.confirmReversal("rev2",id,p,reads.detail(id).fingerprint,"fixture"))}}
    @Test fun PC04I19CancelBlocked(){runBlocking{val f=fixture(repo,dao);val id=closeTwenty(repo,f);success(pay(id,"p",100));assertEquals(OperationResult.Rejected(Failure.CANCEL_BLOCKED),repo.confirmCancellation("cancel",id,reads.detail(id).fingerprint,true,"fixture"))}}
    @Test fun PC04I20CancelCapacity(){runBlocking{val f=fixture(repo,dao);val id=closeTwenty(repo,f);success(repo.produce("extra",f.product,10));success(repo.transfer("refill",f.product,CoreRepository.CENTRAL,f.location,10));assertEquals(OperationResult.Rejected(Failure.CAPACITY),repo.confirmCancellation("cancel",id,reads.detail(id).fingerprint,true,"fixture"));assertEquals(38L,dao.balance(f.location,f.product));success(repo.transfer("return",f.product,f.location,CoreRepository.CENTRAL,10));success(repo.confirmCancellation("cancel",id,reads.detail(id).fingerprint,true,"fixture"));assertEquals(48L,dao.balance(f.location,f.product));assertEquals(0L,reads.detail(id).balance)}}
    @Test fun PC04I21ReplayRace(){runBlocking{val f=fixture(repo,dao);val id=closeTwenty(repo,f);val fp=reads.detail(id).fingerprint;val a=coroutineScope{listOf(async{repo.confirmPayment("same",id,fp,100,"CASH","",false)},async{repo.confirmPayment("same",id,fp,100,"CASH","",false)}).awaitAll()};assertTrue(a.all{it is OperationResult.Success});assertEquals(1,dao.payments(id).size);assertEquals(6900L,CoreRepository(db).paymentBalance(id))}}
}
