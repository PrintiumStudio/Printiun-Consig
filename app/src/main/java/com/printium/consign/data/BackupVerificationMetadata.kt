package com.printium.consign.data
import android.content.Context
import android.util.AtomicFile
import com.printium.consign.domain.*
import java.io.File
class BackupVerificationMetadata(context:Context){
    private val atomic=AtomicFile(File(context.noBackupFilesDir,"pc07-verified-backup"))
    @Synchronized fun read():VerifiedBackup?=try{
        val raw=atomic.openRead().use{val b=ByteArray(512);var n=0;while(n<b.size){val k=it.read(b,n,b.size-n);if(k<0)break;require(k>0);n+=k};require(n<b.size);String(b,0,n,Charsets.UTF_8)}
        val f=raw.split('\n');require(f.size==3);BackupRules.id(f[0]);BackupRules.checkHash(f[1]);VerifiedBackup(f[0],f[1],f[2].toLong().also{require(it>=0)})
    }catch(_:Exception){null}
    @Synchronized fun record(r:BackupReceipt,at:Long=System.currentTimeMillis()){
        require(r.verified&&at>=0);BackupRules.id(r.id);BackupRules.checkHash(r.digest)
        val out=atomic.startWrite()
        try{out.write(listOf(r.id,r.digest,at.toString()).joinToString("\n").toByteArray(Charsets.UTF_8));atomic.finishWrite(out)}catch(e:Exception){atomic.failWrite(out);throw e}
    }
}
