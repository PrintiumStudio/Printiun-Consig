package com.printium.consign.data
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.printium.consign.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.*
import org.junit.Assert.*
import java.time.*
class VisitLifecycleTest{
    private lateinit var db:ConsignDatabase
    private lateinit var repo:CoreRepository
    private lateinit var dao:CoreDao
    @Before fun setup(){db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(),ConsignDatabase::class.java).build();repo=CoreRepository(db);dao=db.coreDao()}
    @After fun cleanup(){db.close()}
    private fun rejected(f:Failure,r:OperationResult){assertEquals(OperationResult.Rejected(f),r)}
    @Test fun PC03I19Schedule(){runBlocking{val f=fixture(repo,dao,0);val clock=Clock.fixed(Instant.parse("2026-12-07T01:00:00Z"),ZoneOffset.UTC);val dates=MerchantReadRepository(db,clock).schedule().map{it.date};assertEquals(listOf(LocalDate.parse("2026-12-07"),LocalDate.parse("2026-12-14")),dates);assertEquals(f.stand,MerchantReadRepository(db,clock).schedule().first().stand.id)}}
    @Test fun PC03I20Snapshot(){runBlocking{val f=fixture(repo,dao);val v=success(repo.openVisit("v",f.stand,"2026-12-01","2026-12-07"));assertEquals(50L,dao.counts(v).single().expectedQty);assertEquals(dao.revision(f.location),dao.visit(v)!!.stockRevision)}}
    @Test fun PC03I21Overlap(){runBlocking{val f=fixture(repo,dao);val v=success(repo.openVisit("v",f.stand,"2026-12-01","2026-12-07"));rejected(Failure.CLOSED_VISIT,repo.openVisit("v2",f.stand,"2026-12-08","2026-12-14"));success(repo.closeVisit("close",v,listOf(CoreRepository.CountInput(f.product,50,0,0,0,0,0))));rejected(Failure.CLOSED_VISIT,repo.openVisit("v3",f.stand,"2026-12-07","2026-12-10"))}}
    @Test fun PC03I22Cancel(){runBlocking{val f=fixture(repo,dao);val v=success(repo.openVisit("v",f.stand,"2026-12-01","2026-12-07"));val n=dao.movements().size;success(repo.cancelVisit("cancel",v,"fixture"));assertEquals("CANCELLED",dao.visit(v)!!.status);assertEquals(n,dao.movements().size);assertEquals(50L,dao.counts(v).single().expectedQty);assertNotNull(dao.audit("cancel"));rejected(Failure.CLOSED_VISIT,repo.refreshVisit("refresh",v,"fixture"))}}
    @Test fun PC03I23Refresh(){runBlocking{val f=fixture(repo,dao);val v=success(repo.openVisit("v",f.stand,"2026-12-01","2026-12-07"));success(repo.transfer("legacy",f.product,f.location,CoreRepository.CENTRAL,1));success(repo.refreshVisit("refresh",v,"fixture"));assertEquals(49L,dao.counts(v).single().expectedQty);assertEquals("OPEN",dao.visit(v)!!.status)}}
    @Test fun PC03I24Settlement(){runBlocking{val f=fixture(repo,dao);val settlement=closeTwenty(repo,f);val restarted=CoreRepository(db);success(restarted.updateCommission("rate",f.merchant,3500));assertEquals(3000,dao.settlement(settlement)!!.commissionBps);assertEquals(500L,dao.sales(settlement).single().priceCents);assertEquals(7000L,restarted.paymentBalance(settlement))}}
}
