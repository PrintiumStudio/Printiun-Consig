package com.printium.consign.data
import com.printium.consign.domain.*
import java.io.*

/** Encrypted payload: version, schema/app id, manifest, then exact table and photo bytes. */
object BackupArchive{
    private val names=BackupTableCodec.tables.map{it.name}
    private fun entry(o:DataOutputStream,e:BackupEntry){BackupRules.text(o,e.name);o.writeLong(e.count);o.writeLong(e.bytes);BackupRules.text(o,e.hash)}
    private fun entry(i:DataInputStream)=BackupEntry(BackupRules.text(i),i.readLong(),i.readLong(),BackupRules.text(i))
    fun write(dir:File,m:BackupManifest,payload:File){
        BackupRules.manifest(m,names)
        FileOutputStream(payload).use{raw->
            val o=DataOutputStream(BufferedOutputStream(raw))
            o.writeInt(1);BackupRules.text(o,"com.printium.consign");o.writeInt(3);BackupRules.text(o,m.schemaHash)
            BackupRules.text(o,m.id);o.writeLong(m.createdAt);BackupRules.text(o,m.digest)
            o.writeInt(m.tables.size);m.tables.forEach{entry(o,it)}
            o.writeInt(m.photos.size);m.photos.forEach{entry(o,it)}
            for((e,f) in m.tables.mapIndexed{index,e->e to File(dir,"table-"+index)}+m.photos.map{it to File(dir,it.name)}){
                require(f.isFile&&f.length()==e.bytes&&BackupRules.digestFile(f)==e.hash);f.inputStream().use{it.copyTo(o)}
                o.flush();BackupRules.checkedBytes(payload.length())
            }
            o.flush();raw.fd.sync()
        }
    }
    fun unpack(payload:File,dir:File):BackupManifest{
        BackupRules.checkedBytes(payload.length())
        DataInputStream(BufferedInputStream(payload.inputStream())).use{i->
            require(i.readInt()==1&&BackupRules.text(i)=="com.printium.consign"&&i.readInt()==3)
            val schema=BackupRules.text(i);val id=BackupRules.text(i);val at=i.readLong();val digest=BackupRules.text(i)
            val n=i.readInt();require(n==14);val tables=List(n){entry(i)}
            val pn=i.readInt();require(pn in 0..BackupRules.MAX_PHOTOS);val photos=List(pn){entry(i)}
            val m=BackupManifest(id,at,schema,tables,photos,digest);BackupRules.manifest(m,names)
            val buf=ByteArray(65536)
            for((e,f) in tables.mapIndexed{index,e->e to File(dir,"table-"+index)}+photos.map{it to File(dir,it.name)}){
                require(f.canonicalFile.parentFile==dir.canonicalFile&&!f.exists())
                FileOutputStream(f).use{out->var left=e.bytes;while(left>0){val k=minOf(left,buf.size.toLong()).toInt();i.readFully(buf,0,k);out.write(buf,0,k);left-=k};out.fd.sync()}
                require(BackupRules.digestFile(f)==e.hash)
            }
            require(i.read()==-1);return m
        }
    }
}
