package com.printium.consign.data

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.printium.consign.domain.*
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.*
import org.junit.Assert.*
import java.util.UUID

class XmlImportRepositoryTest {
    private lateinit var db:ConsignDatabase
    private lateinit var core:CoreRepository
    private lateinit var dao:CoreDao
    @Before fun setup(){db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(),ConsignDatabase::class.java).build();core=CoreRepository(db);dao=db.coreDao();runBlocking{core.initialize()}}
    @After fun cleanup(){db.close()}
    private fun newLine(sku:String="NEW",qty:Long=10)=XmlInitialLine(CatalogDraft(sku,"Estrela",priceCents=500),null,null,qty,XmlStockSource.DECLARED_PHYSICAL_RECEIPT,true,true)
    private suspend fun request(f:Fixture,rows:List<XmlInitialLine>)=XmlInitialRequest(UUID.randomUUID().toString(),f.stand,"TEST-STAND",dao.revision(CoreRepository.CENTRAL),dao.revision(f.location),dao.stand(f.stand)!!.capacity,rows,"Inventário físico fictício")
    private suspend fun count(f:Fixture,visit:String,edit:CountEdit):XmlCountRequest{
        val v=dao.visit(visit)!!
        return XmlCountRequest(UUID.randomUUID().toString(),f.stand,visit,v.draftRevision,v.stockRevision,listOf(XmlCountLine(edit,dao.product(edit.productId)!!.catalogRevision,true)),"Conferência fictícia")
    }
    @Test fun SPI01I01AndroidParser():Unit=runBlocking{
        val xml="""<consigniumInventory schemaVersion="1" currency="USD" mode="INITIAL_INVENTORY" importId="11111111-1111-4111-8111-111111111111" standCode="TEST-STAND"><item sku="NEW" description="Estrela" quantity="2" quantityStatus="estimated" quantityMeaning="visible_minimum" priceStatus="unknown"/></consigniumInventory>"""
        assertEquals(2L,XmlInventoryParser.read(xml.byteInputStream()).items.single().quantity)
        assertTrue(runCatching{XmlInventoryParser.parse(("<!DOCTYPE x SYSTEM \"file:///tmp/no\">"+xml).toByteArray())}.isFailure)
        val context=ApplicationProvider.getApplicationContext<Context>()
        assertTrue(runCatching{XmlDocumentReader.read(context.contentResolver,Uri.parse("file:///tmp/no"))}.isFailure)
    }
    @Test fun SPI01I02AtomicInitial():Unit=runBlocking{
        val f=fixture(core,dao,0);val r=request(f,listOf(newLine()))
        val ref=success(core.importInitialXml(r));val product=dao.productBySku("NEW")!!
        assertEquals(10L,dao.balance(f.location,product.id)!!);assertEquals(0L,dao.balance(CoreRepository.CENTRAL,product.id)!!)
        assertEquals(ref,dao.audit(XmlImportRules.operationId(r.importId,XmlInventoryMode.INITIAL_INVENTORY,f.stand))!!.resultRef)
        assertEquals(0,core.summaries().first().settlements)
    }
    @Test fun SPI01I03Central():Unit=runBlocking{
        val f=fixture(core,dao,0);success(core.produce("central",f.product,12))
        val p=dao.product(f.product)!!
        val line=XmlInitialLine(CatalogDraft(p.skuNormalized,p.name,p.category,p.variant,p.priceCents,p.costCents),p.id,p.catalogRevision,10,XmlStockSource.EXISTING_CENTRAL,true,true)
        success(core.importInitialXml(request(f,listOf(line))))
        assertEquals(2L,dao.balance(CoreRepository.CENTRAL,p.id)!!);assertEquals(10L,dao.balance(f.location,p.id)!!);assertEquals(p,dao.productBySku(p.skuNormalized))
    }
    @Test fun SPI01I04Rollback():Unit=runBlocking{
        val f=fixture(core,dao,0,5);val r=request(f,listOf(newLine("A",3),newLine("B",3)))
        assertTrue(core.importInitialXml(r) is OperationResult.Rejected);assertNull(dao.productBySku("A"));assertNull(dao.productBySku("B"));assertTrue(dao.balances(f.location).isEmpty());assertNull(dao.audit(XmlImportRules.operationId(r.importId,XmlInventoryMode.INITIAL_INVENTORY,f.stand)))
    }
    @Test fun SPI01I05StaleOpen():Unit=runBlocking{
        val f=fixture(core,dao,0);val r=request(f,listOf(newLine()));success(core.openVisit("open",f.stand,"2026-12-01","2026-12-07"))
        assertTrue(core.importInitialXml(r) is OperationResult.Rejected);assertNull(dao.productBySku("NEW"))
    }
    @Test fun SPI01I06Replay():Unit=runBlocking{
        val f=fixture(core,dao,0);val r=request(f,listOf(newLine()));val first=success(core.importInitialXml(r))
        val again=CoreRepository(db).importInitialXml(r);assertEquals(OperationResult.Success(first,true),again)
        assertEquals(OperationResult.Rejected(Failure.DUPLICATE_CONFLICT),core.importInitialXml(r.copy(rows=listOf(newLine(qty=9)))))
        assertEquals(10L,dao.balance(f.location,dao.productBySku("NEW")!!.id)!!)
    }
    @Test fun SPI01I07DraftOnly():Unit=runBlocking{
        val f=fixture(core,dao,10);val v=success(core.openVisit("visit",f.stand,"2026-12-01","2026-12-07"))
        val r=count(f,v,CountEdit(f.product,6,3,0,1,0))
        success(core.importCountXml(r));assertEquals(10L,dao.balance(f.location,f.product)!!);assertNull(dao.settlementByVisit(v));assertEquals(3L,dao.counts(v).single().soldQty)
    }
    @Test fun SPI01I08Finance():Unit=runBlocking{
        val f=fixture(core,dao,10);val v=success(core.openVisit("visit",f.stand,"2026-12-01","2026-12-07"))
        success(core.importCountXml(count(f,v,CountEdit(f.product,6,3,0,1,0))))
        val review=FinanceReadRepository(db).review(v);assertEquals(1500L,review.totals.gross);assertEquals(450L,review.totals.commission);assertEquals(1050L,review.totals.due)
        val s=success(core.confirmSettlement("confirm",v,review.fingerprint));assertEquals(6L,dao.balance(f.location,f.product)!!)
        assertEquals(3L,dao.sales(s).single().qty);assertTrue(dao.payments(s).isEmpty())
        assertTrue(core.confirmSettlement("confirm2",v,review.fingerprint) is OperationResult.Rejected);assertEquals(6L,dao.balance(f.location,f.product)!!)
    }
    @Test fun SPI01I09StaleDraft():Unit=runBlocking{
        val f=fixture(core,dao,10);val v=success(core.openVisit("visit",f.stand,"2026-12-01","2026-12-07"))
        val r=count(f,v,CountEdit(f.product,6,4,0,0,0));success(core.saveCountDraft("manual",v,r.draftRevision,r.stockRevision,listOf(CountEdit(f.product,10,0,0,0,0)),0))
        assertEquals(OperationResult.Rejected(Failure.STALE_REVISION),core.importCountXml(r));assertEquals(10L,dao.counts(v).single().countedQty);assertNull(dao.settlementByVisit(v))
    }
    @Test fun SPI01I10Replenish():Unit=runBlocking{
        val f=fixture(core,dao,6);success(core.produce("central",f.product,2))
        val read=PlanningReadRepository(db);val snap=read.standSnapshot(f.stand,PlanningWindow("2026-12-01","2026-12-07"))
        val targets=mapOf(f.product to 10L);val line=ReplenishmentRules.plan(snap,7,20,targets).single{it.product.id==f.product}
        assertEquals(4L,line.need);assertEquals(2L,line.proposed);assertEquals(2L,line.centralShortage)
        val r=PlanRequest("REPLENISH",f.stand,snap.window,7,20,targets,deliveries=listOf(TransferLine(f.product,2)),reason="Teste")
        val preview=read.preview(r);success(core.confirmReplenishment("replenish",preview.fingerprint,r));assertEquals(8L,dao.balance(f.location,f.product)!!)
    }
    @Test fun SPI01I11NoDoubleTransfer():Unit=runBlocking{
        val f=fixture(core,dao,6);success(core.produce("central",f.product,4));val read=PlanningReadRepository(db)
        val s=read.standSnapshot(f.stand,PlanningWindow("2026-12-01","2026-12-07"))
        val targets=mapOf(f.product to 10L);val r=PlanRequest("REPLENISH",f.stand,s.window,7,20,targets,deliveries=listOf(TransferLine(f.product,4)),reason="Teste")
        val p=read.preview(r);val ref=success(core.confirmReplenishment("delivery",p.fingerprint,r))
        assertEquals(OperationResult.Success(ref,true),core.confirmReplenishment("delivery",p.fingerprint,r))
        val after=read.standSnapshot(f.stand,s.window);assertEquals(0L,ReplenishmentRules.plan(after,7,20,targets).single{it.product.id==f.product}.need)
        assertEquals(10L,dao.balance(f.location,f.product)!!)
    }
}
