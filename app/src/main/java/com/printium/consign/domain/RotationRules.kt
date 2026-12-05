package com.printium.consign.domain
object RotationRules{
    fun reason(p:PlanningProduct,e:ObservedDemand):String=when{
        !p.active->"INACTIVE"
        e.inconsistent||e.visits<2||e.days<28->"INSUFFICIENT"
        e.sold==0L->"SLOW"
        else->"OBSERVED_SALES"
    }
    fun candidates(s:PlanningStandSnapshot)=s.products.filter{it.standQty>0}.map{p->val e=s.demand[p.id]?:ObservedDemand();RotationCandidate(p,e,reason(p,e))}
        .sortedWith(compareBy<RotationCandidate>{when(it.reason){"INACTIVE"->0;"SLOW"->1;else->2}}.thenBy{it.product.sku}.thenBy{it.product.id})
    fun lines(returns:List<TransferLine>,deliveries:List<TransferLine>){
        val all=returns+deliveries
        require(all.size in 1..100&&all.map{it.productId}.distinct().size==all.size)
        all.forEach{require(it.productId.isNotBlank());InventoryRules.quantity(it.qty)}
    }
    fun after(occupied:Long,capacity:Long,returns:List<TransferLine>,deliveries:List<TransferLine>):Long{
        lines(returns,deliveries);require(occupied in 0..capacity)
        val remaining=Math.subtractExact(occupied,TransferRules.total(returns));require(remaining>=0)
        StockRules.capacity(remaining,TransferRules.total(deliveries),capacity)
        return Math.addExact(remaining,TransferRules.total(deliveries))
    }
    fun checkProduct(p:PlanningProduct,returned:Long,delivered:Long){
        require(returned>=0&&delivered>=0&&(returned==0L||delivered==0L))
        if(returned>0){StockRules.debit(p.standQty,returned);StockRules.credit(p.centralQty,returned)}
        if(delivered>0){require(p.active);StockRules.debit(p.centralQty,delivered);StockRules.credit(p.standQty,delivered)}
    }
}
