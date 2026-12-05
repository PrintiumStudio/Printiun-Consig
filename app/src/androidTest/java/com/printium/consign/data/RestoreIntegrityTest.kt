package com.printium.consign.data
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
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
class RestoreIntegrityTest{
    private lateinit var h:Pc06Harness
    @Before fun setup(){h=Pc06Harness()}
    @After fun cleanup(){h.cleanup()}

    @Test fun PC06I31Roundtrip(){runBlocking{
        h.populate();val (u,r)=h.export();val new=Pc06Harness()
        try{
            new.init()
            val real=File(new.context.filesDir,"directory-sync").apply{check(mkdir())}
            // Verify the actual private path as well as its canonical spelling.
            BackupStorage.syncDirectory(real)
            BackupStorage.syncDirectory(real.canonicalFile)
            val link=File(new.context.filesDir,"directory-link")
            android.system.Os.symlink(real.absolutePath,link.absolutePath)
            try{assertThrows(IllegalArgumentException::class.java){BackupStorage.syncDirectory(link)}}finally{check(link.delete())}
            val target=new.uri("incoming.pcbackup")
            h.file(u).copyTo(new.file(target))
            val s=new.inspect(target)
            val expectedPhotos=s.manifest.photos.associate{it.name to File(s.dir,it.name).readBytes()}
            val safe=new.backup.safety(s,new.uri("safety.pcbackup"),new.pass())
            assertTrue(new.backup.restore(s,safe,"RESTAURAR"))
            val actual=new.fingerprint()
            assertEquals(r.digest,actual.digest)
            assertEquals(14,actual.tables.size)
            assertEquals(2,actual.photos.size)
            actual.photos.forEach{e->
                val restored=new.photos.exclusive{new.photos.original(Photo("unused",e.name,"image/jpeg",e.hash))}
                assertArrayEquals(expectedPhotos.getValue(e.name),restored)
            }
            assertTrue(new.backup.startup())
            assertEquals(r.digest,new.fingerprint().digest)
        }finally{new.cleanup()}
    }}
    @Test fun PC06I32Replace(){runBlocking{val (s,b,d)=h.prepare();assertNotNull(h.dao.productBySku("AFTER"));assertTrue(h.backup.restore(s,b,"RESTAURAR"));assertNull(h.dao.productBySku("AFTER"));assertEquals(d,h.fingerprint().digest)}}
    @Test fun PC06I33Replay(){runBlocking{val (s,b,d)=h.prepare();val original=h.dao.audit("fixture-pay")!!.resultRef;assertTrue(h.backup.restore(s,b,"RESTAURAR"));val set=h.dao.audit("close")!!.resultRef;val replay=h.core.recordPayment("fixture-pay",set,100,"CASH");assertEquals(OperationResult.Success(original,true),replay);assertEquals(d,h.fingerprint().digest)}}
    @Test fun PC06I34Draft(){runBlocking{val (s,b,_)=h.prepare();h.backup.restore(s,b,"RESTAURAR");val v=h.dao.audit("draft")!!.resultRef;assertEquals("OPEN",h.dao.visit(v)!!.status);assertEquals(20L,h.dao.counts(v).single().countedQty);val set=h.dao.audit("close")!!.resultRef;assertEquals(0L,FinanceRules.received(h.dao.payments(set)))}}
    @Test fun PC06I35Ledger(){runBlocking{val f=h.populate();h.dao.putBalance(StockBalance(f.location,f.product,999));expectFailure{h.export()};assertEquals(999L,h.dao.balance(f.location,f.product))}}
    @Test fun PC06I36MissingPhoto(){runBlocking{h.populate();val (u,_)=h.export();val s=h.inspect(u);try{File(s.dir,s.manifest.photos.first().name).delete();expectFailure{RestoreValidator(h.context,h.storage).validate(s.dir,s.manifest)}}finally{h.backup.discard(s)}}}
    @Test fun PC06I37Schema(){runBlocking{h.populate();val (u,_)=h.export();val s=h.inspect(u);try{expectFailure{RestoreValidator(h.context,h.storage).validate(s.dir,s.manifest.copy(schemaHash="0".repeat(64)))}}finally{h.backup.discard(s)}}}
    @Test fun PC06I38Confirm(){runBlocking{val (s,b,_)=h.prepare();val before=h.fingerprint().digest;expectFailure{h.backup.restore(s,b,"CANCEL")};assertEquals(before,h.fingerprint().digest);h.backup.discard(s)}}
    @Test fun PC06I39Rollback(){runBlocking{val (s,b,_)=h.prepare();val before=h.fingerprint().digest;h.backup.checkpoint={if(it=="TABLE_products")throw IOException("fixture")};expectFailure{h.backup.restore(s,b,"RESTAURAR")};assertTrue(h.gate.recoveryRequired);assertEquals(before,h.fingerprint().digest);assertTrue(h.backup.startup());assertNotNull(h.dao.productBySku("AFTER"))}}
    @Test fun PC06I40Restart(){runBlocking{val (s,b,d)=h.prepare();assertTrue(h.backup.restore(s,b,"RESTAURAR"));assertTrue(h.backup.startup());assertEquals(d,h.fingerprint().digest);assertFalse(h.gate.recoveryRequired)}}

}
