package com.printium.consign.data
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.room.withTransaction
import com.printium.consign.domain.*
import kotlinx.coroutines.*
import org.junit.*
import org.junit.Assert.*
import java.io.*
import java.time.*
class ReportExportTest{
    private lateinit var h:Pc06Harness
    @Before fun setup(){h=Pc06Harness()}
    @After fun cleanup(){h.cleanup()}
    @Test fun PC06I11Executive(){runBlocking{h.populate();val r=h.report.report("EXECUTIVE",h.filter);val d=h.report.dashboard(h.filter);assertEquals(FinanceRules.usd(d.totals.net),r.rows.single{it[0].text=="Líquido"}[2].text)}}
    @Test fun PC06I12Cash(){runBlocking{h.populate();val r=h.report.report("CASH",h.filter);assertEquals(setOf("RECEIPT","REVERSAL"),r.rows.map{it[2].text}.toSet());assertTrue(r.rows.any{it.last().text=="-1.00"})}}
    @Test fun PC06I13StockMovements(){runBlocking{h.populate();val s=h.report.report("STOCK",h.filter);val m=h.report.report("MOVEMENTS",h.filter);assertTrue(s.rows.any{it[0].text=="Central"});assertTrue(m.rows.any{it[3].text=="SALE"});assertTrue(m.rows.any{it[3].text=="DAMAGE"})}}
    @Test fun PC06I14Public(){runBlocking{val f=h.populate();val r=h.report.report("MERCHANT",h.filter.copy(merchantId=f.merchant),true);assertTrue(r.public);assertTrue(r.rows.isNotEmpty());assertTrue(r.headers.none{it.contains("Custo")||it.contains("Margem")});assertFalse(r.rows.flatten().any{it.text=="Second Store"});expectFailure{h.report.report("MERCHANT",h.filter,true)}}}
    @Test fun PC06I15Csv(){runBlocking{h.init();val r=ReportRules.snapshot("SALES",h.filter,0,false,listOf("SKU","USD"),listOf(listOf(ReportRules.text("=SUM(1,2)"),ReportRules.cents(-125))),emptyList());val f=File(h.root,"test.csv");ReportCsvWriter(h.context).render(r,f);val b=f.readBytes();assertArrayEquals(byteArrayOf(0xef.toByte(),0xbb.toByte(),0xbf.toByte()),b.copyOfRange(0,3));assertTrue(String(b,Charsets.UTF_8).contains("'=SUM(1,2)"));assertTrue(String(b,Charsets.UTF_8).contains("-1.25"))}}
    @Test fun PC06I16Pdf(){runBlocking{h.populate();val r=h.report.report("EXECUTIVE",h.filter);val f=File(h.root,"test.pdf");ReportPdfWriter(h.context).render(r,f);val fd=ParcelFileDescriptor.open(f,ParcelFileDescriptor.MODE_READ_ONLY);PdfRenderer(fd).use{renderer->renderer.openPage(0).use{p->assertEquals(612,p.width);assertEquals(792,p.height)}}}}
    @Test fun PC06I17Pages(){runBlocking{val r=ReportRules.snapshot("SALES",h.filter,0,false,listOf("SKU"),List(100){listOf(ReportRules.text("Item "+it+" "+ "text ".repeat(20)))},emptyList());val f=File(h.root,"pages.pdf");ReportPdfWriter(h.context).render(r,f);PdfRenderer(ParcelFileDescriptor.open(f,ParcelFileDescriptor.MODE_READ_ONLY)).use{assertTrue(it.pageCount>1)}}}
    @Test fun PC06I18Snapshot(){runBlocking{val f=fixture(h.core,h.dao);closeTwenty(h.core,f);val r=h.report.report("SALES",h.filter);success(h.core.updateProduct("change",f.product,"Different",999,null,true));val out=File(h.root,"snapshot.csv");ReportCsvWriter(h.context).render(r,out);assertTrue(out.readText().contains("Modelo fictício"));assertFalse(out.readText().contains("Different"));assertEquals(r.digest,r.digest)}}
    @Test fun PC06I19Failure(){runBlocking{h.populate();val r=h.report.report("EXECUTIVE",h.filter);expectFailure{ReportCsvWriter(h.context).export(r,android.net.Uri.parse("file:///not-allowed"))};expectFailure{ReportPdfWriter(h.context).export(r,android.net.Uri.parse("file:///not-allowed"))}}}
    @Test fun PC06I20NoMutation(){runBlocking{h.populate();val before=h.fingerprint().digest;val r=h.report.report("EXECUTIVE",h.filter);ReportCsvWriter(h.context).render(r,File(h.root,"a.csv"));ReportPdfWriter(h.context).render(r,File(h.root,"a.pdf"));assertEquals(before,h.fingerprint().digest)}}

}
