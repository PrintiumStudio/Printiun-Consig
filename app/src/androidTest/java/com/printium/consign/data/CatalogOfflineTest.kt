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
class CatalogOfflineTest {
    private lateinit var context:Context;private lateinit var db:ConsignDatabase;private lateinit var repo:CoreRepository
    private val name="pc02-offline-test.db"
    private fun open()=Room.databaseBuilder(context,ConsignDatabase::class.java,name).addMigrations(CatalogMigration.V1_V2).build()
    @Before fun setup(){context=ApplicationProvider.getApplicationContext();context.deleteDatabase(name);db=open();repo=CoreRepository(db);runBlocking{repo.initialize()}}
    @After fun close(){db.close();context.deleteDatabase(name)}
    private fun draft()=CatalogDraft("OFFLINE","Fictício",priceCents=500)
    private fun restart(){db.close();db=open();repo=CoreRepository(db)}
    private fun jpeg():ByteArray{val b=android.graphics.Bitmap.createBitmap(19,21,android.graphics.Bitmap.Config.ARGB_8888);return java.io.ByteArrayOutputStream().use{out->b.compress(android.graphics.Bitmap.CompressFormat.JPEG,90,out);b.recycle();out.toByteArray()}}
    @Test fun I31ColdStart()=runBlocking{assertTrue(CatalogReadRepository(db).catalog(CatalogFilter()).first().isEmpty());assertEquals(1,db.coreDao().centralCount())}
    @Test fun I32PhotoReopen()=runBlocking{
        val p=PhotoStore(context,db).withSynthetic(jpeg(),"image/jpeg"){success(repo.createCatalogProduct("a",draft(),it))}
        restart();val row=db.coreDao().product(p)!!;val photo=db.coreDao().photo(row.photoId!!)!!;val b=PhotoStore(context,db).verifiedBitmap(photo);assertNotNull(b);b?.recycle()
    }
    @Test fun I33LedgerReopen()=runBlocking{
        val p=success(repo.createCatalogProduct("a",draft()));success(repo.produce("p",p,8));restart()
        assertEquals(8L,db.coreDao().balance(CoreRepository.CENTRAL,p)!!);assertEquals(1,CatalogReadRepository(db).ledger(p).first().size)
    }
    @Test fun I34Replay()=runBlocking{
        val p=success(repo.createCatalogProduct("a",draft()));val ref=success(repo.produce("p",p,8));restart()
        val result=repo.produce("p",p,8);assertEquals(OperationResult.Success(ref,true),result);assertEquals(8L,db.coreDao().balance(CoreRepository.CENTRAL,p)!!)
    }
    @Test fun I35MissingPhoto()=runBlocking{
        val store=PhotoStore(context,db);val p=store.withSynthetic(jpeg(),"image/jpeg"){success(repo.createCatalogProduct("a",draft(),it))}
        val photo=db.coreDao().photo(db.coreDao().product(p)!!.photoId!!)!!
        val file=java.io.File(context.filesDir,"catalog_photos/"+photo.relativePath)
        val original=file.readBytes()
        try{file.writeText("corrupt");assertNull(store.verifiedBitmap(photo));assertTrue(file.delete());assertNull(store.verifiedBitmap(photo));assertNotNull(db.coreDao().product(p))}
        finally{file.writeBytes(original)}
    }
    @Test fun I36EndToEnd()=runBlocking{
        val p=success(repo.createCatalogProduct("a",draft()));success(repo.produce("p",p,10));assertEquals(10L,CatalogReadRepository(db).catalog(CatalogFilter(query="offline")).first().single().centralQty)
        val f=fixture(repo,db.coreDao());val s=closeTwenty(repo,f);assertEquals(7000L,repo.paymentBalance(s));assertEquals(2,CatalogReadRepository(db).catalog(CatalogFilter()).first().size)
    }
}
