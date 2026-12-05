package com.printium.consign.domain

import org.junit.Test
import org.junit.Assert.*

class PhotoPolicyTest {
    @Test fun U17Content(){PhotoPolicy.contentScheme("content");assertThrows(IllegalArgumentException::class.java){PhotoPolicy.contentScheme("file")};assertThrows(IllegalArgumentException::class.java){PhotoPolicy.contentScheme("https")}}
    @Test fun U18Mime(){PhotoPolicy.mime("image/jpeg");PhotoPolicy.mime("image/png");PhotoPolicy.mime("image/webp");assertThrows(IllegalArgumentException::class.java){PhotoPolicy.mime("image/gif")}}
    @Test fun U19Signature(){assertEquals("image/jpeg",PhotoPolicy.signature(byteArrayOf(-1,-40,-1)));assertThrows(IllegalArgumentException::class.java){PhotoPolicy.signature("bad".toByteArray())}}
    @Test fun U20Input(){PhotoPolicy.inputSize(PhotoPolicy.MAX_INPUT.toLong());assertThrows(IllegalArgumentException::class.java){PhotoPolicy.inputSize(PhotoPolicy.MAX_INPUT+1L)}}
    @Test fun U21Dimensions(){PhotoPolicy.dimensions(4000,4000);assertThrows(IllegalArgumentException::class.java){PhotoPolicy.dimensions(8192,8192)};assertThrows(IllegalArgumentException::class.java){PhotoPolicy.dimensions(8193,1)}}
    @Test fun U22Path(){PhotoPolicy.safeName("a".repeat(64)+".jpg");listOf("../x.jpg","/tmp/a","a.jpg").forEach{assertThrows(IllegalArgumentException::class.java){PhotoPolicy.safeName(it)}}}
    @Test fun U23Hash(){val hash=PhotoPolicy.digest("abc".toByteArray());assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",hash);assertEquals(hash+".jpg",PhotoPolicy.filename(hash))}
    @Test fun U24Output(){PhotoPolicy.outputSize(1);PhotoPolicy.outputSize(PhotoPolicy.MAX_OUTPUT.toLong());assertThrows(IllegalArgumentException::class.java){PhotoPolicy.outputSize(PhotoPolicy.MAX_OUTPUT+1L)}}
}
