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
class RestoreRecoveryTest{
    private lateinit var h:Pc06Harness
    @Before fun setup(){h=Pc06Harness()}
    @After fun cleanup(){h.cleanup()}

    @Test fun PC06I41WriterGate(){runBlocking{h.init();h.gate.exclusive{assertEquals(OperationResult.Rejected(Failure.STORAGE_FAILURE),h.core.createProduct("blocked","B","Blocked",1,null))};assertNull(h.dao.productBySku("B"));success(h.core.createProduct("ok","OK","OK",1,null))}}
    @Test fun PC06I42LockOrder(){runBlocking{h.populate();withTimeout(10000){coroutineScope{val a=async(Dispatchers.IO){h.export()};val b=async(Dispatchers.IO){h.photos.cleanup()};a.await();b.await()}};assertEquals(2,h.fingerprint().photos.size)}}
    @Test fun PC06I43FinancePending(){runBlocking{h.populate();val i=h.finance.begin("PAYMENT","fixture",BackupRules.hash(byteArrayOf(1)));try{expectFailure{h.export()}}finally{h.finance.clear(i.op)};assertTrue(h.export().second.verified)}}
    @Test fun PC06I44PlanningPending(){runBlocking{h.populate();val i=h.planning.begin("PRODUCTION",CoreRepository.CENTRAL,BackupRules.hash(byteArrayOf(2)));try{expectFailure{h.export()}}finally{h.planning.clear(i.op)}}}
    @Test fun PC06I45StaleSafety(){runBlocking{val(s,b,_)=h.prepare();success(h.core.createProduct("newer","NEWER","Newer",1,null));expectFailure{h.backup.restore(s,b,"RESTAURAR")};assertNotNull(h.dao.productBySku("NEWER"));h.backup.discard(s)}}
    @Test fun PC06I46BeforePublish(){runBlocking{val(s,b,_)=h.prepare();val before=h.fingerprint().digest;h.backup.checkpoint={if(it=="PREPARED")throw IOException("fixture")};expectFailure{h.backup.restore(s,b,"RESTAURAR")};assertTrue(h.backup.startup());assertEquals(before,h.fingerprint().digest)}}
    @Test fun PC06I47AfterPublish(){runBlocking{val(s,b,_)=h.prepare();val before=h.fingerprint().digest;h.backup.checkpoint={if(it=="PHOTOS_PUBLISHED")throw IOException("fixture")};expectFailure{h.backup.restore(s,b,"RESTAURAR")};assertTrue(h.backup.startup());assertEquals(before,h.fingerprint().digest)}}
    @Test fun PC06I48AfterCommit(){runBlocking{val(s,b,d)=h.prepare();h.backup.checkpoint={if(it=="AFTER_COMMIT")throw IOException("fixture")};expectFailure{h.backup.restore(s,b,"RESTAURAR")};assertTrue(h.gate.recoveryRequired);assertTrue(h.backup.startup());assertEquals(d,h.fingerprint().digest);assertNull(h.dao.productBySku("AFTER"))}}
    @Test fun PC06I49MarkerMismatch(){runBlocking{h.init();val j=RestoreRecoveryJournal(h.context);j.prepare(RestoreMarker(UUID.randomUUID().toString(),"0".repeat(64),"1".repeat(64)));assertFalse(h.backup.startup());assertTrue(h.gate.recoveryRequired);assertEquals(OperationResult.Rejected(Failure.STORAGE_FAILURE),h.core.createProduct("blocked","B","B",1,null));j.clear();assertTrue(h.backup.startup())}}
    @Test fun PC06I50OfflineRecovery(){runBlocking{val(s,b,d)=h.prepare();h.backup.restore(s,b,"RESTAURAR");assertTrue(h.backup.startup());assertEquals(d,h.fingerprint().digest);success(h.core.createProduct("post","POST","Post",1,null));assertNotNull(h.dao.productBySku("POST"))}}

}
