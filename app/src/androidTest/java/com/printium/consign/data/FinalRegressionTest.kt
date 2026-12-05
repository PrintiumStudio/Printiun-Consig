package com.printium.consign.data
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Debug
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import com.printium.consign.domain.*
import kotlinx.coroutines.*
import org.junit.*
import org.junit.Assert.*
import java.io.*
import java.time.*
import java.util.UUID
class FinalRegressionTest{
    private lateinit var h:Pc06Harness
    @Before fun setup(){h=Pc06Harness()}
    @After fun cleanup(){h.cleanup()}

    @Test fun PC07I01Flow(){runBlocking{val f=h.populate();val d=h.report.dashboard(h.filter);assertEquals(20L,d.totals.qty);assertEquals(7000L,d.totals.due);assertEquals(2,d.merchants);val r=h.report.report("MERCHANT",h.filter.copy(merchantId=f.merchant),true);assertTrue(r.public);val (u,b)=h.export();assertEquals(b.digest,h.backup.verify(u,h.pass()).digest)}}
    @Test fun PC07I02Count(){runBlocking{
        h.init();val m=success(h.core.createMerchant("m","Fixture"));val s=success(h.core.createStand("s",m,"FIFTY",50,"2026-12-01"));val loc=h.dao.standLocation(s)!!.id
        val products=(0 until 50).map{k->val p=success(h.core.createProduct("p$k","SKU-$k","Item $k",500,100));success(h.core.produce("produce$k",p,1));success(h.core.transfer("transfer$k",p,CoreRepository.CENTRAL,loc,1));p}
        val v=success(h.core.openVisit("v",s,"2026-12-01","2026-12-07"));val d=FinanceReadRepository(h.db).draft(v);assertEquals(50,d.rows.size)
        val start=System.nanoTime();success(h.core.saveCountDraft("draft",v,d.visit.draftRevision,d.visit.stockRevision,products.map{CountEdit(it,0,1,0,0,0)},0))
        val p=FinanceReadRepository(h.db).review(v);val ref=success(h.core.confirmSettlement("confirm",v,p.fingerprint))
        android.util.Log.i("PC07_BENCH","50-SKU fixture save+review+close ms="+(System.nanoTime()-start)/1_000_000.0+" API="+android.os.Build.VERSION.SDK_INT)
        assertEquals(50,h.dao.sales(ref).size);assertEquals(25000L,h.dao.settlement(ref)!!.grossCents);assertEquals(17500L,h.dao.settlement(ref)!!.printiumDueCents)
    }}
    @Test fun PC07I03Tax(){runBlocking{val f=fixture(h.core,h.dao);val v=success(h.core.openVisit("v",f.stand,"2026-12-01","2026-12-07"));val ref=success(h.core.closeVisit("close",v,listOf(CoreRepository.CountInput(f.product,30,20,0,0,0,0)),500));val s=h.dao.settlement(ref)!!;assertEquals(500L,s.taxCents);assertEquals(7000L,s.printiumDueCents);assertEquals(3000L,s.commissionCents)}}
    @Test fun PC07I04Loss(){runBlocking{val f=fixture(h.core,h.dao);val v=success(h.core.openVisit("v",f.stand,"2026-12-01","2026-12-07"));val ref=success(h.core.closeVisit("c",v,listOf(CoreRepository.CountInput(f.product,45,0,2,1,2,0))));assertTrue(h.dao.sales(ref).isEmpty());assertEquals(0L,h.dao.settlement(ref)!!.grossCents);assertEquals(2L,h.dao.balance(CoreRepository.CENTRAL,f.product));assertEquals(45L,h.dao.balance(f.location,f.product))}}
    @Test fun PC07I05Payment(){runBlocking{val f=fixture(h.core,h.dao);val s=closeTwenty(h.core,f);val p=success(h.core.recordPayment("pay",s,1000,"CASH"));assertEquals(6000L,h.core.paymentBalance(s));success(h.core.reversePayment("reverse",p,"fixture"));assertEquals(7000L,h.core.paymentBalance(s));assertEquals(20L,h.report.dashboard(h.filter).totals.qty)}}
    @Test fun PC07I06Planning(){runBlocking{val f=fixture(h.core,h.dao);val visit=success(h.core.openVisit("past",f.stand,"2026-11-01","2026-11-07"));success(h.core.closeVisit("past-close",visit,listOf(CoreRepository.CountInput(f.product,28,20,0,2,0,0))));val w=PlanningWindow("2026-11-01","2026-11-07");val reads=PlanningReadRepository(h.db,h.fixed);val p=PlanRequest("PRODUCTION",deliveries=listOf(TransferLine(f.product,5)),reason="finished");success(h.core.confirmProduction("prod",reads.preview(p).fingerprint,p));val r=PlanRequest("REPLENISH",f.stand,w,targets=mapOf(f.product to 33),deliveries=listOf(TransferLine(f.product,5)),reason="fixture");success(h.core.confirmReplenishment("refill",reads.preview(r).fingerprint,r));assertEquals(33L,h.dao.balance(f.location,f.product));val rank=reads.ranking(RankingFilter(w)).single();assertEquals(33L,rank.distributedQty);assertTrue(rank.historicalLabels.single().contains("Modelo fictício"));assertEquals(20L,rank.qty)}}
    @Test fun PC07I07Replay(){runBlocking{val f=fixture(h.core,h.dao);val r=PlanRequest("PRODUCTION",deliveries=listOf(TransferLine(f.product,2)),reason="fixture");val reads=PlanningReadRepository(h.db,h.fixed);val p=reads.preview(r);val ref=success(h.core.confirmProduction("same",p.fingerprint,r));assertEquals(OperationResult.Success(ref,true),h.core.confirmProduction("same",p.fingerprint,r));assertEquals(OperationResult.Rejected(Failure.DUPLICATE_CONFLICT),h.core.confirmProduction("same",p.fingerprint,r.copy(reason="other")));assertEquals(2L,h.dao.balance(CoreRepository.CENTRAL,f.product))}}
    @Test fun PC07I08Restart(){runBlocking{h.populate();val before=h.fingerprint();assertTrue(h.backup.startup());assertEquals(before.digest,h.fingerprint().digest);val f=h.report.dashboard(h.filter);assertEquals(20L,f.totals.qty)}}

}
