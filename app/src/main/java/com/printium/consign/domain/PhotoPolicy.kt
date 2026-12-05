package com.printium.consign.domain

import java.security.MessageDigest

object PhotoPolicy {
    const val MAX_INPUT = 10 * 1024 * 1024
    const val MAX_OUTPUT = 2 * 1024 * 1024
    const val MAX_SIDE = 8192
    const val FINAL_SIDE = 1600
    fun contentScheme(scheme: String?) = require(scheme == "content")
    fun inputSize(n: Long) = require(n in 1..MAX_INPUT.toLong())
    fun outputSize(n: Long) = require(n in 1..MAX_OUTPUT.toLong())
    fun dimensions(w: Int,h: Int) = require(w in 1..MAX_SIDE && h in 1..MAX_SIDE && w.toLong()*h <= 32_000_000L)
    fun mime(value: String?) = require(value in setOf("image/jpeg","image/png","image/webp"))
    fun signature(bytes: ByteArray): String {
        fun at(i: Int, s: String) = i >= 0 && i+s.length <= bytes.size &&
            s.indices.all { bytes[i+it].toInt() and 255 == s[it].code }
        fun u(i:Int)=bytes[i].toInt() and 255
        if (bytes.size >= 3 && u(0)==255 && u(1)==216 && u(2)==255) return "image/jpeg"
        if (bytes.size >= 8 && u(0)==137 && at(1,"PNG") && u(4)==13 && u(5)==10 && u(6)==26 && u(7)==10) {
            var pos=8
            while(pos+12<=bytes.size) {
                val len=(0..3).fold(0L){a,i->a*256+u(pos+i)}
                require(len <= bytes.size.toLong()-pos-12)
                require(!at(pos+4,"acTL"))
                if(at(pos+4,"IEND")) return "image/png"
                pos+=(12+len).toInt()
            }
            throw IllegalArgumentException("PNG")
        }
        if(at(0,"RIFF") && at(8,"WEBP")) {
            var pos=12
            while(pos+8<=bytes.size) {
                val len=(0..3).fold(0L){a,i->a+(u(pos+4+i).toLong() shl (8*i))}
                require(len <= bytes.size.toLong()-pos-8)
                require(!at(pos,"ANIM") && !at(pos,"ANMF"))
                if(at(pos,"VP8X")) { require(len>=1 && u(pos+8) and 2 == 0) }
                pos+=(8+len+(len%2)).toInt()
            }
            require(pos==bytes.size)
            return "image/webp"
        }
        throw IllegalArgumentException("Image signature")
    }

    /**
     * Read only the orientation SHORT in the primary JPEG EXIF IFD.
     * Bounds are checked against APP1, never the whole image; no recursive IFD,
     * untrusted allocations, GPS reads or metadata writes. Invalid/ambiguous
     * orientation is rejected rather than silently trusting a second APP1.
     */
    fun jpegOrientation(bytes: ByteArray): Int {
        inputSize(bytes.size.toLong())
        require(signature(bytes)=="image/jpeg")
        var pos=2
        var orientation:Int?=null
        var exifSeen=false
        fun u(i:Int)=bytes[i].toInt() and 255
        while(pos<bytes.size) {
            require(u(pos)==255)
            while(pos<bytes.size && u(pos)==255)pos++
            require(pos<bytes.size)
            val marker=u(pos++)
            if(marker==0xda || marker==0xd9) break
            require(marker!=0 && marker!=0xd8 && marker !in 0xd0..0xd7)
            if(marker==0x01) continue
            require(bytes.size-pos>=2)
            val length=u(pos)*256+u(pos+1)
            require(length>=2 && length<=bytes.size-pos)
            val start=pos+2;val end=pos+length
            if(marker==0xe1 && end-start>=6 &&
                u(start)==69 && u(start+1)==120 && u(start+2)==105 &&
                u(start+3)==102 && u(start+4)==0 && u(start+5)==0) {
                require(!exifSeen){"Multiple EXIF segments"}
                exifSeen=true
                val t=start+6
                require(end-t>=8)
                val little=u(t)==73 && u(t+1)==73
                require(little || u(t)==77 && u(t+1)==77)
                fun word(at:Int):Int {
                    require(at>=t && at<=end-2)
                    return if(little)u(at)+256*u(at+1) else 256*u(at)+u(at+1)
                }
                fun dword(at:Int):Long {
                    require(at>=t && at<=end-4)
                    return if(little)(0..3).fold(0L){a,i->a+(u(at+i).toLong() shl (8*i))}
                    else (0..3).fold(0L){a,i->a*256+u(at+i)}
                }
                require(word(t+2)==42)
                val offset=dword(t+4)
                require(offset in 8L..(end-t-2).toLong())
                val ifd=t+offset.toInt()
                val count=word(ifd)
                require(count.toLong()*12+6<=end-ifd)
                for(index in 0 until count) {
                    val entry=ifd+2+12*index
                    if(word(entry)==0x0112) {
                        require(orientation==null && word(entry+2)==3 && dword(entry+4)==1L)
                        orientation=word(entry+8).also{require(it in 1..8)}
                    }
                }
            }
            pos=end
        }
        return orientation?:1
    }
    fun digest(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes)
        .joinToString("") { "%02x".format(it.toInt() and 255) }
    fun filename(hash: String): String = hash.also { require(it.matches(Regex("[a-f0-9]{64}"))) }+".jpg"
    fun safeName(name: String) = require(name.matches(Regex("[a-f0-9]{64}\\.jpg")))
}
