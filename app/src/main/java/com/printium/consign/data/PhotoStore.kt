package com.printium.consign.data

import android.content.Context
import android.graphics.*
import android.net.Uri
import com.printium.consign.domain.*
import java.io.*
import java.nio.file.Files
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class PhotoStore(context: Context, private val db: ConsignDatabase) {
    private val app=context.applicationContext
    private val mutex=Mutex()
    private val root=File(app.filesDir,"catalog_photos")
    private fun directory(): File {
        if(!root.exists()) check(root.mkdirs())
        check(root.isDirectory && !Files.isSymbolicLink(root.toPath()) &&
            root.canonicalFile.parentFile==app.filesDir.canonicalFile)
        return root
    }
    private fun file(name:String): File {
        PhotoPolicy.safeName(name)
        val dir=directory(); val target=File(dir,name)
        require(target.canonicalFile.parentFile==dir.canonicalFile && !Files.isSymbolicLink(target.toPath()))
        return target
    }
    private fun bounded(input:InputStream): ByteArray {
        val out=ByteArrayOutputStream()
        val buffer=ByteArray(8192)
        while(true) {
            val n=input.read(buffer)
            if(n<0) break
            if(n==0) continue
            require(out.size().toLong()+n<=PhotoPolicy.MAX_INPUT)
            out.write(buffer,0,n)
        }
        PhotoPolicy.inputSize(out.size().toLong())
        return out.toByteArray()
    }
    internal fun encode(bytes:ByteArray,declared:String?):ByteArray {
        PhotoPolicy.inputSize(bytes.size.toLong()); PhotoPolicy.mime(declared)
        require(PhotoPolicy.signature(bytes)==declared)
        val bounds=BitmapFactory.Options().apply { inJustDecodeBounds=true }
        BitmapFactory.decodeByteArray(bytes,0,bytes.size,bounds)
        PhotoPolicy.dimensions(bounds.outWidth,bounds.outHeight)
        var sample=1
        while(maxOf(bounds.outWidth,bounds.outHeight)/sample>PhotoPolicy.FINAL_SIDE*2) sample*=2
        val decoded=requireNotNull(BitmapFactory.decodeByteArray(bytes,0,bytes.size,BitmapFactory.Options().apply { inSampleSize=sample }))
        var oriented:Bitmap?=null; var scaled:Bitmap?=null; var opaque:Bitmap?=null
        try {
            val orientation=if(declared=="image/jpeg") PhotoPolicy.jpegOrientation(bytes) else 1
            val matrix=Matrix()
            when(orientation) {
                2->matrix.setScale(-1f,1f)
                3->matrix.setRotate(180f)
                4->matrix.setScale(1f,-1f)
                5->{matrix.setRotate(90f);matrix.postScale(-1f,1f)}
                6->matrix.setRotate(90f)
                7->{matrix.setRotate(-90f);matrix.postScale(-1f,1f)}
                8->matrix.setRotate(-90f)
            }
            val rotated=Bitmap.createBitmap(decoded,0,0,decoded.width,decoded.height,matrix,true); oriented=rotated
            val ratio=minOf(1.0,PhotoPolicy.FINAL_SIDE.toDouble()/maxOf(rotated.width,rotated.height))
            val resized=Bitmap.createScaledBitmap(rotated,maxOf(1,(rotated.width*ratio).toInt()),maxOf(1,(rotated.height*ratio).toInt()),true); scaled=resized
            val output=Bitmap.createBitmap(resized.width,resized.height,Bitmap.Config.ARGB_8888); opaque=output
            Canvas(output).apply { drawColor(Color.WHITE);drawBitmap(resized,0f,0f,null) }
            val out=ByteArrayOutputStream()
            check(output.compress(Bitmap.CompressFormat.JPEG,85,out))
            return out.toByteArray().also { PhotoPolicy.outputSize(it.size.toLong()) }
        } finally { listOfNotNull(decoded,oriented,scaled,opaque).distinct().forEach { it.recycle() } }
    }
    private fun publish(bytes:ByteArray):Photo {
        PhotoPolicy.outputSize(bytes.size.toLong())
        val hash=PhotoPolicy.digest(bytes); val target=file(PhotoPolicy.filename(hash))
        if(target.exists()) {
            require(target.isFile && target.length()<=PhotoPolicy.MAX_OUTPUT && PhotoPolicy.digest(target.readBytes())==hash)
        } else {
            val tmp=File.createTempFile("stage-",".tmp",directory())
            try {
                FileOutputStream(tmp).use { it.write(bytes);it.fd.sync() }
                require(PhotoPolicy.digest(tmp.readBytes())==hash)
                check(tmp.renameTo(target));check(target.isFile)
                BackupStorage.syncDirectory(directory())
                BackupStorage.syncDirectory(app.filesDir.canonicalFile)
            } finally { tmp.delete() }
        }
        return Photo(UUID.nameUUIDFromBytes(hash.toByteArray(Charsets.UTF_8)).toString(),target.name,"image/jpeg",hash)
    }
    // All media-related writes and cleanup use the same mutex. Repository transaction
    // commits the reference only after a verified durable file exists.
    internal suspend fun <T> withSelected(uri:Uri?,write:suspend (Photo?)->T):T=mutex.withLock {
        val staged=if(uri==null) null else withContext(Dispatchers.IO) {
            PhotoPolicy.contentScheme(uri.scheme)
            val type=app.contentResolver.getType(uri)
            val bytes=requireNotNull(app.contentResolver.openInputStream(uri)).use(::bounded)
            publish(encode(bytes,type))
        }
        write(staged)
    }
    internal suspend fun <T> withSynthetic(bytes:ByteArray,mime:String,write:suspend (Photo)->T):T=mutex.withLock {
        write(withContext(Dispatchers.IO){publish(encode(bytes,mime))})
    }
    suspend fun verifiedBitmap(photo:Photo):Bitmap?=withContext(Dispatchers.IO) {
        try {
            val f=file(photo.relativePath)
            require(photo.relativePath==PhotoPolicy.filename(photo.sha256) && photo.mime=="image/jpeg")
            require(f.isFile && f.length() in 1..PhotoPolicy.MAX_OUTPUT.toLong())
            val bytes=f.readBytes(); require(PhotoPolicy.digest(bytes)==photo.sha256)
            BitmapFactory.decodeByteArray(bytes,0,bytes.size)
        } catch (_:IOException){null} catch (_:IllegalArgumentException){null} catch (_:IllegalStateException){null}
    }
    internal suspend fun <T> exclusive(action:suspend()->T):T=mutex.withLock{action()}
    internal fun original(photo:Photo):ByteArray{
        val f=file(photo.relativePath)
        BackupRules.photo(photo.relativePath,photo.sha256,photo.mime,f.length())
        require(f.isFile)
        val bytes=f.readBytes()
        require(PhotoPolicy.digest(bytes)==photo.sha256 && PhotoPolicy.signature(bytes)=="image/jpeg")
        val bounds=BitmapFactory.Options().apply{inJustDecodeBounds=true}
        BitmapFactory.decodeByteArray(bytes,0,bytes.size,bounds)
        require(bounds.outWidth in 1..PhotoPolicy.FINAL_SIDE&&bounds.outHeight in 1..PhotoPolicy.FINAL_SIDE)
        requireNotNull(BitmapFactory.decodeByteArray(bytes,0,bytes.size)).recycle()
        return bytes
    }
    internal fun publishOriginal(photo:Photo,source:File){
        BackupRules.photo(photo.relativePath,photo.sha256,photo.mime,source.length())
        val bytes=source.readBytes()
        require(PhotoPolicy.digest(bytes)==photo.sha256)
        val target=file(photo.relativePath)
        val dir=directory()
        // Ensure the catalog directory entry and every photo entry are durable
        // before any restored Room row may refer to these files.
        BackupStorage.syncDirectory(app.filesDir.canonicalFile)
        if(target.exists()){
            require(original(photo).contentEquals(bytes))
            val fd=android.system.Os.open(target.absolutePath,android.system.OsConstants.O_RDONLY or android.system.OsConstants.O_NOFOLLOW,0)
            try{android.system.Os.fsync(fd)}finally{android.system.Os.close(fd)}
            BackupStorage.syncDirectory(dir)
            return
        }
        val tmp=File.createTempFile("stage-",".tmp",dir)
        try{
            FileOutputStream(tmp).use{it.write(bytes);it.fd.sync()}
            check(tmp.renameTo(target))
            BackupStorage.syncDirectory(dir)
            require(original(photo).contentEquals(bytes))
        }finally{tmp.delete()}
    }
    suspend fun cleanup(now:Long=System.currentTimeMillis())=mutex.withLock {
        withContext(Dispatchers.IO) {
            val referenced=db.coreDao().photoPaths().toSet()
            directory().listFiles().orEmpty().forEach { f ->
                val recognized=f.name.matches(Regex("[a-f0-9]{64}\\.jpg|stage-[-A-Za-z0-9]+\\.tmp"))
                if(recognized && f.name !in referenced && f.isFile && !Files.isSymbolicLink(f.toPath())
                    && f.canonicalFile.parentFile==directory().canonicalFile && f.lastModified()<=now-86_400_000L) f.delete()
            }
        }
    }
}
