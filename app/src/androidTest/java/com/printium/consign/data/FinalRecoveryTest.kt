package com.printium.consign.data
import android.content.Context
import android.net.Uri
import android.graphics.Color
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
class FinalRecoveryTest{
    private lateinit var h:Pc06Harness
    @Before fun setup(){h=Pc06Harness()}
    @After fun cleanup(){h.cleanup()}

    private suspend fun interruption(checkpoint:String,after:Boolean=false){
        val(s,safe,d)=h.prepare();val before=h.fingerprint().digest
        h.backup.checkpoint={if(it==checkpoint)throw IOException("fixture interruption")}
        expectFailure{h.backup.restore(s,safe,"RESTAURAR")};assertTrue(h.gate.recoveryRequired)
        assertEquals(OperationResult.Rejected(Failure.STORAGE_FAILURE),h.core.createProduct("blocked","BLOCKED","Blocked",1,null))
        assertTrue(h.backup.startup());assertEquals(if(after)d else before,h.fingerprint().digest)
    }
    @Test fun PC07I25Diff(){runBlocking{val(s,safe,d)=h.prepare();val delta=s.review.differences.getValue("products");assertEquals(1L,delta.removed);assertEquals(0L,delta.added);assertEquals(3L,delta.unchanged);assertTrue(h.backup.restore(s,safe,"RESTAURAR"));assertEquals(d,h.fingerprint().digest)}}
    @Test fun PC07I26Before(){runBlocking{interruption("PREPARED")}}
    @Test fun PC07I27Photos(){runBlocking{interruption("PHOTOS_PUBLISHED")}}
    @Test fun PC07I28Clear(){runBlocking{interruption("AFTER_CLEAR")}}
    @Test fun PC07I29Commit(){runBlocking{interruption("AFTER_COMMIT",true)}}
    @Test fun PC07I30Mismatch(){runBlocking{h.init();val j=RestoreRecoveryJournal(h.context);j.prepare(RestoreMarker(UUID.randomUUID().toString(),"0".repeat(64),"1".repeat(64)));assertFalse(h.backup.startup());assertTrue(h.gate.recoveryRequired);assertEquals(OperationResult.Rejected(Failure.STORAGE_FAILURE),h.core.createProduct("blocked","B","B",1,null));assertNotNull(j.read());assertFalse(RecoveryRules.repairAllowed(false,true,true,"RECUPERAR"))}}
    @Test fun PC07I31ReadOnly(){runBlocking{h.populate();val(u,r)=h.export();val before=h.fingerprint().digest;val j=RestoreRecoveryJournal(h.context);j.prepare(RestoreMarker(UUID.randomUUID().toString(),"0".repeat(64),"1".repeat(64)));assertFalse(h.backup.startup());assertEquals(r.digest,h.backup.verify(u,h.pass()).digest);assertTrue(h.gate.recoveryRequired);assertEquals(before,h.fingerprint().digest);assertNotNull(j.read())}}
    @Test fun PC07I32Guard(){runBlocking{val(s,b,_)=h.prepare();val before=h.fingerprint().digest;expectFailure{h.backup.restore(s,b,"RECUPERAR")};assertEquals(before,h.fingerprint().digest);assertFalse(h.gate.recoveryRequired);h.backup.discard(s)}}

}
