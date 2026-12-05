package com.printium.consign.domain
object PlanningFingerprint{
    fun canonical(r:PlanRequest):List<String>{
        fun lines(l:List<TransferLine>)=listOf(l.size.toString())+l.sortedBy{it.productId}.flatMap{listOf(it.productId,it.qty.toString())}
        return listOf("PC05v1",r.kind,r.standId,r.window?.start.orEmpty(),r.window?.end.orEmpty(),r.horizon.toString(),r.buffer.toString(),r.reason.trim(),r.targets.size.toString())+
            r.targets.toSortedMap().flatMap{listOf(it.key,it.value.toString())}+lines(r.returns)+lines(r.deliveries)
    }
    fun digest(r:PlanRequest,context:List<String>)=FinanceRules.fingerprint(canonical(r)+context)
    fun verify(expected:String,actual:String)=FinanceRules.verify(expected,actual)
}
