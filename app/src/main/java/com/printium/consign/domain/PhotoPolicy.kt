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
    fun digest(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes)
        .joinToString("") { "%02x".format(it.toInt() and 255) }
    fun filename(hash: String): String = hash.also { require(it.matches(Regex("[a-f0-9]{64}"))) }+".jpg"
    fun safeName(name: String) = require(name.matches(Regex("[a-f0-9]{64}\\.jpg")))
}
