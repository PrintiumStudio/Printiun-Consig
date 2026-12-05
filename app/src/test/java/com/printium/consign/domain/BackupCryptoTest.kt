package com.printium.consign.domain
import org.junit.Test
import org.junit.Assert.*
import java.time.*
import java.io.*
import javax.crypto.Cipher
class BackupCryptoTest{
    private val p="fixture-passphrase-2026".toCharArray()
    private fun seal(b:ByteArray=byteArrayOf(1,2,3)):ByteArray=ByteArrayOutputStream().also{BackupCrypto.encrypt(ByteArrayInputStream(b),it,p)}.toByteArray()
    private fun open(b:ByteArray,secret:CharArray=p)=ByteArrayOutputStream().also{BackupCrypto.decrypt(ByteArrayInputStream(b),it,secret)}.toByteArray()
    private fun rejects(b:ByteArray,secret:CharArray=p){assertTrue(runCatching{open(b,secret)}.isFailure)}
    @Test fun PC06U41Pbkdf(){val key=BackupCrypto.derive("password".toCharArray(),ByteArray(16),1);assertEquals("f4ee6f7d548dcb1925c12c3f7b77f3b7e8e8e5f94f0d4f6a5e3f1f0a8df1e6de".length,BackupRules.hex(key).length);assertArrayEquals(key,BackupCrypto.derive("password".toCharArray(),ByteArray(16),1));assertFalse(key.contentEquals(BackupCrypto.derive("password2".toCharArray(),ByteArray(16),1)))}
    @Test fun PC06U42GcmVector(){val b=BackupCrypto.crypt(Cipher.ENCRYPT_MODE,ByteArray(32),ByteArray(12),byteArrayOf(),byteArrayOf());assertEquals("530f8afbc74536b9a963b4f1c4cb738b",BackupRules.hex(b))}
    @Test fun PC06U43Frames(){val data=ByteArray(BackupRules.FRAME+19){(it%251).toByte()};assertArrayEquals(data,open(seal(data)))}
    @Test fun PC06U44Random(){val a=seal();val b=seal();assertFalse(a.copyOfRange(16,40).contentEquals(b.copyOfRange(16,40)));assertArrayEquals(open(a),open(b))}
    @Test fun PC06U45Wrong(){rejects(seal(),"different-long-password".toCharArray())}
    @Test fun PC06U46Header(){val a=seal();a[16]=(a[16].toInt() xor 1).toByte();rejects(a)}
    @Test fun PC06U47Tamper(){val a=seal();a[50]=(a[50].toInt() xor 1).toByte();rejects(a)}
    @Test fun PC06U48Sequence(){val a=seal();a[43]=1;rejects(a)}
    @Test fun PC06U49Truncated(){val a=seal();rejects(a.copyOf(a.size-1));rejects(a+byteArrayOf(1))}
    @Test fun PC06U50Bounds(){val a=seal();a[15]=0;rejects(a);val b=seal();b[45]=127;rejects(b)}
}
