package com.printium.consign.data
import android.content.Context
import android.net.Uri
import android.system.Os
import android.system.OsConstants
import com.printium.consign.domain.*
import java.io.*
import java.nio.file.Files
import java.util.UUID

interface BackupTransport{
    fun input(uri:Uri):InputStream
    fun output(uri:Uri):OutputStream
    // Non-SAF injected fixture transports use logical identities; production proves inode identity.
    fun identity(uri:Uri):String?=uri.normalizeScheme().toString()
}
class SafBackupTransport(private val context:Context):BackupTransport{
    override fun input(uri:Uri)=requireNotNull(context.contentResolver.openInputStream(uri))
    override fun output(uri:Uri)=requireNotNull(context.contentResolver.openOutputStream(uri,"w"))
    override fun identity(uri:Uri):String?=try{
        require(uri.scheme=="content"&&android.provider.DocumentsContract.isDocumentUri(context,uri))
        requireNotNull(context.contentResolver.openFileDescriptor(uri,"r")).use{fd->
            val st=Os.fstat(fd.fileDescriptor)
            require(OsConstants.S_ISREG(st.st_mode)&&st.st_ino>0)
            "${st.st_dev}:${st.st_ino}"
        }
    }catch(_:Exception){null}

}
class BackupStorage(context:Context,private val transport:BackupTransport=SafBackupTransport(context)){
    private val app=context.applicationContext
    private val root=File(app.noBackupFilesDir,"pc06-stage")
    fun root():File{
        if(!root.exists())check(root.mkdirs())
        require(root.isDirectory&&!Files.isSymbolicLink(root.toPath())&&root.canonicalFile.parentFile==app.noBackupFilesDir.canonicalFile)
        return root
    }
    fun space(bytes:Long){require(bytes>=0);require(root().usableSpace>=Math.addExact(bytes,64L*1024*1024)){"Insufficient private storage"}}
    fun stage():File{space(0);return File(root(),UUID.randomUUID().toString()).also{check(it.mkdir());require(it.canonicalFile.parentFile==root().canonicalFile)}}
    fun safe(dir:File,name:String):File{
        require(name.matches(Regex("[A-Za-z0-9_.-]{1,160}"))&&name!="."&&name!="..")
        require(dir.canonicalFile.parentFile==root().canonicalFile&&!Files.isSymbolicLink(dir.toPath()))
        return File(dir,name).also{require(it.canonicalFile.parentFile==dir.canonicalFile&&!Files.isSymbolicLink(it.toPath()))}
    }
    fun cleanup(dir:File){
        require(dir.canonicalFile.parentFile==root().canonicalFile&&!Files.isSymbolicLink(dir.toPath()))
        dir.listFiles().orEmpty().forEach{require(it.canonicalFile.parentFile==dir.canonicalFile&&!Files.isSymbolicLink(it.toPath())&&it.isFile);check(it.delete())}
        check(dir.delete())
    }
    fun cleanupAll(){root().listFiles().orEmpty().forEach{dir->BackupRules.id(dir.name);cleanup(dir)}}
    fun copy(input:InputStream,out:OutputStream,limit:Long=BackupRules.MAX_BYTES):Long{
        val b=ByteArray(65536);var total=0L
        while(true){val n=input.read(b);if(n<0)break;if(n==0)throw IOException("No progress");total=Math.addExact(total,n.toLong());require(total<=limit);out.write(b,0,n)}
        out.flush();return total
    }
    fun distinct(source:Uri,target:Uri):Boolean{
        if(source.normalizeScheme()==target.normalizeScheme())return false
        if(transport is SafBackupTransport&&source.authority==target.authority){
            val a=runCatching{android.provider.DocumentsContract.getDocumentId(source)}.getOrNull()
            val b=runCatching{android.provider.DocumentsContract.getDocumentId(target)}.getOrNull()
            if(a==null||b==null||a==b)return false
        }
        return RecoveryRules.distinct(transport.identity(source),transport.identity(target))
    }
    fun download(uri:Uri,file:File){
        require(uri.scheme=="content");require(!file.exists())
        FileOutputStream(file).use{out->transport.input(uri).use{copy(it,out)};out.fd.sync()}
    }
    fun upload(file:File,uri:Uri):Boolean{
        require(uri.scheme=="content"&&file.isFile);BackupRules.checkedBytes(file.length())
        transport.output(uri).use{out->file.inputStream().use{copy(it,out)}}
        return verifyCopy(file,uri)
    }
    fun verifyCopy(file:File,uri:Uri):Boolean{
        require(uri.scheme=="content")
        return try{
            val hash=java.security.MessageDigest.getInstance("SHA-256")
            val n=transport.input(uri).use{input->
                copy(input,object:OutputStream(){override fun write(b:Int){hash.update(b.toByte())};override fun write(b:ByteArray,off:Int,len:Int){hash.update(b,off,len)}})
            }
            n==file.length()&&BackupRules.hex(hash.digest())==BackupRules.digestFile(file)
        }catch(_:Exception){false}
    }
    companion object{
        fun syncDirectory(dir:File){
            // Android can expose app-private directories through equivalent ancestor paths
            // (/data/data and /data/user/0). Callers validate their private parent.
            // Reject a symlink at the directory itself and verify the opened inode.
            val original=Os.lstat(dir.absolutePath)
            require(OsConstants.S_ISDIR(original.st_mode)&&!Files.isSymbolicLink(dir.toPath()))
            val resolved=dir.canonicalFile
            require(resolved.isDirectory&&!Files.isSymbolicLink(resolved.toPath()))
            val fd=Os.open(resolved.absolutePath,OsConstants.O_RDONLY or OsConstants.O_NOFOLLOW,0)
            try{
                val opened=Os.fstat(fd)
                require(OsConstants.S_ISDIR(opened.st_mode)&&opened.st_dev==original.st_dev&&opened.st_ino==original.st_ino)
                Os.fsync(fd)
            }finally{Os.close(fd)}
        }
    }
}
