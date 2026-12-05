package com.printium.consign.data

import androidx.room.withTransaction
import com.printium.consign.domain.*
import java.time.Clock

class PlanningReadRepository(private val db:ConsignDatabase,private val clock:Clock=Clock.systemUTC()){
    private val dao=db.coreDao()
    private val central=CoreRepository.CENTRAL
    fun defaultWindow(days:Int=28,includeToday:Boolean=false)=SalesRankingRules.window(days,clock,includeToday)
    private fun check(w:PlanningWindow)=SalesRankingRules.validate(w,clock)
    private suspend fun sales(f:RankingFilter):List<PlanningSale>{
        return dao.planningSales(f.window.start,f.window.end,f.merchantId,f.standId,f.category,CatalogRules.like(f.query)).also{SalesRankingRules.bounded(it.size)}
    }
    private suspend fun exposure(f:RankingFilter):List<ExposureRow>{
        return dao.planningExposure(f.window.start,f.window.end,f.merchantId,f.standId,f.category,CatalogRules.like(f.query)).also{SalesRankingRules.bounded(it.size)}
    }
    private suspend fun products(location:String="",category:String="",query:String="")=dao.planningProducts(central,location,category,CatalogRules.like(query)).also{SalesRankingRules.bounded(it.size)}
    suspend fun ranking(f:RankingFilter):List<SalesRank> = db.withTransaction{
        check(f.window);require(f.page>=0);CatalogRules.text(f.category,80)
        val location=if(f.standId.isEmpty())"" else requireNotNull(dao.standLocation(f.standId)).id
        val sales=sales(f)
        val distribution=dao.planningDistribution().also{SalesRankingRules.bounded(it.size)}.associate{it.productId to it.qty}
        val historical=sales.groupBy{it.productId}.mapValues{(_,v)->v.map{it.skuSnapshot+" — "+it.nameSnapshot}.distinct().sorted()}
        val ranked=SalesRankingRules.rank(products(location,f.category,f.query),sales,exposure(f),f.window,f.sort).map{it.copy(distributedQty=distribution[it.product.id]?:0,historicalLabels=historical[it.product.id].orEmpty())}
        val offset=minOf(ranked.size.toLong(),f.page.toLong()*50).toInt()
        ranked.drop(offset).take(50)
    }
    suspend fun stands(page:Int=0)=db.withTransaction{require(page>=0);dao.planningStands(page.toLong()*50)}
    internal suspend fun standUnsafe(id:String,w:PlanningWindow):PlanningStandSnapshot{
        check(w)
        val s=dao.stand(id)?:throw RuleViolation(Failure.NOT_FOUND)
        val m=dao.merchant(s.merchantId)?:throw RuleViolation(Failure.NOT_FOUND)
        val l=dao.standLocation(id)?:throw RuleViolation(Failure.NOT_FOUND)
        SalesRankingRules.bounded(dao.planningBalanceCount(l.id))
        val occupied=InventoryRules.total(dao.balances(l.id).map{it.qty})
        val observed=exposure(RankingFilter(w,standId=id)).groupBy{it.productId}.mapValues{SalesRankingRules.evidence(it.value,w)}
        val day=SalesRankingRules.today(clock).dayOfWeek.value
        val horizon=(m.visitDay-day+7)%7
        return PlanningStandSnapshot(s,m,l.id,dao.revision(central),dao.revision(l.id),occupied,dao.standOpenVisits(id)>0,w,if(horizon==0)7 else horizon,products(l.id),observed)
    }
    suspend fun standSnapshot(id:String,w:PlanningWindow)=db.withTransaction{standUnsafe(id,w)}
    suspend fun productionProducts(query:String="")=db.withTransaction{products(query=query).filter{it.active}}
    suspend fun productionNeed(ids:List<String>,w:PlanningWindow,horizon:Int,buffer:Int,targets:Map<String,Map<String,Long>>,reserves:Map<String,Long>)=db.withTransaction{
        val selected=ProductionRules.selected(ids);require(targets.keys.all{it in selected})
        val plans=mutableListOf<Pair<String,List<ReplenishmentLine>>>();val blocked=mutableListOf<String>();var count=0
        for(id in selected){
            val s=standUnsafe(id,w)
            if(s.open||!s.stand.active||!s.merchant.active){blocked.add(id);continue}
            val rows=ReplenishmentRules.plan(s,horizon,buffer,targets[id].orEmpty()).filter{it.need>0||it.product.id in reserves}
            count=Math.addExact(count,rows.size);SalesRankingRules.bounded(count)
            plans.add(id to rows)
        }
        ProductionRules.consolidate(plans,reserves,blocked)
    }
    internal suspend fun previewUnsafe(r:PlanRequest):PlanPreview{
        require(r.kind in setOf("REPLENISH","ROTATION","PRODUCTION"))
        TransferRules.reason(r.reason)
        RotationRules.lines(r.returns,r.deliveries)
        val centralRev=dao.revision(central)
        val context=mutableListOf(centralRev.toString())
        if(r.kind=="PRODUCTION"){
            require(r.standId.isEmpty()&&r.returns.isEmpty()&&r.window==null&&r.targets.isEmpty())
            val balances=r.deliveries.sortedBy{it.productId}.map{l->
                val p=dao.planningProduct(l.productId,central,"")?:throw RuleViolation(Failure.NOT_FOUND);require(p.active)
                val after=StockRules.credit(p.centralQty,l.qty)
                context.addAll(productFields(p));context.add(after.toString())
                PlanBalance(p,0,0,l.qty,after,0)
            }
            return PlanPreview(r,PlanningFingerprint.digest(r,context),centralRev,null,null,null,null,balances)
        }
        val s=standUnsafe(r.standId,r.window?:defaultWindow())
        require(s.stand.active&&s.merchant.active)
        if(s.open)throw RuleViolation(Failure.OPEN_VISIT)
        val occupied=RotationRules.after(s.occupied,s.stand.capacity,r.returns,r.deliveries)
        context.addAll(listOf(s.stand.id,s.stand.normalizedCode,s.merchant.id,s.merchant.name,s.stand.capacity.toString(),s.occupied.toString(),s.standRevision.toString(),s.stand.active.toString(),s.merchant.active.toString(),s.open.toString(),s.merchant.visitDay.toString(),occupied.toString()))
        val products=s.products.associateBy{it.id}
        if(r.kind=="REPLENISH"){
            require(r.returns.isEmpty()&&r.window!=null)
            val plan=ReplenishmentRules.plan(s,r.horizon,r.buffer,r.targets).associateBy{it.product.id}
            // Chosen quantities can be lower than suggestion, never greater than approved target/available capacity.
            for(l in r.deliveries.sortedBy{it.productId}){
                val line=plan[l.productId]?:throw RuleViolation(Failure.NOT_FOUND)
                require(line.target!=null&&l.qty<=line.need)
                context.addAll(listOf(l.productId,line.target.toString(),line.evidence.sold.toString(),line.evidence.days.toString(),line.evidence.visits.toString(),line.evidence.censored.toString(),line.evidence.inconsistent.toString(),line.evidence.lastEnd.orEmpty()))
            }
        }else require(r.targets.isEmpty())
        val returns=r.returns.associate{it.productId to it.qty};val deliveries=r.deliveries.associate{it.productId to it.qty}
        val balances=(returns.keys+deliveries.keys).sorted().map{id->
            val p=products[id]?:throw RuleViolation(Failure.NOT_FOUND);val a=returns[id]?:0;val b=deliveries[id]?:0
            RotationRules.checkProduct(p,a,b)
            val c=Money.subtract(Money.add(p.centralQty,a),b);val q=Money.add(Money.subtract(p.standQty,a),b)
            context.addAll(productFields(p));context.addAll(listOf(c.toString(),q.toString()))
            PlanBalance(p,a,b,0,c,q)
        }
        return PlanPreview(r,PlanningFingerprint.digest(r,context),centralRev,s.standRevision,s.occupied,occupied,s.stand.capacity,balances)
    }
    private fun productFields(p:PlanningProduct)=listOf(p.id,p.sku,p.name,p.category,p.active.toString(),p.revision.toString(),p.centralQty.toString(),p.standQty.toString(),p.threshold.toString(),p.costCents.toString())
    suspend fun preview(r:PlanRequest)=db.withTransaction{previewUnsafe(r)}
    suspend fun history(page:Int=0)=db.withTransaction{require(page>=0);dao.planningHistory(page.toLong()*50)}
    suspend fun movements(ref:String)=db.withTransaction{dao.planningMovements(ref).also{require(it.size<=100)}}
    suspend fun audit(op:String)=db.withTransaction{dao.audit(op)}
}
