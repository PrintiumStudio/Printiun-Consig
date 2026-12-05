package com.printium.consign.domain

object TransferRules {
    fun lines(from:String,to:String,lines:List<TransferLine>):List<TransferLine>{
        require(from.isNotBlank() && to.isNotBlank() && from!=to && lines.size in 1..100)
        require(lines.map{it.productId}.distinct().size==lines.size)
        lines.forEach{require(it.productId.isNotBlank());InventoryRules.quantity(it.qty)}
        return lines.sortedBy{it.productId}
    }
    fun total(lines:List<TransferLine>)=StandRules.total(lines.map{it.qty})
    fun capacity(occupied:Long,lines:List<TransferLine>,capacity:Long)=StandRules.checkCapacity(Math.addExact(occupied,total(lines)),capacity)
    fun revision(expected:Long,current:Long){require(expected>=0);if(expected!=current)throw RuleViolation(Failure.STALE_REVISION)}
    fun reason(value:String)=CatalogRules.text(value,200,true)
}
