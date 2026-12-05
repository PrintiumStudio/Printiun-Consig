package com.printium.consign.data
import android.database.Cursor
import androidx.sqlite.db.SupportSQLiteDatabase
import com.printium.consign.domain.*
import java.io.*

/** Only compiled schema descriptors are executable; archive contains no SQL. */
object BackupTableCodec{
    val tables=listOf(
        BackupTable("photos",listOf(BackupColumn("id",false,false),BackupColumn("relativePath",false,false),BackupColumn("mime",false,false),BackupColumn("sha256",false,false)),listOf("id"),false),
        BackupTable("products",listOf(BackupColumn("id",false,false),BackupColumn("skuNormalized",false,false),BackupColumn("name",false,false),BackupColumn("category",false,false),BackupColumn("variant",false,false),BackupColumn("photoId",false,true),BackupColumn("priceCents",true,false),BackupColumn("costCents",true,true),BackupColumn("active",true,false),BackupColumn("reorderPointQty",true,true),BackupColumn("catalogRevision",true,false)),listOf("id"),false),
        BackupTable("merchants",listOf(BackupColumn("id",false,false),BackupColumn("name",false,false),BackupColumn("contact",false,false),BackupColumn("address",false,false),BackupColumn("commissionBps",true,false),BackupColumn("visitDay",true,false),BackupColumn("active",true,false)),listOf("id"),false),
        BackupTable("stands",listOf(BackupColumn("id",false,false),BackupColumn("merchantId",false,false),BackupColumn("normalizedCode",false,false),BackupColumn("capacity",true,false),BackupColumn("installedDate",false,false),BackupColumn("active",true,false)),listOf("id"),false),
        BackupTable("locations",listOf(BackupColumn("id",false,false),BackupColumn("type",false,false),BackupColumn("standId",false,true)),listOf("id"),false),
        BackupTable("stock_movements",listOf(BackupColumn("id",false,false),BackupColumn("eventId",false,false),BackupColumn("productId",false,false),BackupColumn("fromLocationId",false,true),BackupColumn("toLocationId",false,true),BackupColumn("qty",true,false),BackupColumn("type",false,false),BackupColumn("occurredAt",true,false),BackupColumn("referenceId",false,false),BackupColumn("reason",false,false),BackupColumn("reversalOf",false,true)),listOf("id"),true),
        BackupTable("stock_balances",listOf(BackupColumn("locationId",false,false),BackupColumn("productId",false,false),BackupColumn("qty",true,false)),listOf("locationId","productId"),false),
        BackupTable("visits",listOf(BackupColumn("id",false,false),BackupColumn("standId",false,false),BackupColumn("periodStart",false,false),BackupColumn("periodEnd",false,false),BackupColumn("status",false,false),BackupColumn("createdAt",true,false),BackupColumn("stockRevision",true,false),BackupColumn("draftRevision",true,false),BackupColumn("draftTaxCents",true,false)),listOf("id"),false),
        BackupTable("count_lines",listOf(BackupColumn("visitId",false,false),BackupColumn("productId",false,false),BackupColumn("expectedQty",true,false),BackupColumn("countedQty",true,false),BackupColumn("soldQty",true,false),BackupColumn("lostQty",true,false),BackupColumn("damagedQty",true,false),BackupColumn("returnedQty",true,false),BackupColumn("unresolvedQty",true,false),BackupColumn("draftDiscountCents",true,false)),listOf("visitId","productId"),false),
        BackupTable("settlements",listOf(BackupColumn("id",false,false),BackupColumn("visitId",false,false),BackupColumn("periodStart",false,false),BackupColumn("periodEnd",false,false),BackupColumn("commissionBps",true,false),BackupColumn("grossCents",true,false),BackupColumn("adjustmentCents",true,false),BackupColumn("taxCents",true,false),BackupColumn("commissionCents",true,false),BackupColumn("printiumDueCents",true,false),BackupColumn("status",false,false),BackupColumn("confirmedAt",true,false),BackupColumn("merchantNameSnapshot",false,true),BackupColumn("standCodeSnapshot",false,true)),listOf("id"),false),
        BackupTable("sale_lines",listOf(BackupColumn("id",false,false),BackupColumn("settlementId",false,false),BackupColumn("productId",false,false),BackupColumn("skuSnapshot",false,false),BackupColumn("nameSnapshot",false,false),BackupColumn("qty",true,false),BackupColumn("priceCents",true,false),BackupColumn("costCents",true,true),BackupColumn("discountCents",true,false),BackupColumn("netCents",true,false)),listOf("id"),false),
        BackupTable("payments",listOf(BackupColumn("id",false,false),BackupColumn("settlementId",false,false),BackupColumn("amountCents",true,false),BackupColumn("method",false,false),BackupColumn("paidAt",true,false),BackupColumn("reference",false,false),BackupColumn("reversalOf",false,true)),listOf("id"),true),
        BackupTable("audit_events",listOf(BackupColumn("id",false,false),BackupColumn("operationId",false,false),BackupColumn("entity",false,false),BackupColumn("action",false,false),BackupColumn("timestamp",true,false),BackupColumn("reason",false,false),BackupColumn("requestDigest",false,false),BackupColumn("resultRef",false,false)),listOf("id"),false),
        BackupTable("settings",listOf(BackupColumn("id",true,false),BackupColumn("schemaVersion",true,false),BackupColumn("locale",false,false),BackupColumn("timezone",false,false),BackupColumn("defaultCommissionBps",true,false),BackupColumn("currency",false,false),BackupColumn("backupEnabled",true,false)),listOf("id"),false)
    )
    private fun q(s:String)="`"+s+"`"
    private fun select(t:BackupTable)="SELECT "+t.columns.joinToString(","){q(it.name)}+" FROM "+q(t.name)+" ORDER BY "+t.primaryKey.joinToString(","){q(it)+" COLLATE BINARY"}
    fun count(db:SupportSQLiteDatabase,t:BackupTable):Long=db.query("SELECT COUNT(*) FROM "+q(t.name)).use{check(it.moveToFirst());it.getLong(0)}
    fun write(db:SupportSQLiteDatabase,t:BackupTable,file:File):BackupEntry{
        val n=count(db,t);require(n in 0..BackupRules.MAX_TABLE_ROWS)
        FileOutputStream(file).use{raw->
            val out=DataOutputStream(BufferedOutputStream(raw));out.writeLong(n)
            var seen=0L
            db.query(select(t)).use{c->
                require(c.columnCount==t.columns.size)
                while(c.moveToNext()){
                    for((index,col) in t.columns.withIndex()){
                        when(c.getType(index)){
                            Cursor.FIELD_TYPE_NULL->{require(col.nullable);out.writeByte(0)}
                            Cursor.FIELD_TYPE_INTEGER->{require(col.integer);out.writeByte(1);out.writeLong(c.getLong(index))}
                            Cursor.FIELD_TYPE_STRING->{require(!col.integer);out.writeByte(2);BackupRules.text(out,c.getString(index))}
                            else->error("Unexpected field type")
                        }
                    }
                    seen++;require(seen<=n)
                    if(seen%128==0L){out.flush();BackupRules.checkedBytes(file.length())}
                }
            }
            require(seen==n);out.flush();raw.fd.sync()
        }
        BackupRules.checkedBytes(file.length())
        return BackupEntry(t.name,n,file.length(),BackupRules.digestFile(file))
    }
    private fun read(input:DataInputStream,t:BackupTable):Array<Any?> = t.columns.map{col->
        when(input.readUnsignedByte()){
            0->{require(col.nullable);null}
            1->{require(col.integer);input.readLong()}
            2->{require(!col.integer);BackupRules.text(input)}
            else->throw IllegalArgumentException("Unknown value type")
        }
    }.toTypedArray()
    fun insert(db:SupportSQLiteDatabase,t:BackupTable,file:File,entry:BackupEntry){
        require(entry.name==t.name&&entry.bytes==file.length()&&BackupRules.digestFile(file)==entry.hash)
        val cols=t.columns.joinToString(","){q(it.name)}
        val sql="INSERT INTO "+q(t.name)+" ("+cols+") VALUES ("+List(t.columns.size){"?"}.joinToString(",")+")"
        val reversal=t.columns.indexOfFirst{it.name=="reversalOf"}
        val passes=if(t.selfReversal)2 else 1
        for(pass in 0 until passes){
            DataInputStream(BufferedInputStream(file.inputStream())).use{input->
                val n=input.readLong();require(n==entry.count&&n in 0..BackupRules.MAX_TABLE_ROWS)
                repeat(n.toInt()){
                    val row=read(input,t)
                    if(!t.selfReversal||(row[reversal]!=null)==(pass==1))db.execSQL(sql,row)
                }
                require(input.read()==-1)
            }
        }
    }
    fun clear(db:SupportSQLiteDatabase){
        for(t in tables.asReversed()){
            if(t.selfReversal)db.execSQL("DELETE FROM "+q(t.name)+" WHERE reversalOf IS NOT NULL")
            db.execSQL("DELETE FROM "+q(t.name))
        }
    }
    fun import(db:SupportSQLiteDatabase,dir:File,m:BackupManifest,replace:Boolean,checkpoint:(String)->Unit={}){
        BackupRules.manifest(m,tables.map{it.name})
        if(replace){clear(db);checkpoint("AFTER_CLEAR")}
        for((index,t) in tables.withIndex()){insert(db,t,File(dir,"table-"+index),m.tables[index]);checkpoint("TABLE_"+t.name)}
    }
}
