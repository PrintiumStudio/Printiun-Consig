package com.printium.consign.domain
import java.io.*
import java.security.MessageDigest
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.util.Locale
import java.util.UUID

object BackupRules {
    const val SCHEMA="187e55aeaf0b90e2db3485fabcec906167c9e8eb2ba20468fde24117224d0080"
    const val MAX_BYTES=512L*1024*1024
    const val MAX_ROWS=500000L
    const val MAX_TABLE_ROWS=100000L
    const val MAX_PHOTOS=5000
    const val MAX_CELL=65536
    const val FRAME=1024*1024
    const val ITERATIONS=600000
    fun password(p:CharArray){
        require(p.size in 12..128)
        var i=0
        while(i<p.size){if(Character.isHighSurrogate(p[i])){require(i+1<p.size&&Character.isLowSurrogate(p[i+1]));i+=2}else{require(!Character.isLowSurrogate(p[i]));i++}}
    }
    fun hash(bytes:ByteArray)=hex(MessageDigest.getInstance("SHA-256").digest(bytes))
    fun hex(b:ByteArray)=b.joinToString(""){"%02x".format(Locale.ROOT,it.toInt() and 255)}
    fun digestFile(file:File):String=file.inputStream().use{input->val d=MessageDigest.getInstance("SHA-256");val b=ByteArray(65536);while(true){val n=input.read(b);if(n<0)break;d.update(b,0,n)};hex(d.digest())}
    fun checkHash(s:String){require(s.matches(Regex("[a-f0-9]{64}")))}
    fun id(s:String){require(UUID.fromString(s).toString()==s)}
    fun checkedBytes(n:Long){require(n in 0..MAX_BYTES)}
    fun checkedRows(n:Long){require(n in 0..MAX_ROWS)}
    fun text(out:DataOutputStream,s:String){val bytes=s.toByteArray(Charsets.UTF_8);require(bytes.size<=MAX_CELL);require(decode(bytes)==s);out.writeInt(bytes.size);out.write(bytes)}
    fun text(input:DataInputStream):String{val n=input.readInt();require(n in 0..MAX_CELL);return decode(ByteArray(n).also{input.readFully(it)})}
    fun decode(b:ByteArray)=Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(b)).toString()
    fun photo(name:String,hash:String,mime:String,size:Long){checkHash(hash);require(name==PhotoPolicy.filename(hash)&&mime=="image/jpeg");PhotoPolicy.outputSize(size)}
    fun manifestDigest(tables:List<BackupEntry>,photos:List<BackupEntry>):String{
        val b=ByteArrayOutputStream()
        DataOutputStream(b).use{out->
            for(group in listOf(tables,photos)){out.writeInt(group.size);for(e in group){text(out,e.name);out.writeLong(e.count);out.writeLong(e.bytes);checkHash(e.hash);text(out,e.hash)}}
        }
        return hash(b.toByteArray())
    }
    fun manifest(m:BackupManifest,names:List<String>){
        id(m.id);require(m.createdAt>=0&&m.schemaHash==SCHEMA)
        require(m.tables.map{it.name}==names&&names.size==14&&names.distinct().size==14)
        require(m.photos.size<=MAX_PHOTOS&&m.photos.map{it.name}==m.photos.map{it.name}.distinct().sorted())
        var rows=0L;var bytes=0L
        for(t in m.tables){require(t.count in 0..MAX_TABLE_ROWS);rows=Math.addExact(rows,t.count);checkedRows(rows);checkedBytes(t.bytes);bytes=Math.addExact(bytes,t.bytes);checkHash(t.hash)}
        for(p in m.photos){require(p.count==1L);photo(p.name,p.hash,"image/jpeg",p.bytes);bytes=Math.addExact(bytes,p.bytes)}
        checkedBytes(bytes);require(m.digest==manifestDigest(m.tables,m.photos))
    }
}
