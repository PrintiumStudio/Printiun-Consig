package com.printium.consign.domain
import org.junit.Test
import org.junit.Assert.*
import java.time.*
import java.io.*
import javax.crypto.Cipher
import com.printium.consign.data.BackupTableCodec
class BackupRulesTest{
    private val names=BackupTableCodec.tables.map{it.name}
    private val hash="0".repeat(64)
    private fun manifest(t:List<BackupEntry> = names.map{BackupEntry(it,0,8,hash)},p:List<BackupEntry> = emptyList())=BackupManifest("00000000-0000-0000-0000-000000000001",0,BackupRules.SCHEMA,t,p,BackupRules.manifestDigest(t,p))
    @Test fun PC06U31Schema(){assertEquals(14,names.size);assertEquals(14,names.distinct().size);assertEquals(listOf("locationId","productId"),BackupTableCodec.tables.single{it.name=="stock_balances"}.primaryKey)}
    @Test fun PC06U32Typed(){val p=BackupTableCodec.tables.single{it.name=="products"};assertTrue(p.columns.single{it.name=="costCents"}.nullable);assertTrue(p.columns.single{it.name=="costCents"}.integer);assertFalse(p.columns.single{it.name=="name"}.nullable)}
    @Test fun PC06U33Digest(){val m=manifest();BackupRules.manifest(m,names);assertEquals(m.digest,manifest().digest);assertNotEquals(m.digest,manifest(m.tables.reversed()).digest)}
    @Test fun PC06U34Photo(){BackupRules.photo(hash+".jpg",hash,"image/jpeg",1);assertThrows(IllegalArgumentException::class.java){BackupRules.photo("../"+hash+".jpg",hash,"image/jpeg",1)}}
    @Test fun PC06U35Limit(){assertThrows(IllegalArgumentException::class.java){BackupRules.checkedBytes(BackupRules.MAX_BYTES+1)};assertThrows(IllegalArgumentException::class.java){BackupRules.checkedRows(500001)}}
    @Test fun PC06U36Version(){assertThrows(IllegalArgumentException::class.java){BackupRules.manifest(manifest().copy(schemaHash=hash),names)}}
    @Test fun PC06U37Duplicate(){val t=manifest().tables;assertThrows(IllegalArgumentException::class.java){BackupRules.manifest(manifest(t.dropLast(1)+t.first()),names)}}
    @Test fun PC06U38Cell(){val b=ByteArrayOutputStream();DataOutputStream(b).use{BackupRules.text(it,"José 🧰")};assertEquals("José 🧰",BackupRules.text(DataInputStream(ByteArrayInputStream(b.toByteArray()))));assertThrows(IllegalArgumentException::class.java){BackupRules.text(DataOutputStream(ByteArrayOutputStream()),"x".repeat(65537))}}
    @Test fun PC06U39Photos(){val p=BackupEntry(hash+".jpg",1,10,hash);assertThrows(IllegalArgumentException::class.java){BackupRules.manifest(manifest(p=listOf(p,p)),names)};BackupRules.manifest(manifest(p=listOf(p)),names)}
    @Test fun PC06U40Password(){BackupRules.password("Senha longa ç 123".toCharArray());assertThrows(IllegalArgumentException::class.java){BackupRules.password("short".toCharArray())};assertThrows(IllegalArgumentException::class.java){BackupRules.password(CharArray(129){'x'})};assertThrows(IllegalArgumentException::class.java){BackupRules.password(CharArray(12){'\uD800'})}}
}
