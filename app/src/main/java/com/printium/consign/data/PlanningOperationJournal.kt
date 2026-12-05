package com.printium.consign.data

import android.content.Context
import android.util.AtomicFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

data class PlanningIntent(val op:String,val kind:String,val target:String,val digest:String)
class PlanningOperationJournal(context:Context, private val maintenance:MaintenanceCoordinator=MaintenanceCoordinator()){
    private val directory=context.filesDir.canonicalFile
    private val path=File(directory,"planning-pending-v1")
    private val atomic=AtomicFile(path)
    private val mutex=Mutex()
    private fun validate(i:PlanningIntent){
        require(UUID.fromString(i.op).toString()==i.op && i.kind in setOf("REPLENISH","ROTATION","PRODUCTION") && i.target.matches(Regex("[A-Za-z0-9_-]{1,160}")) && i.digest.matches(Regex("[a-f0-9]{64}")))
    }
    private fun safe(){
        for(f in listOf(path,File(path.path+".bak"),File(path.path+".new"))){
            require(f.canonicalFile==f.absoluteFile && f.canonicalFile.parentFile==directory)
        }
    }
    private fun readInside():PlanningIntent?{
        safe()
        if(!path.exists()&&!File(path.path+".bak").exists())return null
        val raw=atomic.openRead().use{input->val b=ByteArray(1025);var n=0;while(n<b.size){val k=input.read(b,n,b.size-n);if(k<0)break;n+=k};require(n<=1024);String(b,0,n,Charsets.UTF_8)}
        val fields=raw.split('\n');require(fields.size==5&&fields[0]=="1")
        return PlanningIntent(fields[1],fields[2],fields[3],fields[4]).also(::validate)
    }
    suspend fun read()=withContext(Dispatchers.IO){mutex.withLock{readInside()}}
    suspend fun begin(kind:String,target:String,digest:String)=maintenance.write{withContext(Dispatchers.IO){mutex.withLock{
        val previous=readInside()
        if(previous!=null){require(previous.kind==kind&&previous.target==target&&previous.digest==digest);previous}
        else{
            val intent=PlanningIntent(UUID.randomUUID().toString(),kind,target,digest);validate(intent)
            val out=atomic.startWrite()
            try{out.write(listOf("1",intent.op,kind,target,digest).joinToString("\n").toByteArray());atomic.finishWrite(out)}catch(e:Exception){atomic.failWrite(out);throw e}
            intent
        }
    }}}
    suspend fun clear(op:String)=maintenance.write{withContext(Dispatchers.IO){mutex.withLock{
        val current=readInside()
        require(current==null||current.op==op)
        atomic.delete()
        require(readInside()==null)
    }}}
}
