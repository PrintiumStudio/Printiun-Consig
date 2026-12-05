package com.printium.consign.data
import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.printium.consign.domain.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.*
import java.util.UUID

data class StagedRestore internal constructor(internal val dir:File,internal val manifest:BackupManifest,val review:RestoreReview,internal val source:Uri)
data class SafetyBackup internal constructor(internal val uri:Uri,val digest:String,val cipherHash:String,val bytes:Long,val receipt:BackupReceipt)

class BackupRepository(private val context:Context,private val db:ConsignDatabase,private val photos:PhotoStore,
    private val finance:FinanceOperationJournal,private val planning:PlanningOperationJournal,
    private val gate:MaintenanceCoordinator=MaintenanceCoordinator.forDatabase(db),private val transport:BackupTransport=SafBackupTransport(context)){
    internal var checkpoint:(String)->Unit={}
    private val storage=BackupStorage(context,transport)
    private val snapshots=BackupSnapshotRepository(db,photos,storage)
    private val validator=RestoreValidator(context,storage)
    private val journal=RestoreRecoveryJournal(context)
    private val metadata=BackupVerificationMetadata(context)
    fun lastVerified()=metadata.read()
    private suspend fun journals(){require(finance.read()==null&&planning.read()==null){"Resolve pending finance/planning intent"}}
    private suspend fun <T> lease(recovery:Boolean=false,block:suspend()->T):T=photos.exclusive{gate.exclusive(recovery){block()}}
    private suspend fun capture(dir:File):BackupManifest=lease{
        journals()
        db.withTransaction{validator.check(db.openHelper.writableDatabase);validator.finance(db)}
        snapshots.capture(dir)
    }
    private fun encrypt(dir:File,m:BackupManifest,p:CharArray):File{
        val payload=storage.safe(dir,"payload");val encrypted=storage.safe(dir,"backup.pcbackup")
        BackupArchive.write(dir,m,payload);storage.space(Math.multiplyExact(payload.length(),2))
        payload.inputStream().use{input->FileOutputStream(encrypted).use{out->BackupCrypto.encrypt(input,out,p);out.fd.sync()}}
        val proof=storage.safe(dir,"proof")
        encrypted.inputStream().use{input->FileOutputStream(proof).use{out->BackupCrypto.decrypt(input,out,p);out.fd.sync()}}
        require(BackupRules.digestFile(payload)==BackupRules.digestFile(proof));check(proof.delete());check(payload.delete())
        return encrypted
    }
    private suspend fun exportInternal(uri:Uri,password:CharArray):SafetyBackup=withContext(Dispatchers.IO){
        val stage=storage.stage()
        try{
            BackupRules.password(password);val m=capture(stage);val file=encrypt(stage,m,password)
            val verified=storage.upload(file,uri);val receipt=BackupReceipt(m.id,m.digest,file.length(),verified)
            if(verified)metadata.record(receipt)
            SafetyBackup(uri,m.digest,BackupRules.digestFile(file),file.length(),receipt)
        }finally{password.fill('\u0000');storage.cleanup(stage)}
    }
    suspend fun export(uri:Uri,password:CharArray)=exportInternal(uri,password).receipt
    suspend fun safety(staged:StagedRestore,uri:Uri,password:CharArray):SafetyBackup=withContext(Dispatchers.IO){
        require(storage.distinct(staged.source,uri))
        require(storage.verifyCopy(storage.safe(staged.dir,"incoming"),staged.source))
        exportInternal(uri,password).also{require(storage.verifyCopy(storage.safe(staged.dir,"incoming"),staged.source));require(it.receipt.verified&&it.digest==staged.review.currentDigest){"Current data changed or safety copy not verified"}}
    }
    private suspend fun unpack(uri:Uri,password:CharArray,dir:File):BackupManifest{
        val cipher=storage.safe(dir,"incoming");val plain=storage.safe(dir,"payload")
        storage.download(uri,cipher);storage.space(Math.multiplyExact(cipher.length(),4))
        cipher.inputStream().use{input->FileOutputStream(plain).use{out->BackupCrypto.decrypt(input,out,password);out.fd.sync()}}
        val m=BackupArchive.unpack(plain,dir);check(plain.delete());validator.validate(dir,m)
        return m
    }
    suspend fun inspect(uri:Uri,password:CharArray):StagedRestore=withContext(Dispatchers.IO){
        val dir=storage.stage()
        try{
            val m=unpack(uri,password,dir)
            val before=storage.stage()
            try{
                val current=lease{journals();snapshots.capture(before,false)}
                val differences=BackupTableCodec.tables.mapIndexed{i,t->t.name to RestoreComparison.table(t,storage.safe(before,"table-"+i),storage.safe(dir,"table-"+i))}.toMap()+("JPEG" to RestoreComparison.photos(current.photos,m.photos))
                StagedRestore(dir,m,RestoreReview(m.id,m.createdAt,current.digest,m.digest,current.tables.associate{it.name to it.count},m.tables.associate{it.name to it.count},current.photos.size,m.photos.size,differences),uri)
            }finally{storage.cleanup(before)}
        }catch(e:Exception){storage.cleanup(dir);throw e}finally{password.fill('\u0000')}
    }
    suspend fun verify(uri:Uri,password:CharArray):BackupReceipt=withContext(Dispatchers.IO){
        val dir=storage.stage()
        try{val m=unpack(uri,password,dir);BackupReceipt(m.id,m.digest,storage.safe(dir,"incoming").length(),true).also{metadata.record(it)}}finally{password.fill('\u0000');storage.cleanup(dir)}
    }
    suspend fun discard(s:StagedRestore)=withContext(Dispatchers.IO){storage.cleanup(s.dir)}
    private fun verifySafety(s:SafetyBackup){
        require(s.receipt.verified&&s.uri.scheme=="content")
        val hash=java.security.MessageDigest.getInstance("SHA-256");var n=0L
        transport.input(s.uri).use{input->
            val b=ByteArray(65536);while(true){val k=input.read(b);if(k<0)break;require(k>0);n=Math.addExact(n,k.toLong());BackupRules.checkedBytes(n);hash.update(b,0,k)}
        }
        require(n==s.bytes&&BackupRules.hex(hash.digest())==s.cipherHash)
    }
    suspend fun restore(s:StagedRestore,safety:SafetyBackup,confirmation:String)=withContext(Dispatchers.IO){
        require(confirmation=="RESTAURAR"&&safety.uri!=s.source&&safety.digest==s.review.currentDigest)
        require(storage.distinct(s.source,safety.uri)&&storage.verifyCopy(storage.safe(s.dir,"incoming"),s.source))
        verifySafety(safety);validator.validate(s.dir,s.manifest)
        lease{
            journals();require(journal.read()==null)
            val current=snapshots.fingerprint();require(current.digest==safety.digest&&current.digest==s.review.currentDigest)
            require(s.manifest.digest==s.review.incomingDigest)
            val marker=RestoreMarker(UUID.randomUUID().toString(),current.digest,s.manifest.digest)
            gate.blockForRecovery()
            journal.prepare(marker)
            try{
                checkpoint("PREPARED")
                // Read photo metadata from validated table via temporary Room; paths are SHA-addressed and IDs live in DB.
                for(e in s.manifest.photos){
                    val f=storage.safe(s.dir,e.name)
                    photos.publishOriginal(Photo("unused",e.name,"image/jpeg",e.hash),f)
                }
                checkpoint("PHOTOS_PUBLISHED")
                db.withTransaction{
                    val sql=db.openHelper.writableDatabase
                    BackupTableCodec.import(sql,s.dir,s.manifest,true,checkpoint)
                    validator.check(sql);validator.finance(db)
                    val proof=storage.stage()
                    try{require(snapshots.entries(sql,proof,false).digest==marker.after)}finally{storage.cleanup(proof)}
                    checkpoint("BEFORE_COMMIT")
                }
                checkpoint("AFTER_COMMIT")
                require(snapshots.fingerprint().digest==marker.after)
                journal.clear();gate.recovered()
            }catch(e:Exception){
                // Never resubmit or overwrite on an uncertain commit. Startup reconciles the marker.
                throw e
            }
        }
        storage.cleanup(s.dir)
        true
    }
    /** Called before constructing application view models. Never performs a second restore. */
    suspend fun startup():Boolean=withContext(Dispatchers.IO){
        gate.blockForRecovery()
        try{
            lease(true){
                val marker=journal.read()
                if(marker!=null){
                    val actual=snapshots.fingerprint().digest
                    require(RecoveryRules.state(marker,actual,true)!="BLOCKED"){"Uncertain restore; preserve current database"}
                    journal.clear()
                }
                context.databaseList().filter{it.matches(Regex("pc06-scratch-[a-f0-9-]{36}[.]db"))}.forEach{context.deleteDatabase(it)}
                storage.cleanupAll()
                gate.recovered()
            }
            true
        }catch(_:Exception){false}
    }
}
