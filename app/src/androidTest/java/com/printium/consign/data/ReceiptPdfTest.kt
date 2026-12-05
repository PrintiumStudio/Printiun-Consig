package com.printium.consign.data
import android.content.Context
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.printium.consign.domain.*
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*
import java.io.*
class ReceiptPdfTest{
    private lateinit var context:Context
    private lateinit var db:ConsignDatabase
    private lateinit var repo:CoreRepository
    private lateinit var writer:ReceiptPdfWriter
    @Before fun setup(){context=ApplicationProvider.getApplicationContext();db=Room.inMemoryDatabaseBuilder(context,ConsignDatabase::class.java).build();repo=CoreRepository(db);writer=ReceiptPdfWriter(context)}
    @After fun cleanup(){db.close()}
    private suspend fun receipt():ReceiptSnapshot{val f=fixture(repo,db.coreDao());val id=closeTwenty(repo,f);return FinanceReadRepository(db){1000}.receipt(id)}
    private fun temporary()=File.createTempFile("pc04-test-",".pdf",context.cacheDir)
    @Test fun PC04I29Snapshot(){runBlocking{val r=receipt();assertEquals(10000L,r.gross);assertEquals(7000L,r.due);assertEquals(20L,r.sales.single().qty);assertEquals("Comércio fictício",r.merchantName)}}
    @Test fun PC04I30Letter(){runBlocking{val r=receipt();val f=temporary();try{writer.render(r,f);assertTrue(f.length()>0);val descriptor=ParcelFileDescriptor.open(f,ParcelFileDescriptor.MODE_READ_ONLY);PdfRenderer(descriptor).use{renderer->renderer.openPage(0).use{page->assertEquals(612,page.width);assertEquals(792,page.height)}}}finally{f.delete()}}}
    @Test fun PC04I31Pages(){runBlocking{val r=receipt();val f=temporary();try{val multi=r.copy(sales=List(100){r.sales.single().copy(sku="SKU-"+it)});writer.render(multi,f);val descriptor=ParcelFileDescriptor.open(f,ParcelFileDescriptor.MODE_READ_ONLY);PdfRenderer(descriptor).use{assertTrue(it.pageCount>1)};assertThrows(IllegalArgumentException::class.java){writer.render(r.copy(sales=List(10001){r.sales.single()}),f)}}finally{f.delete()}}}
    @Test fun PC04I32PublicModel(){runBlocking{val r=receipt();val text=ReceiptRules.lines(r).joinToString();assertTrue(text.contains("Settlement receipt"));assertTrue(text.contains("USD 70.00"));assertFalse(text.contains("Custo"));assertFalse(text.contains("Margin"));assertTrue(text.contains("Tax separate"))}}
    @Test fun PC04I33LegacyVoid(){runBlocking{val r=receipt().copy(merchantName=null,standCode=null,status="REVERSED",balance=0);val lines=ReceiptRules.lines(r);assertTrue(lines.any{it.contains("VOID")});assertTrue(lines.any{it.contains("Historical name unavailable")})}}
    @Test fun PC04I34StreamFailure(){runBlocking{val r=receipt();val f=temporary();try{writer.render(r,f);val failing=object:OutputStream(){override fun write(b:Int){throw IOException("fixture")}};assertThrows(IOException::class.java){writer.copy(f,failing)}}finally{f.delete()}}}
    @Test fun PC04I35NoMutation(){runBlocking{val r=receipt();val before=db.coreDao().auditCount();val f=temporary();try{writer.render(r,f);val out=ByteArrayOutputStream();writer.copy(f,out);assertEquals(f.length(),out.size().toLong());assertEquals(before,db.coreDao().auditCount());assertTrue(db.coreDao().payments(r.id).isEmpty())}finally{f.delete()}}}
}
