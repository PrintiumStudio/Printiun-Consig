package com.printium.consign.data
import com.printium.consign.domain.*
import java.io.*
object RestoreComparison{
    private class Rows(file:File,private val table:BackupTable):Closeable{
        private val input=DataInputStream(BufferedInputStream(file.inputStream()))
        private var remaining=input.readLong().also{require(it in 0..BackupRules.MAX_TABLE_ROWS)}
        fun next():List<Any?>?{
            if(remaining==0L){require(input.read()==-1);return null}
            remaining--
            return table.columns.map{c->when(input.readUnsignedByte()){0->{require(c.nullable);null};1->{require(c.integer);input.readLong()};2->{require(!c.integer);BackupRules.text(input)};else->error("Invalid typed row")}}
        }
        override fun close()=input.close()
    }
    private fun compare(a:Any?,b:Any?):Int{
        if(a is Long&&b is Long)return a.compareTo(b)
        require(a is String&&b is String)
        val x=a.toByteArray(Charsets.UTF_8);val y=b.toByteArray(Charsets.UTF_8)
        for(i in 0 until minOf(x.size,y.size)){val c=(x[i].toInt() and 255).compareTo(y[i].toInt() and 255);if(c!=0)return c}
        return x.size.compareTo(y.size)
    }
    fun table(t:BackupTable,before:File,after:File):RestoreDelta{
        val keys=t.primaryKey.map{k->t.columns.indexOfFirst{it.name==k}.also{require(it>=0)}}
        fun key(a:List<Any?>,b:List<Any?>):Int{for(i in keys){val c=compare(a[i],b[i]);if(c!=0)return c};return 0}
        var added=0L;var removed=0L;var changed=0L;var same=0L
        Rows(before,t).use{a->Rows(after,t).use{b->
            var x=a.next();var y=b.next()
            while(x!=null||y!=null){
                val c=if(x==null)1 else if(y==null)-1 else key(x,y)
                when{c<0->{removed++;x=a.next()};c>0->{added++;y=b.next()};else->{if(x==y)same++ else changed++;x=a.next();y=b.next()}}
            }
        }}
        return RestoreDelta(added,removed,changed,same)
    }
    fun photos(a:List<BackupEntry>,b:List<BackupEntry>):RestoreDelta{
        val x=a.associateBy{it.name};val y=b.associateBy{it.name};val common=x.keys intersect y.keys
        return RestoreDelta((y.keys-x.keys).size.toLong(),(x.keys-y.keys).size.toLong(),common.count{x[it]!=y[it]}.toLong(),common.count{x[it]==y[it]}.toLong())
    }
}
