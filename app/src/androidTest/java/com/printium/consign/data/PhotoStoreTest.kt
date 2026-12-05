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
    // Deterministic EXIF APP1 fixture; avoid Android 8's platform EXIF writer limitation.
    // TIFF little-endian: IFD0 orientation=6, GPS IFD with a synthetic latitude.
    private fun jpegWithExif():ByteArray {
        val image=jpeg()
        require(image.size>2 && image[0].toInt() and 255==255 && image[1].toInt() and 255==216)
        val t=java.nio.ByteBuffer.allocate(92).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        t.put(0x49.toByte()).put(0x49.toByte()).putShort(42.toShort()).putInt(8)
        t.putShort(2.toShort())
        t.putShort(0x0112.toShort()).putShort(3.toShort()).putInt(1).putShort(6.toShort()).putShort(0.toShort())
        t.putShort(0x8825.toShort()).putShort(4.toShort()).putInt(1).putInt(38)
        t.putInt(0)
        check(t.position()==38)
        t.putShort(2.toShort())
        t.putShort(1.toShort()).putShort(2.toShort()).putInt(2).put('N'.code.toByte()).put(0.toByte()).putShort(0.toShort())
        t.putShort(2.toShort()).putShort(5.toShort()).putInt(3).putInt(68)
        t.putInt(0)
        check(t.position()==68)
        for(n in 1..3)t.putInt(n).putInt(1)
        check(t.position()==92)
        val exif=byteArrayOf(69,120,105,102,0,0)+t.array()
        val len=exif.size+2
        return image.copyOfRange(0,2)+byteArrayOf(0xff.toByte(),0xe1.toByte(),(len shr 8).toByte(),len.toByte())+
            exif+image.copyOfRange(2,image.size)
    }
    @Test fun I16ExifAndHash():Unit=runBlocking{
        val bytes=jpegWithExif()
        // Independently inspect fixture TIFF fields by their known byte offsets.
        // Do not depend on the Android 8 framework reader, which returned 0 for this valid APP1.
        val header=java.nio.ByteBuffer.wrap(bytes).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        assertEquals(0x0112,header.getShort(22).toInt() and 65535)
        assertEquals(6,header.getShort(30).toInt() and 65535)
        assertEquals(0x8825,header.getShort(34).toInt() and 65535)
        assertEquals(38,header.getInt(42))
        assertEquals(2,header.getShort(50).toInt() and 65535)
        assertEquals(2,header.getShort(64).toInt() and 65535)
        assertEquals(68,header.getInt(72))
        assertEquals(1,header.getInt(80))
        assertEquals(6,PhotoPolicy.jpegOrientation(bytes))
        store.withSynthetic(bytes,"image/jpeg"){p->
            val file=java.io.File(context.filesDir,"catalog_photos/"+p.relativePath)
            assertEquals(p.sha256,PhotoPolicy.digest(file.readBytes()))
            // Independently inspect all pre-SOS JPEG segments: no APP1 (EXIF/XMP),
            // APP13 (IPTC), or COM survives re-encoding. Never rely on a reader
            // returning null to prove privacy on API26.
            val output=file.readBytes()
            var pos=2
            var sawScan=false
            while(pos<output.size) {
                assertEquals(255,output[pos++].toInt() and 255)
                while(pos<output.size && output[pos].toInt() and 255==255)pos++
                val marker=output[pos++].toInt() and 255
                if(marker==0xda){sawScan=true;break}
                assertFalse("Metadata segment survived: "+marker,marker in setOf(0xe1,0xed,0xfe))
                val size=(output[pos].toInt() and 255)*256+(output[pos+1].toInt() and 255)
                assertTrue(size>=2 && pos+size<=output.size)
                pos+=size
            }
            assertTrue(sawScan)
            assertEquals(1,PhotoPolicy.jpegOrientation(output))
            val bitmap=store.verifiedBitmap(p)!!
            try{assertEquals(16,bitmap.width);assertEquals(32,bitmap.height)}finally{bitmap.recycle()}
        }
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
