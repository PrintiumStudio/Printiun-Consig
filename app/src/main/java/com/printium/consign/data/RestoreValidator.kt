package com.printium.consign.data
import android.content.Context
import android.graphics.BitmapFactory
import androidx.room.Room
import androidx.room.withTransaction
import androidx.sqlite.db.SupportSQLiteDatabase
import com.printium.consign.domain.*
import java.io.File
import java.util.UUID

class RestoreValidator(private val context:Context,private val storage:BackupStorage){
    internal fun check(sql:SupportSQLiteDatabase){
        fun zero(query:String){sql.query(query).use{c->require(c.moveToFirst()&&c.getLong(0)==0L){"Data invariant"}}}
        sql.query("PRAGMA integrity_check").use{require(it.moveToFirst()&&it.getString(0)=="ok"&&!it.moveToNext())}
        sql.query("PRAGMA foreign_key_check").use{require(!it.moveToFirst())}
        sql.query("PRAGMA user_version").use{require(it.moveToFirst()&&it.getInt(0)==3)}
        zero("SELECT COUNT(*) FROM settings WHERE id!=1 OR schemaVersion!=3 OR currency!='USD' OR defaultCommissionBps NOT BETWEEN 0 AND 10000")
        zero("SELECT CASE WHEN COUNT(*)=1 THEN 0 ELSE 1 END FROM settings")
        zero("SELECT CASE WHEN COUNT(*)=1 THEN 0 ELSE 1 END FROM locations WHERE type='CENTRAL' AND id='00000000-0000-0000-0000-000000000001' AND standId IS NULL")
        zero("SELECT COUNT(*) FROM locations WHERE (type='CENTRAL' AND id!='00000000-0000-0000-0000-000000000001') OR (type='STAND' AND standId IS NULL) OR type NOT IN ('CENTRAL','STAND')")
        zero("SELECT COUNT(*) FROM stands s LEFT JOIN locations l ON s.id=l.standId WHERE l.id IS NULL OR l.type!='STAND' OR s.capacity<=0")
        zero("SELECT COUNT(*) FROM products WHERE priceCents<0 OR costCents<0 OR catalogRevision<0 OR reorderPointQty<0 OR active NOT IN (0,1)")
        zero("SELECT COUNT(*) FROM merchants WHERE commissionBps NOT BETWEEN 0 AND 10000 OR visitDay NOT BETWEEN 1 AND 7 OR active NOT IN (0,1)")
        zero("SELECT COUNT(*) FROM stock_balances WHERE qty<0")
        zero("SELECT COUNT(*) FROM stands s JOIN locations l ON l.standId=s.id WHERE (SELECT COALESCE(SUM(qty),0) FROM stock_balances b WHERE b.locationId=l.id)>s.capacity")
        zero("""SELECT COUNT(*) FROM stock_movements WHERE qty<=0 OR fromLocationId=toLocationId OR
           type NOT IN ('PRODUCTION','TRANSFER','RETURN','SALE','LOSS','DAMAGE','ADJUST_IN','ADJUST_OUT','REVERSAL')
           OR (type IN ('TRANSFER','RETURN') AND (fromLocationId IS NULL OR toLocationId IS NULL))
           OR (type IN ('PRODUCTION','ADJUST_IN','REVERSAL') AND (fromLocationId IS NOT NULL OR toLocationId IS NULL))
           OR (type IN ('SALE','LOSS','DAMAGE','ADJUST_OUT') AND (fromLocationId IS NULL OR toLocationId IS NOT NULL))
           OR (type='REVERSAL' AND reversalOf IS NULL) OR (type!='REVERSAL' AND reversalOf IS NOT NULL)""")
        zero("""SELECT COUNT(*) FROM stock_movements r JOIN stock_movements m ON r.reversalOf=m.id
            WHERE m.type!='SALE' OR r.qty!=m.qty OR r.productId!=m.productId OR r.toLocationId!=m.fromLocationId""")
        zero("""WITH events AS (SELECT productId,toLocationId AS locationId,qty FROM stock_movements WHERE toLocationId IS NOT NULL
            UNION ALL SELECT productId,fromLocationId,-qty FROM stock_movements WHERE fromLocationId IS NOT NULL),
            ledger AS (SELECT productId,locationId,SUM(qty) qty FROM events GROUP BY productId,locationId)
            SELECT (SELECT COUNT(*) FROM ledger l LEFT JOIN stock_balances b ON l.productId=b.productId AND l.locationId=b.locationId WHERE l.qty!=COALESCE(b.qty,0))
            +(SELECT COUNT(*) FROM stock_balances b LEFT JOIN ledger l ON l.productId=b.productId AND l.locationId=b.locationId WHERE b.qty!=COALESCE(l.qty,0))""")
        zero("SELECT COUNT(*) FROM visits WHERE status NOT IN ('OPEN','CLOSED','CANCELLED','REVERSED') OR stockRevision<0 OR draftRevision<0 OR draftTaxCents<0")
        zero("""SELECT COUNT(*) FROM count_lines c JOIN visits v ON c.visitId=v.id WHERE expectedQty<0 OR countedQty<0 OR soldQty<0 OR lostQty<0 OR damagedQty<0 OR returnedQty<0 OR unresolvedQty<0 OR draftDiscountCents<0 OR
            (v.status IN ('CLOSED','REVERSED') AND (unresolvedQty!=0 OR expectedQty!=countedQty+soldQty+lostQty+damagedQty+returnedQty))""")
        zero("""SELECT COUNT(*) FROM settlements s JOIN visits v ON v.id=s.visitId
          WHERE s.status NOT IN ('CLOSED','REVERSED') OR s.status!=v.status OR s.periodStart!=v.periodStart OR s.periodEnd!=v.periodEnd OR s.commissionBps NOT BETWEEN 0 AND 10000 OR s.grossCents<0 OR s.adjustmentCents<0 OR s.taxCents<0""")
        zero("SELECT COUNT(*) FROM visits v LEFT JOIN settlements s ON s.visitId=v.id WHERE v.status IN ('CLOSED','REVERSED') AND s.id IS NULL")
        zero("""SELECT COUNT(*) FROM sale_lines l JOIN settlements s ON s.id=l.settlementId LEFT JOIN count_lines c ON c.visitId=s.visitId AND c.productId=l.productId
            WHERE l.qty<=0 OR l.priceCents<0 OR l.costCents<0 OR l.discountCents<0 OR l.netCents<0 OR c.productId IS NULL OR c.soldQty!=l.qty""")
        zero("""SELECT COUNT(*) FROM count_lines c JOIN settlements s ON s.visitId=c.visitId LEFT JOIN sale_lines l ON l.settlementId=s.id AND l.productId=c.productId WHERE c.soldQty>0 AND l.id IS NULL""")
        zero("SELECT COUNT(*) FROM payments WHERE amountCents<=0")
        zero("""SELECT COUNT(*) FROM payments r JOIN payments p ON p.id=r.reversalOf WHERE p.reversalOf IS NOT NULL OR p.settlementId!=r.settlementId OR p.amountCents!=r.amountCents""")
        zero("SELECT COUNT(*) FROM audit_events WHERE length(requestDigest)!=64 OR length(operationId)=0")
    }
    internal suspend fun finance(db:ConsignDatabase){
        val dao=db.coreDao()
        val ids=db.openHelper.writableDatabase.query("SELECT id FROM settlements ORDER BY id").use{c->buildList{while(c.moveToNext()){require(size<BackupRules.MAX_TABLE_ROWS);add(c.getString(0))}}}
        for(id in ids){
            val s=requireNotNull(dao.settlement(id));val rows=dao.sales(id)
            val t=SettlementRules.totals(rows.map{SettlementRules.Line(it.qty,it.priceCents,it.discountCents,it.costCents)},s.commissionBps,s.taxCents)
            require(t.gross==s.grossCents&&t.discounts==s.adjustmentCents&&t.commission==s.commissionCents&&t.due==s.printiumDueCents)
            rows.forEach{require(it.netCents==Money.net(Money.gross(it.qty,it.priceCents),it.discountCents))}
            val received=FinanceRules.received(dao.payments(id));require(s.status!="REVERSED"||received==0L)
        }
    }
    internal fun media(sql:SupportSQLiteDatabase,dir:File,m:BackupManifest){
        val photos=BackupSnapshotRepository.photoRows(sql)
        require(photos.map{it.relativePath}==m.photos.map{it.name})
        photos.zip(m.photos).forEach{(p,e)->
            val f=storage.safe(dir,e.name);BackupRules.photo(p.relativePath,p.sha256,p.mime,f.length())
            require(e.hash==p.sha256&&f.length()==e.bytes&&BackupRules.digestFile(f)==p.sha256)
            val b=f.readBytes();require(PhotoPolicy.signature(b)=="image/jpeg")
            val bounds=BitmapFactory.Options().apply{inJustDecodeBounds=true};BitmapFactory.decodeByteArray(b,0,b.size,bounds)
            require(bounds.outWidth in 1..PhotoPolicy.FINAL_SIDE&&bounds.outHeight in 1..PhotoPolicy.FINAL_SIDE)
            requireNotNull(BitmapFactory.decodeByteArray(b,0,b.size)).recycle()
        }
    }
    suspend fun validate(dir:File,m:BackupManifest){
        BackupRules.manifest(m,BackupTableCodec.tables.map{it.name})
        val name="pc06-scratch-"+UUID.randomUUID()+".db"
        val scratch=Room.databaseBuilder(context,ConsignDatabase::class.java,name).build()
        val proof=storage.stage()
        try{
            scratch.withTransaction{
                val sql=scratch.openHelper.writableDatabase
                BackupTableCodec.import(sql,dir,m,false)
                check(sql);finance(scratch);media(sql,dir,m)
                val entries=BackupTableCodec.tables.mapIndexed{i,t->BackupTableCodec.write(sql,t,storage.safe(proof,"table-"+i))}
                require(entries==m.tables){"Canonical row mismatch"}
            }
        }finally{scratch.close();context.deleteDatabase(name);storage.cleanup(proof)}
    }
}
