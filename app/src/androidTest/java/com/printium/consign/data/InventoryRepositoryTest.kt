package com.printium.consign.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.printium.consign.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class InventoryRepositoryTest {
    private lateinit var db:ConsignDatabase;private lateinit var repo:CoreRepository;private lateinit var dao:CoreDao;private lateinit var product:String
    @Before fun setup(){db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(),ConsignDatabase::class.java).build();repo=CoreRepository(db);dao=db.coreDao();runBlocking{repo.initialize();product=success(repo.createCatalogProduct("p",CatalogDraft("STOCK","Fictício",priceCents=500,reorderPointQty=3)))}}
    @After fun close(){db.close()}
    @Test fun I07Produce():Unit=runBlocking{
        success(repo.produce("prod",product,8));assertEquals(8L,dao.balance(CoreRepository.CENTRAL,product)!!);assertEquals("PRODUCTION",dao.movements().single().type)
    }
    @Test fun I08AdjustIn():Unit=runBlocking{
        val ref=success(repo.reconcileCentral("count",product,0,4,"Contagem"));val m=dao.movements().single()
        assertEquals("ADJUST_IN",m.type);assertEquals(ref,m.referenceId);assertEquals("Contagem",m.reason);assertEquals("Contagem",dao.audit("count")!!.reason)
    }
    @Test fun I09AdjustOutAndZero():Unit=runBlocking{
        success(repo.produce("prod",product,4));success(repo.reconcileCentral("out",product,4,1,"Avaria central"))
        assertEquals(1L,dao.balance(CoreRepository.CENTRAL,product)!!);assertTrue(dao.movements().any{it.type=="ADJUST_OUT"})
        assertTrue(repo.reconcileCentral("zero",product,1,1,"Sem mudança") is OperationResult.Rejected)
    }
    @Test fun I10Concurrent():Unit=runBlocking{
        val outcomes=coroutineScope{listOf(async{repo.reconcileCentral("a",product,0,3,"A")},async{repo.reconcileCentral("b",product,0,4,"B")}).awaitAll()}
        assertEquals(1,outcomes.count{it is OperationResult.Success});assertTrue(outcomes.contains(OperationResult.Rejected(Failure.STALE_REVISION)))
    }
    @Test fun I11Rollback():Unit=runBlocking{
        // Inject an audit failure AFTER the ledger/balance mutations.
        withContext(Dispatchers.IO){db.openHelper.writableDatabase.execSQL("CREATE TRIGGER test_abort_audit BEFORE INSERT ON audit_events BEGIN SELECT RAISE(ABORT,'fixture'); END")}
        assertEquals(OperationResult.Rejected(Failure.STORAGE_FAILURE),repo.reconcileCentral("fail",product,0,4,"Teste"))
        assertNull(dao.balance(CoreRepository.CENTRAL,product));assertTrue(dao.movements().isEmpty());assertNull(dao.audit("fail"))
    }
    @Test fun I12Conservation():Unit=runBlocking{
        val f=fixture(repo,dao);val settlement=closeTwenty(repo,f)
        success(repo.reconcileCentral("plus",f.product,0,4,"Contagem"));success(repo.reconcileCentral("minus",f.product,4,2,"Contagem"))
        val projected=mutableMapOf<Pair<String,String>,Long>()
        for(m in dao.movements()){m.fromLocationId?.let{val key=it to m.productId;projected[key]=(projected[key]?:0)-m.qty};m.toLocationId?.let{val key=it to m.productId;projected[key]=(projected[key]?:0)+m.qty}}
        assertEquals(projected,dao.allBalances().associate{(it.locationId to it.productId) to it.qty})
        assertEquals(10000L,dao.settlement(settlement)!!.grossCents)
    }
}
