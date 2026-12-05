package com.printium.consign.domain
import java.io.*
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** PCBACKUP v1: 8-byte magic, int version, int KDF iterations, 16-byte salt, 8-byte nonce prefix.
 * Each frame: int sequence, byte type (0 data/1 final), int plaintext size, ciphertext+16 byte tag.
 * Header+frame header authenticated as AAD. FINAL = int count, long length, SHA256 plaintext (44 bytes).
 * Never accept unauthenticated plaintext as a complete archive; callers use private staging only.
 */
object BackupCrypto{
    private val magic="PCBACK01".toByteArray(Charsets.US_ASCII)
    const val HEADER=40
    private const val FINAL=44
    internal fun derive(password:CharArray,salt:ByteArray,iterations:Int=BackupRules.ITERATIONS):ByteArray{
        require(salt.size==16&&iterations>0)
        val spec=PBEKeySpec(password,salt,iterations,256)
        return try{SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded}finally{spec.clearPassword()}
    }
    internal fun crypt(mode:Int,key:ByteArray,nonce:ByteArray,aad:ByteArray,data:ByteArray):ByteArray{
        require(key.size==32&&nonce.size==12)
        return Cipher.getInstance("AES/GCM/NoPadding").run{init(mode,SecretKeySpec(key,"AES"),GCMParameterSpec(128,nonce));updateAAD(aad);doFinal(data)}
    }
    private fun nonce(prefix:ByteArray,index:Int)=ByteBuffer.allocate(12).put(prefix).putInt(index).array()
    private fun frame(index:Int,type:Int,size:Int)=ByteBuffer.allocate(9).putInt(index).put(type.toByte()).putInt(size).array()
    fun encrypt(input:InputStream,output:OutputStream,password:CharArray){
        BackupRules.password(password)
        val random=SecureRandom();val salt=ByteArray(16).also(random::nextBytes);val prefix=ByteArray(8).also(random::nextBytes)
        val header=ByteBuffer.allocate(HEADER).put(magic).putInt(1).putInt(BackupRules.ITERATIONS).put(salt).put(prefix).array()
        val key=derive(password,salt);val b=ByteArray(BackupRules.FRAME);val hash=MessageDigest.getInstance("SHA-256")
        var index=0;var total=0L;var written=HEADER.toLong()
        try{
            output.write(header)
            while(true){
                var n=0
                while(n<b.size){val k=input.read(b,n,b.size-n);if(k<0)break;if(k==0)throw IOException("No progress");n+=k}
                if(n==0)break
                total=Math.addExact(total,n.toLong());BackupRules.checkedBytes(total)
                val f=frame(index,0,n);val plain=b.copyOf(n)
                try{val encrypted=crypt(Cipher.ENCRYPT_MODE,key,nonce(prefix,index),header+f,plain);written=Math.addExact(written,9L+encrypted.size);BackupRules.checkedBytes(written+69);output.write(f);output.write(encrypted);hash.update(plain)}finally{plain.fill(0)}
                index=Math.addExact(index,1)
            }
            val f=frame(index,1,FINAL);val end=ByteBuffer.allocate(FINAL).putInt(index).putLong(total).put(hash.digest()).array()
            output.write(f);output.write(crypt(Cipher.ENCRYPT_MODE,key,nonce(prefix,index),header+f,end));output.flush()
        }finally{key.fill(0);b.fill(0)}
    }
    fun decrypt(input:InputStream,output:OutputStream,password:CharArray){
        BackupRules.password(password)
        val d=DataInputStream(input);val header=ByteArray(HEADER);d.readFully(header)
        val h=ByteBuffer.wrap(header);val m=ByteArray(8).also{h.get(it)}
        require(m.contentEquals(magic)&&h.int==1&&h.int==BackupRules.ITERATIONS)
        val salt=ByteArray(16).also{h.get(it)};val prefix=ByteArray(8).also{h.get(it)}
        val key=derive(password,salt);val hash=MessageDigest.getInstance("SHA-256")
        var index=0;var total=0L;var consumed=HEADER.toLong()
        try{
            while(true){
                val f=ByteArray(9);d.readFully(f);val hdr=ByteBuffer.wrap(f)
                require(hdr.int==index&&index>=0)
                val type=hdr.get().toInt();val size=hdr.int
                require((type==0&&size in 1..BackupRules.FRAME)||(type==1&&size==FINAL))
                consumed=Math.addExact(consumed,9L+size+16);BackupRules.checkedBytes(consumed)
                val ciphertext=ByteArray(size+16);d.readFully(ciphertext)
                val plain=crypt(Cipher.DECRYPT_MODE,key,nonce(prefix,index),header+f,ciphertext)
                try{
                    if(type==1){
                        val end=ByteBuffer.wrap(plain);require(end.int==index&&end.long==total)
                        val expected=ByteArray(32).also{end.get(it)}
                        require(MessageDigest.isEqual(expected,hash.digest())&&d.read()==-1);output.flush();return
                    }
                    total=Math.addExact(total,size.toLong());BackupRules.checkedBytes(total)
                    hash.update(plain);output.write(plain);index=Math.addExact(index,1)
                }finally{plain.fill(0)}
            }
        }finally{key.fill(0)}
    }
}
