package com.printium.consign.domain
import java.time.*
import java.time.temporal.ChronoUnit

object SalesRankingRules{
    const val MAX_ROWS=10000
    val zone:ZoneId=ZoneId.of("America/New_York")
    fun today(clock:Clock):LocalDate=LocalDate.now(clock.withZone(zone))
    fun window(days:Int,clock:Clock,includeToday:Boolean=false):PlanningWindow{
        require(days in listOf(28,56,84))
        val end=today(clock).minusDays(if(includeToday)0L else 1L)
        return PlanningWindow(end.minusDays(days.toLong()-1).toString(),end.toString())
    }
    fun days(start:String,end:String):Long{
        SettlementRules.period(start,end)
        return Math.addExact(ChronoUnit.DAYS.between(LocalDate.parse(start),LocalDate.parse(end)),1)
    }
    fun validate(w:PlanningWindow,clock:Clock){
        require(days(w.start,w.end) in 1..366&&LocalDate.parse(w.end)<=today(clock))
    }
    fun bounded(size:Int){require(size in 0..MAX_ROWS)}
    fun qualifies(settlement:String,visit:String)=settlement=="CLOSED"&&visit=="CLOSED"
    fun rankedDate(date:String,w:PlanningWindow)=date>=w.start&&date<=w.end
    fun eligiblePeriod(start:String,end:String,w:PlanningWindow)=start>=w.start&&end<=w.end&&end>=start
    fun evidence(rows:List<ExposureRow>,w:PlanningWindow):ObservedDemand{
        bounded(rows.size)
        var sold=0L;var days=0L;var visits=0;var censored=false;var inconsistent=false;var last:String?=null
        for(group in rows.groupBy{it.standId}.values){
            var prior:String?=null
            for(r in group.sortedWith(compareBy<ExposureRow>{it.periodStart}.thenBy{it.periodEnd}.thenBy{it.visitId})){
                if(!eligiblePeriod(r.periodStart,r.periodEnd,w))continue
                if(!r.validStatus||r.soldQty!=r.confirmedSold||r.expectedQty<0||r.soldQty<0||r.countedQty<0||r.countedQty>r.expectedQty||r.soldQty>r.expectedQty){inconsistent=true;continue}
                if(r.expectedQty==0L){if(r.soldQty!=0L)inconsistent=true;continue}
                if(prior!=null&&r.periodStart<=prior){inconsistent=true;continue}
                prior=r.periodEnd
                days=Math.addExact(days,days(r.periodStart,r.periodEnd));sold=Math.addExact(sold,r.soldQty);visits++
                censored=censored||r.countedQty==0L
                if(last==null||r.periodEnd>last)last=r.periodEnd
            }
        }
        return ObservedDemand(sold,days,visits,censored,inconsistent,last)
    }
    fun total(sales:List<PlanningSale>):Pair<Long,Long>{
        bounded(sales.size);return sales.fold(0L to 0L){a,s->require(s.qty>0&&s.netCents>=0);Math.addExact(a.first,s.qty) to Money.add(a.second,s.netCents)}
    }
    fun rank(products:List<PlanningProduct>,sales:List<PlanningSale>,exposure:List<ExposureRow>,w:PlanningWindow,sort:String):List<SalesRank>{
        require(sort in setOf("QTY","NET"));bounded(products.size);bounded(sales.size);bounded(exposure.size)
        val bySale=sales.filter{rankedDate(it.periodEnd,w)}.groupBy{it.productId};val byExposure=exposure.groupBy{it.productId}
        val ranks=products.mapNotNull{p->
            val lines=bySale[p.id].orEmpty();val e=evidence(byExposure[p.id].orEmpty(),w)
            if(lines.isEmpty()&&e.days==0L&&!e.inconsistent)null else{
                val(q,n)=total(lines);SalesRank(p,q,n,e)
            }
        }
        val cmp=if(sort=="QTY")compareByDescending<SalesRank>{it.qty}.thenByDescending{it.netCents}else compareByDescending<SalesRank>{it.netCents}.thenByDescending{it.qty}
        return ranks.sortedWith(cmp.thenBy{it.product.sku}.thenBy{it.product.id})
    }
}
