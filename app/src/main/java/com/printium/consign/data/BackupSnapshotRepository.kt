package com.printium.consign.data
import androidx.room.withTransaction
import androidx.sqlite.db.SupportSQLiteDatabase
import com.printium.consign.domain.*
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class BackupSnapshotRepository(private val db:ConsignDatabase,private val photos:PhotoStore,private val storage:BackupStorage){
    companion object{
        internal fun photoRows(sql:SupportSQLiteDatabase):List<Photo> = sql.query("SELECT id,relativePath,mime,sha256 FROM photos ORDER BY relativePath").use{c->
            buildList{while(c.moveToNext()){require(size<BackupRules.MAX_PHOTOS);add(Photo(c.getString(0),c.getString(1),c.getString(2),c.getString(3)))}}
        }
    }
    internal fun tableEntries(sql:SupportSQLiteDatabase,dir:File):List<BackupEntry>{
        var total=0L;var count=0L
        return BackupTableCodec.tables.mapIndexed{index,t->
            val e=BackupTableCodec.write(sql,t,storage.safe(dir,"table-"+index))
            total=Math.addExact(total,e.bytes);count=Math.addExact(count,e.count);BackupRules.checkedBytes(total);BackupRules.checkedRows(count)
            storage.space(total);e
        }
    }
    internal fun entries(sql:SupportSQLiteDatabase,dir:File,copy:Boolean):BackupManifest{
        val tables=tableEntries(sql,dir)
        var total=tables.fold(0L){n,e->Math.addExact(n,e.bytes)}
        val ps=photoRows(sql).map{p->
            val b=photos.original(p)
            total=Math.addExact(total,b.size.toLong());BackupRules.checkedBytes(total);storage.space(total)
            if(copy)FileOutputStream(storage.safe(dir,p.relativePath)).use{it.write(b);it.fd.sync()}
            BackupEntry(p.relativePath,1,b.size.toLong(),p.sha256)
        }
        return BackupManifest(UUID.randomUUID().toString(),System.currentTimeMillis(),BackupRules.SCHEMA,tables,ps,BackupRules.manifestDigest(tables,ps)).also{BackupRules.manifest(it,BackupTableCodec.tables.map{t->t.name})}
    }
    internal suspend fun capture(dir:File,copy:Boolean=true)=db.withTransaction{entries(db.openHelper.writableDatabase,dir,copy)}
    internal suspend fun fingerprint():BackupManifest{
        val temp=storage.stage()
        try{return capture(temp,false)}finally{storage.cleanup(temp)}
    }
}
