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
class CatalogRepositoryTest {
    private lateinit var db:ConsignDatabase;private lateinit var repo:CoreRepository;private lateinit var dao:CoreDao
    @Before fun setup(){db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(),ConsignDatabase::class.java).build();repo=CoreRepository(db);dao=db.coreDao();runBlocking{repo.initialize()}}
    @After fun close(){db.close()}
    private fun draft(sku:String="CAT-1")=CatalogDraft(sku,"Fictício","Chaveiros","Azul",500,100,5)
    @Test fun I01Variants():Unit=runBlocking{
        val a=success(repo.createCatalogProduct("a",draft()));val b=success(repo.createCatalogProduct("b",draft("CAT-2").copy(variant="Verde")))
        assertNotEquals(a,b);assertEquals(2,CatalogReadRepository(db).catalog(CatalogFilter()).first().size)
    }
    @Test fun I02Duplicates():Unit=runBlocking{
        success(repo.createCatalogProduct("a",draft()));assertEquals(OperationResult.Rejected(Failure.DUPLICATE_CONFLICT),repo.createCatalogProduct("b",draft(" cat-1 ")))
        assertNull(dao.audit("b"))
    }
    @Test fun I03Edit():Unit=runBlocking{
        val p=success(repo.createCatalogProduct("a",draft()));success(repo.editCatalogProduct("b",p,0,draft().copy(category="Abridores",variant="Preto",priceCents=701,costCents=null)))
        val row=requireNotNull(dao.product(p));assertEquals("Abridores",row.category);assertEquals("Preto",row.variant);assertEquals(701L,row.priceCents);assertNull(row.costCents);assertEquals(1L,row.catalogRevision)
    }
    @Test fun I04Stale():Unit=runBlocking{
        val p=success(repo.createCatalogProduct("a",draft()));val out=coroutineScope{listOf(async{repo.editCatalogProduct("b",p,0,draft().copy(name="B"))},async{repo.editCatalogProduct("c",p,0,draft().copy(name="C"))}).awaitAll()}
        assertEquals(1,out.count{it is OperationResult.Success});assertTrue(out.contains(OperationResult.Rejected(Failure.STALE_REVISION)));assertEquals(1L,dao.product(p)!!.catalogRevision)
    }
    @Test fun I05Inactive():Unit=runBlocking{
        val p=success(repo.createCatalogProduct("a",draft()));success(repo.produce("prod",p,2));success(repo.setCatalogActive("off",p,0,false));assertFalse(dao.product(p)!!.active)
        assertEquals(OperationResult.Rejected(Failure.DUPLICATE_CONFLICT),repo.createCatalogProduct("dup",draft()));assertEquals(2L,dao.balance(CoreRepository.CENTRAL,p)!!)
        assertTrue(repo.produce("blocked",p,1) is OperationResult.Rejected);success(repo.setCatalogActive("on",p,1,true));assertTrue(dao.product(p)!!.active)
    }
    @Test fun I06OpenVisitAndSnapshots():Unit=runBlocking{
        val f=fixture(repo,dao);val visit=success(repo.openVisit("visit",f.stand,"2026-12-01","2026-12-07"))
        val d=CatalogDraft("TEST-SKU","Novo","", "",900,null)
        assertEquals(OperationResult.Rejected(Failure.OPEN_VISIT),repo.editCatalogProduct("blocked",f.product,0,d))
        val s=success(repo.closeVisit("close",visit,listOf(CoreRepository.CountInput(f.product,28,20,0,2,0,0))))
        success(repo.editCatalogProduct("changed",f.product,0,d));assertEquals(500L,dao.sales(s).single().priceCents);assertEquals("Modelo fictício",dao.sales(s).single().nameSnapshot)
    }
}
