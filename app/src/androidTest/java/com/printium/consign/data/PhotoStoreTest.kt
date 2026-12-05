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
class PhotoStoreTest {
    private lateinit var context:Context;private lateinit var db:ConsignDatabase;private lateinit var repo:CoreRepository;private lateinit var store:PhotoStore
    @Before fun setup(){context=ApplicationProvider.getApplicationContext();db=Room.inMemoryDatabaseBuilder(context,ConsignDatabase::class.java).build();repo=CoreRepository(db);store=PhotoStore(context,db);runBlocking{repo.initialize()}}
    @After fun close(){db.close()}
    private fun draft(s:String)=CatalogDraft(s,"Fictício",priceCents=500)
    private fun jpeg(w:Int=32,h:Int=16):ByteArray {
        val b=android.graphics.Bitmap.createBitmap(w,h,android.graphics.Bitmap.Config.ARGB_8888);b.eraseColor(android.graphics.Color.BLUE)
        return java.io.ByteArrayOutputStream().use{out->b.compress(android.graphics.Bitmap.CompressFormat.JPEG,90,out);b.recycle();out.toByteArray()}
    }
    @Test fun I13Import():Unit=runBlocking{
        val id=store.withSynthetic(jpeg(),"image/jpeg"){success(repo.createCatalogProduct("a",draft("PHOTO-A"),it))}
        val p=db.coreDao().photo(db.coreDao().product(id)!!.photoId!!)!!
        val bitmap=store.verifiedBitmap(p);assertNotNull(bitmap);bitmap?.recycle()
    }
    @Test fun I14Corrupt(){assertThrows(IllegalArgumentException::class.java){store.encode(jpeg(),"image/png")};assertThrows(IllegalArgumentException::class.java){store.encode(byteArrayOf(1,2,3),"image/jpeg")}}
    @Test fun I15Oversized(){assertThrows(IllegalArgumentException::class.java){store.encode(ByteArray(PhotoPolicy.MAX_INPUT+1),"image/jpeg")};val out=store.encode(jpeg(2000,1000),"image/jpeg");val b=android.graphics.BitmapFactory.decodeByteArray(out,0,out.size);assertEquals(1600,b.width);b.recycle()}
    @Test fun I16ExifAndHash():Unit=runBlocking{
        val tmp=java.io.File.createTempFile("pc02-exif",".jpg",context.cacheDir)
        try{
            tmp.writeBytes(jpeg())
            android.media.ExifInterface(tmp.absolutePath).apply{setAttribute(android.media.ExifInterface.TAG_ORIENTATION,"6");setAttribute(android.media.ExifInterface.TAG_GPS_LATITUDE,"1/1,2/1,3/1");saveAttributes()}
            store.withSynthetic(tmp.readBytes(),"image/jpeg"){p->
                val file=java.io.File(context.filesDir,"catalog_photos/"+p.relativePath);assertEquals(p.sha256,PhotoPolicy.digest(file.readBytes()))
                val exif=android.media.ExifInterface(file.absolutePath);assertNull(exif.getAttribute(android.media.ExifInterface.TAG_GPS_LATITUDE))
                val bitmap=store.verifiedBitmap(p)!!;assertEquals(16,bitmap.width);assertEquals(32,bitmap.height);bitmap.recycle()
            }
        }finally{tmp.delete()}
    }
    @Test fun I17DedupAndRemove():Unit=runBlocking{
        val a=store.withSynthetic(jpeg(),"image/jpeg"){success(repo.createCatalogProduct("a",draft("PHOTO-A"),it))}
        val b=store.withSynthetic(jpeg(),"image/jpeg"){success(repo.createCatalogProduct("b",draft("PHOTO-B"),it))}
        val first=db.coreDao().product(a)!!.photoId!!;assertEquals(first,db.coreDao().product(b)!!.photoId)
        store.withSelected(null){success(repo.editCatalogProduct("remove",a,0,draft("PHOTO-A"),removePhoto=true))}
        assertNull(db.coreDao().product(a)!!.photoId);assertNotNull(db.coreDao().photo(first))
    }
    @Test fun I18OrphanRecovery():Unit=runBlocking{
        success(repo.createCatalogProduct("a",draft("PHOTO-A")))
        val bytes=jpeg(41,23)
        var path=""
        store.withSynthetic(bytes,"image/jpeg"){p->path=p.relativePath;assertEquals(OperationResult.Rejected(Failure.DUPLICATE_CONFLICT),repo.createCatalogProduct("fail",draft("PHOTO-A"),p))}
        assertNull(db.coreDao().photoByPath(path));val file=java.io.File(context.filesDir,"catalog_photos/$path");assertTrue(file.isFile)
        assertTrue(file.setLastModified(1));store.cleanup(172_800_000L);assertFalse(file.exists())
        val id=store.withSynthetic(bytes,"image/jpeg"){success(repo.createCatalogProduct("retry",draft("PHOTO-B"),it))}
        assertNotNull(db.coreDao().product(id)!!.photoId)
    }
}
