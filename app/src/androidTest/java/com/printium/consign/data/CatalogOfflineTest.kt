package com.printium.consign.data

import android.content.Context
import androidx.room.Room
import androidx.room.withTransaction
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
    @Test fun I31ColdStart():Unit=runBlocking{assertTrue(CatalogReadRepository(db).catalog(CatalogFilter()).first().isEmpty());assertEquals(1,db.coreDao().centralCount())}
    @Test fun I32PhotoReopen():Unit=runBlocking{
        val p=PhotoStore(context,db).withSynthetic(jpeg(),"image/jpeg"){success(repo.createCatalogProduct("a",draft(),it))}
        restart();val row=db.coreDao().product(p)!!;val photo=db.coreDao().photo(row.photoId!!)!!;val b=PhotoStore(context,db).verifiedBitmap(photo);assertNotNull(b);b?.recycle()
    }
    @Test fun I33LedgerReopen():Unit=runBlocking{
        val p=success(repo.createCatalogProduct("a",draft()));success(repo.produce("p",p,8));restart()
        assertEquals(8L,db.coreDao().balance(CoreRepository.CENTRAL,p)!!);assertEquals(1,CatalogReadRepository(db).ledger(p).first().size)
    }
    @Test fun I34Replay():Unit=runBlocking{
        val p=success(repo.createCatalogProduct("a",draft()));val ref=success(repo.produce("p",p,8));restart()
        val result=repo.produce("p",p,8);assertEquals(OperationResult.Success(ref,true),result);assertEquals(8L,db.coreDao().balance(CoreRepository.CENTRAL,p)!!)
    }
    @Test fun I35MissingPhoto():Unit=runBlocking{
        val store=PhotoStore(context,db);val p=store.withSynthetic(jpeg(),"image/jpeg"){success(repo.createCatalogProduct("a",draft(),it))}
        val photo=db.coreDao().photo(db.coreDao().product(p)!!.photoId!!)!!
        val file=java.io.File(context.filesDir,"catalog_photos/"+photo.relativePath)
        val original=file.readBytes()
        try{file.writeText("corrupt");assertNull(store.verifiedBitmap(photo));assertTrue(file.delete());assertNull(store.verifiedBitmap(photo));assertNotNull(db.coreDao().product(p))}
        finally{file.writeBytes(original)}
    }
    @Test fun I36EndToEnd():Unit=runBlocking{
        val p=success(repo.createCatalogProduct("a",draft()));success(repo.produce("p",p,10));assertEquals(10L,CatalogReadRepository(db).catalog(CatalogFilter(query="offline")).first().single().centralQty)
        val f=fixture(repo,db.coreDao());val s=closeTwenty(repo,f);assertEquals(7000L,repo.paymentBalance(s));assertEquals(2,CatalogReadRepository(db).catalog(CatalogFilter()).first().size)
        // Synthetic performance dataset; no user records, no external service.
        db.withTransaction {
            val sql=db.openHelper.writableDatabase
            val productStmt=sql.compileStatement("INSERT INTO products (id,skuNormalized,name,category,variant,photoId,priceCents,costCents,active,reorderPointQty,catalogRevision) VALUES (?,?,?,?,?,NULL,500,100,1,5,0)")
            val moveStmt=sql.compileStatement("INSERT INTO stock_movements (id,eventId,productId,fromLocationId,toLocationId,qty,type,occurredAt,referenceId,reason,reversalOf) VALUES (?,?,?,NULL,?,1,'PRODUCTION',?,?, '',NULL)")
            val balanceStmt=sql.compileStatement("INSERT INTO stock_balances(locationId,productId,qty) VALUES (?,?,10)")
            try {
                repeat(5000){ index ->
                    val id="bench-"+index
                    productStmt.bindString(1,id);productStmt.bindString(2,"BENCH-"+index);productStmt.bindString(3,"Fixture "+index)
                    productStmt.bindString(4,"Synthetic");productStmt.bindString(5,"V");productStmt.executeInsert()
                    balanceStmt.bindString(1,CoreRepository.CENTRAL);balanceStmt.bindString(2,id);balanceStmt.executeInsert()
                    repeat(10){ n ->
                        val event="bench-"+index+"-"+n
                        moveStmt.bindString(1,event);moveStmt.bindString(2,event);moveStmt.bindString(3,id)
                        moveStmt.bindString(4,CoreRepository.CENTRAL);moveStmt.bindLong(5,n.toLong());moveStmt.bindString(6,event)
                        moveStmt.executeInsert()
                    }
                }
            }finally{productStmt.close();moveStmt.close();balanceStmt.close()}
            sql.query("EXPLAIN QUERY PLAN SELECT p.id,COALESCE(b.qty,0) FROM products p LEFT JOIN stock_balances b ON b.productId=p.id AND b.locationId=? WHERE p.name LIKE ? AND p.category=? ORDER BY p.name,p.id LIMIT 50",arrayOf(CoreRepository.CENTRAL,"%Fixture%","Synthetic")).use{c->
                while(c.moveToNext())android.util.Log.i("PC02_BENCH","plan "+c.getString(3))
            }
        }
        val read=CatalogReadRepository(db)
        val first=CatalogFilter(category="Synthetic")
        val filtered=CatalogFilter(query="Fixture",category="Synthetic",status=CatalogStatus.ACTIVE)
        read.catalog(first).first();read.catalog(filtered).first()
        val samples=(1..20).map {
            val start=android.os.SystemClock.elapsedRealtimeNanos()
            assertEquals(50,read.catalog(first).first().size);assertEquals(50,read.catalog(filtered).first().size)
            (android.os.SystemClock.elapsedRealtimeNanos()-start)/1_000_000.0
        }.sorted()
        val p95=samples[18]
        android.util.Log.i("PC02_BENCH","5000 SKU 50000 movements p95(ms)="+p95+" API="+android.os.Build.VERSION.SDK_INT)
        assertTrue("Catalog query p95(ms)="+p95,p95<=500.0)
    }
}
