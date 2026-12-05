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
class DashboardRepositoryTest{
    private lateinit var h:Pc06Harness
    @Before fun setup(){h=Pc06Harness()}
    @After fun cleanup(){h.cleanup()}
    @Test fun PC06I01Filter(){runBlocking{val f=h.populate();val all=h.report.dashboard(h.filter);val one=h.report.dashboard(h.filter.copy(merchantId=f.merchant));assertEquals(2,all.merchants);assertEquals(1,one.merchants);assertEquals(20L,one.totals.qty);assertEquals(3L,all.stock.distributed-one.stock.distributed)}}
    @Test fun PC06I02Cohort(){runBlocking{h.populate();val d=h.report.dashboard(h.filter);assertEquals(10000L,d.totals.net);assertEquals(7000L,d.totals.due);val other=h.report.dashboard(ReportFilter(PlanningWindow("2026-12-08","2026-12-31")));assertEquals(0L,other.totals.net)}}
    @Test fun PC06I03Reversal(){runBlocking{val f=fixture(h.core,h.dao);val id=closeTwenty(h.core,f);success(h.core.cancelSettlement("cancel",id,true,"fixture"));assertEquals(0L,h.report.dashboard(h.filter).totals.net)}}
    @Test fun PC06I04OutsidePayment(){runBlocking{val f=fixture(h.core,h.dao);val id=closeTwenty(h.core,f);success(h.core.recordPayment("outside",id,300,"CASH"));val d=h.report.dashboard(ReportFilter(PlanningWindow("2026-12-01","2026-12-07")));assertEquals(300L,d.totals.received);assertEquals(0L,d.cash.receipts)}}
    @Test fun PC06I05CashReversal(){runBlocking{h.populate();val d=h.report.dashboard(ReportFilter(PlanningWindow("2026-12-09","2026-12-09")));assertEquals(100L,d.cash.receipts);assertEquals(100L,d.cash.reversals);assertEquals(0L,d.cash.net);assertEquals(0L,d.totals.net)}}
    @Test fun PC06I06Independent(){runBlocking{val f=fixture(h.core,h.dao);val id=closeTwenty(h.core,f);success(h.core.recordPayment("a",id,200,"CASH"));success(h.core.recordPayment("b",id,300,"CASH"));val d=h.report.dashboard(h.filter);assertEquals(20L,d.totals.qty);assertEquals(10000L,d.totals.gross);assertEquals(500L,d.totals.received)}}
    @Test fun PC06I07Excess(){runBlocking{val f=fixture(h.core,h.dao);val id=closeTwenty(h.core,f);success(h.core.recordPayment("pay",id,7100,"CASH"));val d=h.report.dashboard(h.filter);assertEquals(0L,d.totals.outstanding);assertEquals(100L,d.totals.excess);assertEquals(1,d.totals.overpaid)}}
    @Test fun PC06I08Unknown(){runBlocking{val f=fixture(h.core,h.dao);success(h.core.updateProduct("unknown",f.product,"Unknown",500,null,true));closeTwenty(h.core,f);val d=h.report.dashboard(h.filter);assertNull(d.totals.cost);assertEquals(1,d.totals.unknownCost)}}
    @Test fun PC06I09Stock(){runBlocking{val f=fixture(h.core,h.dao);val d=h.report.dashboard(h.filter);assertEquals(50L,d.stock.distributed);assertEquals(0L,d.stock.central);assertEquals(1,d.stock.fullStands);assertEquals(0,d.stock.low);success(h.core.produce("extra",f.product,10));assertEquals(10L,h.report.dashboard(h.filter).stock.central)}}
    @Test fun PC06I10SnapshotBenchmark(){runBlocking{
        h.populate();val initial=h.report.dashboard(h.filter)
        val samples=mutableListOf<Double>();repeat(20){val t=System.nanoTime();val d=h.report.dashboard(h.filter);samples.add((System.nanoTime()-t)/1_000_000.0);assertEquals(initial.totals,d.totals)}
        val p95=samples.sorted()[18];android.util.Log.i("PC06_BENCH","small populated fixture dashboard samples=20 p95=$p95 API=${android.os.Build.VERSION.SDK_INT}")
        assertTrue(p95<=1000);success(h.core.createProduct("extra-kpi","MORE","More",1,null));assertEquals(initial.activeProducts+1,h.report.dashboard(h.filter).activeProducts)
    }}

}
