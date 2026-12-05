package com.printium.consign.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.printium.consign.domain.*
import kotlinx.coroutines.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CoreRepositoryTest {
    private lateinit var db: ConsignDatabase
    private lateinit var repo: CoreRepository
    private lateinit var dao: CoreDao
    @Before fun setup() { db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(),ConsignDatabase::class.java).build(); repo=CoreRepository(db); dao=db.coreDao() }
    @After fun tearDown() { db.close() }
    private fun assertRejected(expected: Failure, actual: OperationResult) { assertEquals(OperationResult.Rejected(expected),actual) }
    @Test fun catalogDuplicate() { runBlocking { val f=fixture(repo,dao); assertRejected(Failure.DUPLICATE_CONFLICT,repo.createProduct("other"," test-sku ","x",1,null)); assertNotNull(dao.product(f.product)) } }
    @Test fun inactivationHistory() { runBlocking { val f=fixture(repo,dao); val s=closeTwenty(repo,f); success(repo.updateProduct("edit",f.product,"New",900,null,false)); assertEquals("Modelo fictício",dao.sales(s).single().nameSnapshot); assertFalse(requireNotNull(dao.product(f.product)).active) } }
    @Test fun transferConservation() { runBlocking { val f=fixture(repo,dao); assertEquals(50L,dao.balance(f.location,f.product)); assertEquals(0L,dao.balance(CoreRepository.CENTRAL,f.product)); assertEquals(50L,dao.allBalances().sumOf{it.qty}) } }
    @Test fun insufficientStock() { runBlocking { val f=fixture(repo,dao); assertRejected(Failure.INSUFFICIENT_STOCK,repo.transfer("bad",f.product,f.location,CoreRepository.CENTRAL,51)); assertEquals(50L,dao.balance(f.location,f.product)) } }
    @Test fun capacityRollback() { runBlocking { val f=fixture(repo,dao); success(repo.produce("extra",f.product,1)); val before=dao.movements().size; assertRejected(Failure.CAPACITY,repo.transfer("overflow",f.product,CoreRepository.CENTRAL,f.location,1)); assertEquals(1L,dao.balance(CoreRepository.CENTRAL,f.product)); assertEquals(before,dao.movements().size); assertNull(dao.audit("overflow")) } }
    @Test fun classifiedSettlement() { runBlocking { val f=fixture(repo,dao); val s=closeTwenty(repo,f); val row=requireNotNull(dao.settlement(s)); assertEquals(10000L,row.grossCents); assertEquals(3000L,row.commissionCents); assertEquals(7000L,row.printiumDueCents); assertEquals(28L,dao.balance(f.location,f.product)); assertEquals(setOf("SALE","DAMAGE"),dao.movements().filter{it.referenceId==s}.map{it.type}.toSet()) } }
    @Test fun unresolvedBlocks() { runBlocking { val f=fixture(repo,dao); val v=success(repo.openVisit("visit",f.stand,"2026-12-01","2026-12-07")); assertRejected(Failure.UNRESOLVED_COUNT,repo.closeVisit("close",v,listOf(CoreRepository.CountInput(f.product,49,0,0,0,0,1)))); assertNull(dao.settlementByVisit(v)); assertEquals(50L,dao.balance(f.location,f.product)) } }
    @Test fun surplusBlocks() { runBlocking { val f=fixture(repo,dao); val v=success(repo.openVisit("visit",f.stand,"2026-12-01","2026-12-07")); assertRejected(Failure.UNRESOLVED_COUNT,repo.closeVisit("close",v,listOf(CoreRepository.CountInput(f.product,51,0,0,0,0,0)))) } }
    @Test fun returnAndLoss() { runBlocking { val f=fixture(repo,dao); val v=success(repo.openVisit("visit",f.stand,"2026-12-01","2026-12-07")); val s=success(repo.closeVisit("close",v,listOf(CoreRepository.CountInput(f.product,45,0,2,0,3,0)))); assertEquals(3L,dao.balance(CoreRepository.CENTRAL,f.product)); assertEquals(0L,requireNotNull(dao.settlement(s)).grossCents); assertEquals(setOf("LOSS","RETURN"),dao.movements().filter{it.referenceId==s}.map{it.type}.toSet()) } }
    @Test fun replenishmentNotSale() { runBlocking { val f=fixture(repo,dao); val s=closeTwenty(repo,f); success(repo.produce("extra",f.product,22)); success(repo.transfer("refill",f.product,CoreRepository.CENTRAL,f.location,22)); assertEquals(50L,dao.balance(f.location,f.product)); assertEquals(10000L,requireNotNull(dao.settlement(s)).grossCents) } }
    @Test fun changedStockBlocksClose() { runBlocking { val f=fixture(repo,dao); val v=success(repo.openVisit("visit",f.stand,"2026-12-01","2026-12-07")); success(repo.transfer("return",f.product,f.location,CoreRepository.CENTRAL,1)); assertRejected(Failure.UNRESOLVED_COUNT,repo.closeVisit("close",v,listOf(CoreRepository.CountInput(f.product,50,0,0,0,0,0)))) } }
    @Test fun commissionSnapshot() { runBlocking { val f=fixture(repo,dao); val s=closeTwenty(repo,f); success(repo.updateCommission("rate",f.merchant,5000)); success(repo.updateProduct("price",f.product,"changed",999,null,true)); assertEquals(3000,requireNotNull(dao.settlement(s)).commissionBps); assertEquals(500L,dao.sales(s).single().priceCents) } }
    @Test fun doubleCloseAndOverlap() { runBlocking { val f=fixture(repo,dao); closeTwenty(repo,f); val v=requireNotNull(dao.audit("visit")).resultRef; assertRejected(Failure.CLOSED_VISIT,repo.closeVisit("another",v,emptyList())); assertRejected(Failure.CLOSED_VISIT,repo.openVisit("overlap",f.stand,"2026-12-07","2026-12-10")) } }
    @Test fun partialAndExcess() { runBlocking { val f=fixture(repo,dao); val s=closeTwenty(repo,f); success(repo.recordPayment("p1",s,3000,"CASH")); assertEquals(4000L,repo.paymentBalance(s)); success(repo.recordPayment("p2",s,4100,"CASH")); assertEquals(-100L,repo.paymentBalance(s)); assertEquals(28L,dao.balance(f.location,f.product)) } }
    @Test fun paymentReversal() { runBlocking { val f=fixture(repo,dao); val s=closeTwenty(repo,f); val p=success(repo.recordPayment("p1",s,7000,"CASH")); success(repo.reversePayment("rev",p,"fixture")); assertEquals(7000L,repo.paymentBalance(s)); assertRejected(Failure.DUPLICATE_CONFLICT,repo.reversePayment("rev2",p,"fixture")) } }
    @Test fun cancelRestrictionsAndRestore() { runBlocking { val f=fixture(repo,dao); val s=closeTwenty(repo,f); val p=success(repo.recordPayment("p",s,100,"CASH")); assertRejected(Failure.CANCEL_BLOCKED,repo.cancelSettlement("c1",s,true,"fixture")); success(repo.reversePayment("r",p,"fixture")); assertRejected(Failure.CANCEL_BLOCKED,repo.cancelSettlement("c2",s,false,"fixture")); success(repo.cancelSettlement("c3",s,true,"physical return")); assertEquals(48L,dao.balance(f.location,f.product)); assertEquals(0L,repo.paymentBalance(s)); assertEquals("REVERSED",requireNotNull(dao.settlement(s)).status) } }
    @Test fun idempotentAndConflict() { runBlocking { val f=fixture(repo,dao); val r=repo.produce("repeat",f.product,2); val again=repo.produce("repeat",f.product,2); assertEquals(success(r),success(again)); assertTrue((again as OperationResult.Success).replayed); assertRejected(Failure.DUPLICATE_CONFLICT,repo.produce("repeat",f.product,3)); assertEquals(2L,dao.balance(CoreRepository.CENTRAL,f.product)) } }
    @Test fun concurrentTransfer() { runBlocking { val f=fixture(repo,dao); val results=coroutineScope { listOf(async{repo.transfer("race1",f.product,f.location,CoreRepository.CENTRAL,30)},async{repo.transfer("race2",f.product,f.location,CoreRepository.CENTRAL,30)}).awaitAll() }; assertEquals(1,results.count{it is OperationResult.Success}); assertEquals(20L,dao.balance(f.location,f.product)); assertEquals(30L,dao.balance(CoreRepository.CENTRAL,f.product)) } }
}
