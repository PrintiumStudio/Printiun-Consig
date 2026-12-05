package com.printium.consign.data
import android.content.Context
import android.util.AtomicFile
import com.printium.consign.domain.*
import java.io.File
import java.nio.file.Files

class RestoreRecoveryJournal(context:Context){
    private val root=context.noBackupFilesDir.canonicalFile
    private val path=File(root,"pc06-restore-v1")
    private val atomic=AtomicFile(path)
    private fun safe(){for(f in listOf(path,File(path.path+".bak"),File(path.path+".new"))){require(f.canonicalFile.parentFile==root&&!Files.isSymbolicLink(f.toPath()))}}
    fun read():RestoreMarker?{
        safe()
        if(!path.exists()&&!File(path.path+".bak").exists())return null
        val raw=atomic.openRead().use{val b=ByteArray(1025);var n=0;while(n<b.size){val k=it.read(b,n,b.size-n);if(k<0)break;require(k>0);n+=k};require(n<=1024);String(b,0,n,Charsets.UTF_8)}
        val f=raw.split('\n');require(f.size==4&&f[0]=="1");BackupRules.id(f[1]);BackupRules.checkHash(f[2]);BackupRules.checkHash(f[3])
        return RestoreMarker(f[1],f[2],f[3])
    }
    fun prepare(m:RestoreMarker){
        safe();require(read()==null);BackupRules.id(m.id);BackupRules.checkHash(m.before);BackupRules.checkHash(m.after)
        val out=atomic.startWrite()
        try{out.write(listOf("1",m.id,m.before,m.after).joinToString("\n").toByteArray());atomic.finishWrite(out)}catch(e:Exception){atomic.failWrite(out);throw e}
        BackupStorage.syncDirectory(root)
    }
    fun clear(){safe();atomic.delete();BackupStorage.syncDirectory(root);require(read()==null)}
}
