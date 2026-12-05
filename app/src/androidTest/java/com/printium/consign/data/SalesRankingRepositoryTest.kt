package com.printium.consign.data
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import android.content.Context
import com.printium.consign.domain.*
import kotlinx.coroutines.*
import org.junit.*
import org.junit.Assert.*
import java.time.*
class SalesRankingRepositoryTest{
    private lateinit var db:ConsignDatabase
    private lateinit var repo:CoreRepository
    private lateinit var dao:CoreDao
    private lateinit var reads:PlanningReadRepository
    private val central=CoreRepository.CENTRAL
    private val w=PlanningWindow("2026-11-01","2026-11-30")
    @Before fun setup(){db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(),ConsignDatabase::class.java).build();repo=CoreRepository(db);dao=db.coreDao();reads=PlanningReadRepository(db,Clock.fixed(Instant.parse("2027-01-01T12:00:00Z"),ZoneOffset.UTC))}
    @After fun cleanup(){db.close()}
    private suspend fun stock(f:Fixture,n:Long=10){success(repo.produce("stock-"+f.product,f.product,n))}
    private suspend fun second(n:Long=10):String{val p=success(repo.createProduct("p2","SKU2","Second",500,100));success(repo.produce("prod2",p,n));return p}
    private suspend fun closed(f:Fixture,op:String,start:String,end:String,sold:Long):String{val v=success(repo.openVisit("visit-"+op,f.stand,start,end));val expected=dao.balance(f.location,f.product)?:0;return success(repo.closeVisit("close-"+op,v,listOf(CoreRepository.CountInput(f.product,expected-sold,sold,0,0,0,0))))}
    private suspend fun rotation(f:Fixture,returns:List<TransferLine>,deliveries:List<TransferLine>)=PlanRequest("ROTATION",f.stand,w,returns=returns,deliveries=deliveries,reason="fixture")
    private suspend fun replenish(f:Fixture,n:Long)=PlanRequest("REPLENISH",f.stand,w,targets=mapOf(f.product to ((dao.balance(f.location,f.product)?:0)+n)),deliveries=listOf(TransferLine(f.product,n)),reason="fixture")
    private suspend fun commit(r:PlanRequest,op:String="plan"):OperationResult{val fp=reads.preview(r).fingerprint;return when(r.kind){"REPLENISH"->repo.confirmReplenishment(op,fp,r);"ROTATION"->repo.confirmRotation(op,fp,r);else->repo.confirmProduction(op,fp,r)}}
    private suspend fun rejected(f:Failure,block:suspend()->Unit){try{block();fail("Expected "+f)}catch(e:RuleViolation){assertEquals(f,e.failure)}}

    @Test fun PC05I01MultiStand(){runBlocking{
        val f=fixture(repo,dao);closed(f,"a","2026-11-01","2026-11-07",5)
        val sid=success(repo.createStand("s2",f.merchant,"S2",50,"2026-11-01"));val loc=dao.standLocation(sid)!!.id
        success(repo.transfer("move",f.product,f.location,loc,10))
        val v=success(repo.openVisit("v2",sid,"2026-11-01","2026-11-07"))
        success(repo.closeVisit("c2",v,listOf(CoreRepository.CountInput(f.product,6,4,0,0,0,0))))
        assertEquals(9L,reads.ranking(RankingFilter(w)).single().qty);assertEquals(4L,reads.ranking(RankingFilter(w,standId=sid)).single().qty);assertEquals(9L,reads.ranking(RankingFilter(w,merchantId=f.merchant)).single().qty)
    }}
    @Test fun PC05I02Endpoints(){runBlocking{val f=fixture(repo,dao);closed(f,"a","2026-10-26","2026-11-01",3);closed(f,"b","2026-11-24","2026-11-30",4);assertEquals(7L,reads.ranking(RankingFilter(w)).single().qty);assertEquals(7L,reads.ranking(RankingFilter(w)).single().evidence.days);assertTrue(reads.ranking(RankingFilter(PlanningWindow("2026-11-02","2026-11-23"))).isEmpty())}}
    @Test fun PC05I03Reversal(){runBlocking{val f=fixture(repo,dao);val id=closed(f,"a","2026-11-01","2026-11-07",5);assertEquals(5L,reads.ranking(RankingFilter(w)).single().qty);success(repo.cancelSettlement("reverse",id,true,"fixture"));assertTrue(reads.ranking(RankingFilter(w)).isEmpty())}}
    @Test fun PC05I04Payment(){runBlocking{val f=fixture(repo,dao);val id=closed(f,"a","2026-11-01","2026-11-07",5);val pay=success(repo.recordPayment("pay",id,100,"CASH"));success(repo.reversePayment("reverse",pay,"fixture"));assertEquals(5L,reads.ranking(RankingFilter(w)).single().qty);assertEquals(2500L,reads.ranking(RankingFilter(w)).single().netCents)}}
    @Test fun PC05I05Loss(){runBlocking{val f=fixture(repo,dao);val v=success(repo.openVisit("v",f.stand,"2026-11-01","2026-11-07"));success(repo.closeVisit("c",v,listOf(CoreRepository.CountInput(f.product,40,4,2,1,3,0))));assertEquals(4L,reads.ranking(RankingFilter(w)).single().qty)}}
    @Test fun PC05I06InactiveHistory(){runBlocking{val f=fixture(repo,dao);val id=closed(f,"a","2026-11-01","2026-11-07",5);val old=dao.sales(id).single();success(repo.updateProduct("edit",f.product,"New",700,100,false));val rank=reads.ranking(RankingFilter(w)).single();assertFalse(rank.product.active);assertEquals("New",rank.product.name);assertEquals(old.nameSnapshot,dao.sales(id).single().nameSnapshot);assertEquals(2500L,rank.netCents)}}
    @Test fun PC05I07Evidence(){runBlocking{val f=fixture(repo,dao);closed(f,"a","2026-11-01","2026-11-07",0);closed(f,"b","2026-11-08","2026-11-14",50);val e=reads.ranking(RankingFilter(w)).single().evidence;assertEquals(14L,e.days);assertEquals(2,e.visits);assertTrue(e.censored);assertEquals(50L,e.sold)}}
    @Test fun PC05I08Benchmark(){runBlocking{
        repo.initialize()
        db.withTransaction{
            val d=dao
            for(k in 0 until 5000){val id="bench-p"+k;d.insertProduct(Product(id,"B"+k.toString().padStart(5,'0'),"Synthetic "+k,"","",null,500,100))}
            d.insertMerchant(Merchant("bench-m","Synthetic","","",3000,1))
            for(k in 0 until 200){
                val sid="bench-s"+k;val loc="bench-l"+k
                d.insertStand(Stand(sid,"bench-m","BENCH-"+k,100,"2026-11-01"));d.insertLocation(Location(loc,"STAND",sid))
                for(j in 0 until 10){val p="bench-p"+(k*10+j);d.putBalance(StockBalance(loc,p,1));d.putBalance(StockBalance(central,p,2))}
                val vid="bench-v"+k;val set="bench-a"+k
                d.insertVisit(Visit(vid,sid,"2026-11-01","2026-11-07","CLOSED",1,0))
                d.insertSettlement(Settlement(set,vid,"2026-11-01","2026-11-07",3000,5000,0,0,1500,3500,"CLOSED",1))
                for(j in 0 until 10){val p="bench-p"+(k*10+j);d.insertCount(CountLine(vid,p,2,1,1,0,0,0,0));d.insertSale(SaleLine("bench-sale-$k-$j",set,p,"B"+(k*10+j).toString().padStart(5,'0'),"Synthetic",1,500,100,0,500))}
            }
        }
        val filter=RankingFilter(w);val cold=System.nanoTime();assertEquals(50,reads.ranking(filter).size);val coldMs=(System.nanoTime()-cold)/1_000_000.0
        val ranks=mutableListOf<Double>();val plans=mutableListOf<Double>()
        repeat(20){
            var t=System.nanoTime();val rows=reads.ranking(filter);ranks.add((System.nanoTime()-t)/1_000_000.0);assertEquals(50,rows.size)
            t=System.nanoTime();val s=reads.standSnapshot("bench-s0",w);val plan=ReplenishmentRules.plan(s,7,20,emptyMap());plans.add((System.nanoTime()-t)/1_000_000.0);assertEquals(5000,plan.size)
        }
        assertEquals("bench-p50",reads.ranking(filter.copy(page=1)).first().product.id)
        val rp=ranks.sorted()[18];val pp=plans.sorted()[18]
        android.util.Log.i("PC05_BENCH","5000 SKUs 200 stands 2000 count/sale rows 20 samples coldMs=$coldMs rankP50=${ranks.sorted()[9]} rankP95=$rp planP50=${plans.sorted()[9]} planP95=$pp API=${android.os.Build.VERSION.SDK_INT}")
        assertTrue("rank p95=$rp",rp<=500);assertTrue("plan p95=$pp",pp<=1000)
    }}
}
