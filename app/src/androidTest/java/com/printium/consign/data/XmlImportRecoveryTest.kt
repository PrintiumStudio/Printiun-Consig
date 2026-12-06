package com.printium.consign.data
import com.printium.consign.domain.*
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*
import java.util.UUID

class XmlImportRecoveryTest {
    private lateinit var h:Pc06Harness
    @Before fun setup(){h=Pc06Harness()}
    @After fun cleanup(){h.cleanup()}
    private suspend fun initial():Pair<Fixture,XmlInitialRequest>{
        val f=fixture(h.core,h.dao,0)
        val row=XmlInitialLine(CatalogDraft("XML-NEW","Modelo fictício",priceCents=500),null,null,10,XmlStockSource.DECLARED_PHYSICAL_RECEIPT,true,true)
        return f to XmlInitialRequest(UUID.randomUUID().toString(),f.stand,"TEST-STAND",h.dao.revision(CoreRepository.CENTRAL),h.dao.revision(f.location),50,listOf(row),"Fixture")
    }
    @Test fun SPI01I12Restore():Unit=runBlocking{
        val(f,r)=initial();val ref=success(h.core.importInitialXml(r))
        val(u,b)=h.export();expectFailure{h.backup.inspect(u,"wrong-password".toCharArray())}
        assertEquals(b.digest,h.fingerprint().digest)
        success(h.core.createProduct("extra","EXTRA","Fixture",100,null))
        val staged=h.inspect(u);val safety=h.backup.safety(staged,h.uri("safety.pcbackup"),h.pass())
        h.backup.restore(staged,safety,"RESTAURAR")
        assertEquals(b.digest,h.fingerprint().digest)
        assertEquals(OperationResult.Success(ref,true),h.core.importInitialXml(r))
        assertEquals(10L,h.dao.balance(f.location,h.dao.productBySku("XML-NEW")!!.id)!!)
    }
    @Test fun SPI01I13Maintenance():Unit=runBlocking{
        val(f,r)=initial();h.gate.blockForRecovery()
        try{assertEquals(OperationResult.Rejected(Failure.STORAGE_FAILURE),h.core.importInitialXml(r));assertNull(h.dao.productBySku("XML-NEW"));assertTrue(h.dao.balances(f.location).isEmpty())}
        finally{h.gate.recovered()}
        success(h.core.importInitialXml(r));assertEquals(10L,h.dao.balance(f.location,h.dao.productBySku("XML-NEW")!!.id)!!)
    }
}
