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
class FinalBackupSafetyTest{
    private lateinit var h:Pc06Harness
    @Before fun setup(){h=Pc06Harness()}
    @After fun cleanup(){h.cleanup()}

    private fun repo(t:BackupTransport)=BackupRepository(h.context,h.db,h.photos,h.finance,h.planning,h.gate,t)
    @Test fun PC07I17Unicode(){runBlocking{h.populate();val uri=h.uri("unicode.pcbackup");val phrase="Senha longa ç 123 🔐";val r=h.backup.export(uri,phrase.toCharArray());assertTrue(r.verified);assertEquals(r.digest,h.backup.verify(uri,phrase.toCharArray()).digest)}}
    @Test fun PC07I18Alias(){runBlocking{
        h.populate();val(u,r)=h.export();var opens=0
        val t=object:BackupTransport{override fun input(uri:Uri)=h.file(u).inputStream();override fun output(uri:Uri):OutputStream{opens++;return h.file(u).outputStream()};override fun identity(uri:Uri)="same-file"}
        val b=repo(t);val s=b.inspect(u,h.pass());try{expectFailure{b.safety(s,h.uri("alias.pcbackup"),h.pass())};assertEquals(0,opens);assertEquals(r.digest,b.verify(u,h.pass()).digest)}finally{b.discard(s)}
    }}
    @Test fun PC07I19Distinct(){runBlocking{h.populate();val(u,_)=h.export();val s=h.inspect(u);try{val safe=h.backup.safety(s,h.uri("distinct.pcbackup"),h.pass());assertTrue(safe.receipt.verified);assertEquals(s.review.currentDigest,safe.digest);assertTrue(h.file(u).exists())}finally{h.backup.discard(s)}}}
    @Test fun PC07I20Partial(){runBlocking{
        h.init();val target=h.uri("partial.pcbackup")
        val t=object:BackupTransport{
            override fun input(uri:Uri)=h.file(uri).inputStream()
            override fun output(uri:Uri):OutputStream{val out=h.file(uri).outputStream();return object:OutputStream(){override fun write(b:Int){out.write(b);throw IOException("fixture partial")};override fun close(){out.close()}}}
        }
        expectFailure{repo(t).export(target,h.pass())};assertTrue(h.file(target).length()<=1);assertNull(h.backup.lastVerified())
    }}
    @Test fun PC07I21NoReopen(){runBlocking{h.init();val t=object:BackupTransport{override fun input(uri:Uri):InputStream=throw IOException("fixture denied");override fun output(uri:Uri)=h.file(uri).outputStream()};val r=repo(t).export(h.uri("denied.pcbackup"),h.pass());assertFalse(r.verified);assertNull(h.backup.lastVerified())}}
    @Test fun PC07I22Space(){runBlocking{h.init();val b=h.fingerprint().digest;expectFailure{h.storage.space(Long.MAX_VALUE-1)};assertEquals(b,h.fingerprint().digest)}}
    @Test fun PC07I23ChangedSource(){runBlocking{val(s,safe,_)=h.prepare();val before=h.fingerprint().digest;h.file(s.source).appendBytes(byteArrayOf(0));expectFailure{h.backup.restore(s,safe,"RESTAURAR")};assertEquals(before,h.fingerprint().digest);h.backup.discard(s)}}
    @Test fun PC07I24Metadata(){runBlocking{h.init();val(u,r)=h.export();val m=BackupVerificationMetadata(h.context).read()!!;assertEquals(r.id,m.id);assertEquals(r.digest,m.digest);assertTrue(m.verifiedAt>0);val text=File(h.context.noBackupFilesDir,"pc07-verified-backup").readText();assertFalse(text.contains(h.pass().concatToString()));assertFalse(text.contains(u.toString()));assertThrows(IllegalArgumentException::class.java){BackupVerificationMetadata(h.context).record(r.copy(verified=false))}}}

}
