package com.printium.consign.domain
import java.math.BigInteger
object ReplenishmentRules{
    fun target(e:ObservedDemand,horizon:Int,buffer:Int,manual:Long?=null):Long?{
        require(horizon in 1..28&&buffer in 0..100)
        if(manual!=null)return manual.also{require(it in 0..CatalogRules.MAX_QTY)}
        if(e.inconsistent||e.visits<2||e.days<14)return null
        require(e.sold>=0)
        val n=BigInteger.valueOf(e.sold).multiply(BigInteger.valueOf(horizon.toLong())).multiply(BigInteger.valueOf(100L+buffer))
        val d=BigInteger.valueOf(e.days).multiply(BigInteger.valueOf(100))
        val result=n.add(d.subtract(BigInteger.ONE)).divide(d)
        require(result<=BigInteger.valueOf(CatalogRules.MAX_QTY))
        return result.toLong()
    }
    fun plan(s:PlanningStandSnapshot,horizon:Int,buffer:Int,targets:Map<String,Long>):List<ReplenishmentLine>{
        require(horizon in 1..28&&buffer in 0..100&&targets.size<=100&&targets.keys.all{id->s.products.any{it.id==id&&it.active}})
        require(s.occupied in 0..s.stand.capacity)
        var free=s.stand.capacity-s.occupied
        var deliveryFree=free
        val candidates=s.products.filter{it.active}.map{p->
            require(p.standQty>=0&&p.centralQty>=0)
            val e=s.demand[p.id]?:ObservedDemand()
            val t=target(e,horizon,buffer,targets[p.id])
            val need=if(t==null)0L else maxOf(0,t-p.standQty)
            ReplenishmentLine(p,e,t,need,0,0,0,0,false)
        }.sortedWith(compareByDescending<ReplenishmentLine>{it.product.standQty==0L&&it.evidence.sold>0}.thenByDescending{it.need}.thenBy{it.product.sku}.thenBy{it.product.id})
        return candidates.map{r->
            val feasible=minOf(r.need,free);free-=feasible
            val proposed=minOf(r.need,deliveryFree,r.product.centralQty);deliveryFree-=proposed
            r.copy(feasible=feasible,proposed=proposed,spaceShortage=r.need-feasible,centralShortage=maxOf(0,feasible-r.product.centralQty),
                thresholdWarning=proposed>0&&r.product.threshold?.let{r.product.centralQty-proposed<=it}==true)
        }
    }
}
