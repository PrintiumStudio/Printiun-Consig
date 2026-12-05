package com.printium.consign.domain
import java.time.*

object DashboardRules{
    fun window(days:Int,clock:Clock,includeToday:Boolean=false):PlanningWindow{
        require(days in listOf(7,28,56,84))
        val end=SalesRankingRules.today(clock).minusDays(if(includeToday)0 else 1)
        return PlanningWindow(end.minusDays(days.toLong()-1).toString(),end.toString())
    }
    fun cohort(s:ReportSettlement,w:PlanningWindow)=s.status=="CLOSED"&&s.visitStatus=="CLOSED"&&SalesRankingRules.rankedDate(s.periodEnd,w)
    fun reconcile(s:ReportSettlement,lines:List<ReportSale>,payments:List<ReportPayment>):FinanceReportRow{
        require(s.status in setOf("CLOSED","REVERSED")&&s.status==s.visitStatus)
        require(lines.all{it.settlementId==s.id}&&payments.all{it.settlementId==s.id})
        val t=SettlementRules.totals(lines.map{SettlementRules.Line(it.qty,it.priceCents,it.discountCents,it.costCents)},s.commissionBps,s.taxCents)
        require(t.gross==s.grossCents&&t.discounts==s.adjustmentCents&&t.commission==s.commissionCents&&t.due==s.printiumDueCents)
        lines.forEach{require(it.netCents==Money.net(Money.gross(it.qty,it.priceCents),it.discountCents))}
        val originals=payments.filter{it.reversalOf==null}.associateBy{it.id}
        val reversed=payments.mapNotNull{it.reversalOf}
        require(reversed.distinct().size==reversed.size&&payments.map{it.id}.distinct().size==payments.size&&payments.all{it.amountCents>0})
        payments.filter{it.reversalOf!=null}.forEach{r->require(originals[r.reversalOf]?.amountCents==r.amountCents)}
        val received=originals.values.filter{it.id !in reversed}.fold(0L){a,b->Money.add(a,b.amountCents)}
        require(s.status!="REVERSED"||received==0L)
        return FinanceReportRow(s,lines.fold(0L){a,b->Money.add(a,b.qty)},t.net,received,Money.balance(if(s.status=="REVERSED")0 else t.due,received),t.productionCost,lines.count{it.costCents==null})
    }
    fun totals(rows:List<FinanceReportRow>):DashboardTotals{
        var t=DashboardTotals()
        for(r in rows.filter{it.settlement.status=="CLOSED"}){
            val s=r.settlement;val status=FinanceRules.status(s.status,s.printiumDueCents,r.received)
            t=t.copy(qty=Money.add(t.qty,r.qty),gross=Money.add(t.gross,s.grossCents),discounts=Money.add(t.discounts,s.adjustmentCents),net=Money.add(t.net,r.net),tax=Money.add(t.tax,s.taxCents),
                commission=Money.add(t.commission,s.commissionCents),due=Money.add(t.due,s.printiumDueCents),received=Money.add(t.received,r.received),outstanding=Money.add(t.outstanding,maxOf(0,r.balance)),
                excess=Money.add(t.excess,if(r.balance<0)Math.negateExact(r.balance)else 0),cost=if(t.cost!=null&&r.cost!=null)Money.add(requireNotNull(t.cost),r.cost)else null,unknownCost=Math.addExact(t.unknownCost,r.unknownCost),
                unpaid=t.unpaid+if(status=="UNPAID")1 else 0,partial=t.partial+if(status=="PARTIAL")1 else 0,paid=t.paid+if(status=="PAID")1 else 0,overpaid=t.overpaid+if(status=="OVERPAID")1 else 0)
        }
        return t
    }
    fun cash(payments:List<ReportPayment>,start:Long,endExclusive:Long):CashTotals{
        var receipts=0L;var reversals=0L
        payments.filter{it.paidAt>=start&&it.paidAt<endExclusive}.forEach{require(it.amountCents>0);if(it.reversalOf==null)receipts=Money.add(receipts,it.amountCents)else reversals=Money.add(reversals,it.amountCents)}
        return CashTotals(receipts,reversals)
    }
    fun bounds(w:PlanningWindow)=LocalDate.parse(w.start).atStartOfDay(SalesRankingRules.zone).toInstant().toEpochMilli() to LocalDate.parse(w.end).plusDays(1).atStartOfDay(SalesRankingRules.zone).toInstant().toEpochMilli()
    fun stock(rows:List<InventoryReportRow>,stands:List<StandReport>):StockTotals{
        require(rows.all{it.qty>=0}&&stands.all{it.occupied in 0..it.capacity})
        fun sum(r:List<InventoryReportRow>)=r.fold(0L){a,b->Money.add(a,b.qty)}
        return StockTotals(sum(rows.filter{it.central}),sum(rows.filterNot{it.central}),sum(rows.filterNot{it.active}),rows.count{it.central&&it.active&&it.threshold!=null&&it.qty<=it.threshold},stands.count{it.occupied==it.capacity})
    }
    fun ranking(lines:List<ReportSale>):List<ProductSales> = lines.groupBy{it.productId}.map{(id,rows)->
        val p=rows.first();ProductSales(id,p.skuSnapshot,p.nameSnapshot,rows.fold(0L){a,b->Money.add(a,b.qty)},rows.fold(0L){a,b->Money.add(a,b.netCents)})
    }.sortedWith(compareByDescending<ProductSales>{it.qty}.thenByDescending{it.net}.thenBy{it.sku}.thenBy{it.id})
    fun weekly(rows:List<FinanceReportRow>)=rows.filter{it.settlement.status=="CLOSED"}.groupBy{LocalDate.parse(it.settlement.periodEnd).with(java.time.DayOfWeek.MONDAY).toString()}.toSortedMap().map{(week,rs)->WeeklySales(week,rs.fold(0L){a,b->Money.add(a,b.net)})}
}
