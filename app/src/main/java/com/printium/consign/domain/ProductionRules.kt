package com.printium.consign.domain
object ProductionRules{
    fun selected(ids:List<String>):List<String>{require(ids.size in 1..200&&ids.all{it.isNotBlank()}&&ids.distinct().size==ids.size);return ids.sorted()}
    fun need(total:Long,central:Long,reserve:Long):Long{
        require(total>=0&&central>=0&&reserve in 0..CatalogRules.MAX_QTY)
        return maxOf(0,Math.subtractExact(Math.addExact(total,reserve),central))
    }
    fun consolidate(plans:List<Pair<String,List<ReplenishmentLine>>>,reserves:Map<String,Long>,blocked:List<String> = emptyList()):ProductionPlan{
        if(plans.isNotEmpty())selected(plans.map{it.first})
        val all=plans.flatMap{(_,rows)->require(rows.map{it.product.id}.distinct().size==rows.size);rows}
        SalesRankingRules.bounded(all.size);require(reserves.keys.all{id->all.any{it.product.id==id}})
        val lines=all.groupBy{it.product.id}.mapNotNull{(id,rows)->
            val p=rows.first().product;require(rows.all{it.product.centralQty==p.centralQty})
            val total=InventoryRules.total(rows.map{it.feasible});val reserve=reserves[id]?:0
            val deficit=need(total,p.centralQty,reserve)
            if(total==0L&&reserve==0L)null else ProductionNeed(id,p.sku,p.name,total,p.centralQty,reserve,deficit,maxOf(0,total-maxOf(0,p.centralQty-reserve)),maxOf(0,reserve-p.centralQty))
        }.sortedWith(compareByDescending<ProductionNeed>{it.produce}.thenBy{it.sku}.thenBy{it.productId})
        return ProductionPlan(lines,blocked,InventoryRules.total(all.map{it.spaceShortage}))
    }
    fun estimate(qty:Long,perUnit:Long?):Long?{require(qty>=0);return perUnit?.let{require(it>=0);Math.multiplyExact(qty,it)}}
    fun estimates(qty:Long,minutes:Long?,tenthsGram:Long?):ProductionEstimate{
        require(qty>=0)
        require(minutes==null||minutes in 0..1000000)
        require(tenthsGram==null||tenthsGram in 0..10000000)
        return ProductionEstimate(estimate(qty,minutes),estimate(qty,tenthsGram))
    }
    fun combined(rows:List<ProductionEstimate>):ProductionEstimate{
        fun sum(v:List<Long?>):Long?=if(v.any{it==null})null else v.fold(0L){a,b->Math.addExact(a,requireNotNull(b))}
        return ProductionEstimate(sum(rows.map{it.minutes}),sum(rows.map{it.tenthsGram}))
    }
}
