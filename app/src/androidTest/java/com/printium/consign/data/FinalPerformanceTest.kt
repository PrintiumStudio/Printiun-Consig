package com.printium.consign.data
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Debug
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import com.printium.consign.domain.*
import kotlinx.coroutines.*
import org.junit.*
import org.junit.Assert.*
import java.io.*
import java.time.*
import java.util.UUID
class FinalPerformanceTest{
    companion object{
        private var fixture:Pc06Harness?=null
        private val clock=Clock.fixed(Instant.parse("2026-12-01T12:00:00Z"),ZoneOffset.UTC)
        private val window28=PlanningWindow("2026-11-01","2026-11-28")
        private val window56=PlanningWindow("2026-10-04","2026-11-28")
        private val central=CoreRepository.CENTRAL
        private suspend fun large():Pc06Harness{
            fixture?.let{return it}
            val h=Pc06Harness();fixture=h
            h.init()
            h.db.withTransaction{
                val d=h.dao
                for(k in 0 until 5000){val id="bench-p$k";d.insertProduct(Product(id,"B"+k.toString().padStart(5,'0'),"Synthetic $k","","",null,500,100))}
                for(m in 0..1)d.insertMerchant(Merchant("bench-m$m","Store $m","","",3000,1))
                for(k in 0 until 200){
                    val sid="bench-s$k";val loc="bench-l$k";val start=if(k<100)"2026-11-01" else "2026-11-15";val end=if(k<100)"2026-11-07" else "2026-11-21"
                    d.insertStand(Stand(sid,"bench-m"+(k%2),"STAND-$k",100,start));d.insertLocation(Location(loc,"STAND",sid))
                    val vid="bench-v$k";val set="bench-a$k";d.insertVisit(Visit(vid,sid,start,end,"CLOSED",1,0));d.insertSettlement(Settlement(set,vid,start,end,3000,5000,0,0,1500,3500,"CLOSED",2))
                    for(j in 0 until 10){
                        val n=k*10+j;val p="bench-p$n";val sku="B"+n.toString().padStart(5,'0')
                        d.putBalance(StockBalance(loc,p,1));d.putBalance(StockBalance(central,p,6));d.insertCount(CountLine(vid,p,2,1,1,0,0,0,0));d.insertSale(SaleLine("sale-$n",set,p,sku,"Synthetic $n",1,500,100,0,500))
                        for(t in 0 until 8)d.insertMovement(StockMovement("m-$n-$t","e-$n-$t",p,null,central,1,"PRODUCTION",1,"batch-$n","fixture"))
                        d.insertMovement(StockMovement("m-$n-8","e-$n-8",p,central,loc,2,"TRANSFER",2,"delivery-$n","fixture"))
                        d.insertMovement(StockMovement("m-$n-9","e-$n-9",p,loc,null,1,"SALE",3,set,"fixture"))
                    }
                }
                for(n in 2000 until 5000){val p="bench-p$n";d.putBalance(StockBalance(central,p,10));for(t in 0 until 10)d.insertMovement(StockMovement("m-$n-$t","e-$n-$t",p,null,central,1,"PRODUCTION",1,"batch-$n","fixture"))}
            }
            return h
        }
        @JvmStatic @AfterClass fun cleanupLarge(){fixture?.cleanup();fixture=null}
        private suspend fun measure(label:String,target:Double,block:suspend()->Unit){
            var start=System.nanoTime();block();val cold=(System.nanoTime()-start)/1_000_000.0;val times=mutableListOf<Double>()
            repeat(20){start=System.nanoTime();block();times.add((System.nanoTime()-start)/1_000_000.0)}
            val sorted=times.sorted();val p95=sorted[18]
            android.util.Log.i("PC07_BENCH","$label samples=20 coldMs=$cold p50=${sorted[9]} p95=$p95 API=${android.os.Build.VERSION.SDK_INT}")
            assertTrue("$label p95=$p95 target=$target",p95<=target)
        }
        private suspend fun media(h:Pc06Harness):Long=withContext(Dispatchers.IO){
            h.init();val bitmap=Bitmap.createBitmap(1400,1400,Bitmap.Config.ARGB_8888);val pixels=IntArray(1400*1400);val random=java.util.Random(8127);var bytes=0L;var count=0
            try{
                while(bytes<100L*1024*1024){
                    require(count<150)
                    for(i in pixels.indices)pixels[i]=random.nextInt() or 0xff000000.toInt()
                    bitmap.setPixels(pixels,0,1400,0,0,1400,1400)
                    val src=File(h.root,"large-photo.jpg")
                    try{
                        FileOutputStream(src).use{check(bitmap.compress(Bitmap.CompressFormat.JPEG,85,it));it.fd.sync()}
                        PhotoPolicy.outputSize(src.length());val hash=BackupRules.digestFile(src)
                        val photo=Photo("photo-"+count,PhotoPolicy.filename(hash),"image/jpeg",hash)
                        h.photos.exclusive{h.photos.publishOriginal(photo,src);h.dao.insertPhoto(photo)}
                        bytes=Math.addExact(bytes,src.length());count++
                    }finally{src.delete()}
                }
            }finally{bitmap.recycle()}
            android.util.Log.i("PC07_BENCH","backup-photo-fixture bytes=$bytes photos=$count API=${android.os.Build.VERSION.SDK_INT}")
            bytes
        }
        private suspend fun timed(label:String,block:suspend()->Unit){
            val start=System.nanoTime();val runtime=Runtime.getRuntime();var peak=0L;var disk=0L
            coroutineScope{
                val sampler=launch(Dispatchers.Default){while(isActive){peak=maxOf(peak,runtime.totalMemory()-runtime.freeMemory());val info=Debug.MemoryInfo();Debug.getMemoryInfo(info);disk=maxOf(disk,info.totalPss.toLong());delay(100)}}
                try{block()}finally{sampler.cancelAndJoin()}
            }
            val ms=(System.nanoTime()-start)/1_000_000.0
            android.util.Log.i("PC07_BENCH","$label elapsedMs=$ms sampledJavaHeapBytes=$peak sampledPssKiB=$disk API=${android.os.Build.VERSION.SDK_INT}")
            assertTrue("$label took $ms ms",ms<=120000)
        }
    }
    @Test fun PC07I09Fixture(){runBlocking{val h=large();h.db.withTransaction{val sql=h.db.openHelper.writableDatabase;RestoreValidator(h.context,h.storage).check(sql);RestoreValidator(h.context,h.storage).finance(h.db);for((t,n) in listOf("products" to 5000,"stands" to 200,"stock_movements" to 50000,"sale_lines" to 2000,"count_lines" to 2000)){sql.query("SELECT COUNT(*) FROM "+t).use{assertTrue(it.moveToFirst());assertEquals(n,it.getInt(0))}};android.util.Log.i("PC07_BENCH","combined fixture 5000 SKU 200 stands 50000 movements 2000 sales/count rows reconciled")}}}
    @Test fun PC07I10Rank28(){runBlocking{val h=large();val r=PlanningReadRepository(h.db,clock);measure("rank28",500.0){val result=r.ranking(RankingFilter(window28));assertEquals(50,result.size);assertEquals(1L,result.first().distributedQty)}}}
    @Test fun PC07I11Rank56(){runBlocking{val h=large();val r=PlanningReadRepository(h.db,clock);measure("rank56",500.0){assertEquals(50,r.ranking(RankingFilter(window56)).size)}}}
    @Test fun PC07I12Plan(){runBlocking{val h=large();val r=PlanningReadRepository(h.db,clock);measure("stand-plan",1000.0){val p=ReplenishmentRules.plan(r.standSnapshot("bench-s0",window56),7,20,emptyMap());assertEquals(5000,p.size)}}}
    @Test fun PC07I13DashboardReport(){runBlocking{val h=large();val r=ReportReadRepository(h.db,clock);val f=ReportFilter(window56);measure("dashboard",1000.0){assertEquals(2000L,r.dashboard(f).totals.qty)};measure("report",2000.0){assertEquals(2000,r.report("SALES",f).rows.size)}}}
    @Test fun PC07I14Queries(){runBlocking{val h=large();val sql=h.db.openHelper.readableDatabase;sql.query("EXPLAIN QUERY PLAN SELECT productId,SUM(qty) FROM stock_balances GROUP BY productId").use{c->var rows=0;while(c.moveToNext()){android.util.Log.i("PC07_BENCH","query-plan "+c.getString(3));rows++};assertTrue(rows>0)};measure("agenda-page",1000.0){assertEquals(100,h.dao.scheduleStandIds(0).size)}}}
    @Test fun PC07I15LargeExport(){runBlocking{val h=Pc06Harness();try{val bytes=media(h);assertTrue(bytes>=100L*1024*1024);lateinit var r:Pair<Uri,BackupReceipt>;val before=h.root.usableSpace;timed("backup-export"){r=h.export()};assertTrue(r.second.bytes>=bytes);timed("backup-verify"){assertEquals(r.second.digest,h.backup.verify(r.first,h.pass()).digest)};android.util.Log.i("PC07_BENCH","backup diskFreeBefore=$before diskFreeAfter=${h.root.usableSpace} ciphertextBytes=${r.second.bytes}")}finally{h.cleanup()}}}
    @Test fun PC07I16LargeRestore(){runBlocking{
        val h=Pc06Harness();val target=Pc06Harness()
        try{
            val bytes=media(h);val (uri,r)=h.export();target.init();val dest=target.uri("large.pcbackup");h.file(uri).copyTo(target.file(dest))
            lateinit var s:StagedRestore;timed("backup-inspect"){s=target.inspect(dest)}
            assertTrue(s.manifest.photos.sumOf{it.bytes}>=bytes);val safety=target.backup.safety(s,target.uri("safety.pcbackup"),target.pass())
            timed("backup-restore"){assertTrue(target.backup.restore(s,safety,"RESTAURAR"))}
            val actual=target.fingerprint();assertEquals(r.digest,actual.digest);assertEquals(h.fingerprint().photos,actual.photos);assertTrue(target.backup.startup())
        }finally{target.cleanup();h.cleanup()}
    }}
}
