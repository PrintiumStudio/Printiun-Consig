package com.printium.consign.domain

import org.junit.Test
import org.junit.Assert.*

class PhotoPolicyTest {
    @Test fun U17Content(){PhotoPolicy.contentScheme("content");assertThrows(IllegalArgumentException::class.java){PhotoPolicy.contentScheme("file")};assertThrows(IllegalArgumentException::class.java){PhotoPolicy.contentScheme("https")}}
    @Test fun U18Mime(){PhotoPolicy.mime("image/jpeg");PhotoPolicy.mime("image/png");PhotoPolicy.mime("image/webp");assertThrows(IllegalArgumentException::class.java){PhotoPolicy.mime("image/gif")}}
    @Test fun U19Signature(){
        assertEquals("image/jpeg",PhotoPolicy.signature(byteArrayOf(-1,-40,-1)))
        assertThrows(IllegalArgumentException::class.java){PhotoPolicy.signature("bad".toByteArray())}
        // Minimal JPEG marker stream, no pixel decode needed for this bounded parser.
        fun exif(order:java.nio.ByteOrder,orientation:Int):ByteArray {
            val t=java.nio.ByteBuffer.allocate(26).order(order)
            if(order==java.nio.ByteOrder.LITTLE_ENDIAN)t.put(73.toByte()).put(73.toByte())else t.put(77.toByte()).put(77.toByte())
            t.putShort(42.toShort()).putInt(8).putShort(1.toShort())
            t.putShort(0x0112.toShort()).putShort(3.toShort()).putInt(1).putShort(orientation.toShort()).putShort(0.toShort()).putInt(0)
            val payload=byteArrayOf(69,120,105,102,0,0)+t.array()
            return byteArrayOf(-1,-40,-1,-31,0,(payload.size+2).toByte())+payload+byteArrayOf(-1,-39)
        }
        assertEquals(1,PhotoPolicy.jpegOrientation(byteArrayOf(-1,-40,-1,-39)))
        assertEquals(6,PhotoPolicy.jpegOrientation(exif(java.nio.ByteOrder.LITTLE_ENDIAN,6)))
        assertEquals(8,PhotoPolicy.jpegOrientation(exif(java.nio.ByteOrder.BIG_ENDIAN,8)))
        assertThrows(IllegalArgumentException::class.java){PhotoPolicy.jpegOrientation(exif(java.nio.ByteOrder.LITTLE_ENDIAN,9))}
        assertThrows(IllegalArgumentException::class.java){PhotoPolicy.jpegOrientation(exif(java.nio.ByteOrder.LITTLE_ENDIAN,6).copyOf(12))}
        val broken=exif(java.nio.ByteOrder.LITTLE_ENDIAN,6)
        broken[16]=(-1).toByte();broken[17]=(-1).toByte();broken[18]=(-1).toByte();broken[19]=(-1).toByte()
        assertThrows(IllegalArgumentException::class.java){PhotoPolicy.jpegOrientation(broken)}
    }
    @Test fun U20Input(){PhotoPolicy.inputSize(PhotoPolicy.MAX_INPUT.toLong());assertThrows(IllegalArgumentException::class.java){PhotoPolicy.inputSize(PhotoPolicy.MAX_INPUT+1L)}}
    @Test fun U21Dimensions(){PhotoPolicy.dimensions(4000,4000);assertThrows(IllegalArgumentException::class.java){PhotoPolicy.dimensions(8192,8192)};assertThrows(IllegalArgumentException::class.java){PhotoPolicy.dimensions(8193,1)}}
    @Test fun U22Path(){PhotoPolicy.safeName("a".repeat(64)+".jpg");listOf("../x.jpg","/tmp/a","a.jpg").forEach{assertThrows(IllegalArgumentException::class.java){PhotoPolicy.safeName(it)}}}
    @Test fun U23Hash(){val hash=PhotoPolicy.digest("abc".toByteArray());assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",hash);assertEquals(hash+".jpg",PhotoPolicy.filename(hash))}
    @Test fun U24Output(){PhotoPolicy.outputSize(1);PhotoPolicy.outputSize(PhotoPolicy.MAX_OUTPUT.toLong());assertThrows(IllegalArgumentException::class.java){PhotoPolicy.outputSize(PhotoPolicy.MAX_OUTPUT+1L)}}
}
