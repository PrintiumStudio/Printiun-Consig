package com.printium.consign.domain

import com.printium.consign.data.CountLine
object CountDraftRules{
    fun classified(e:CountEdit):Long=StandRules.total(listOf(e.counted,e.sold,e.lost,e.damaged,e.returned))
    fun apply(old:CountLine,e:CountEdit,price:Long):CountLine{
        require(e.productId==old.productId && old.expectedQty>=0)
        require(listOf(e.sold,e.lost,e.damaged,e.returned).all{it in 0..old.expectedQty})
        val removed=StandRules.total(listOf(e.sold,e.lost,e.damaged,e.returned))
        require(removed<=old.expectedQty)
        CatalogRules.cents(e.discount)
        Money.net(Money.gross(e.sold,price),e.discount)
        val total=classified(e)
        return old.copy(countedQty=e.counted,soldQty=e.sold,lostQty=e.lost,damagedQty=e.damaged,returnedQty=e.returned,
            unresolvedQty=if(total<=old.expectedQty)old.expectedQty-total else 0,draftDiscountCents=e.discount)
    }
    fun ready(row:CountLine):Boolean=runCatching{
        StockRules.reconcile(StockRules.Count(row.expectedQty,row.countedQty,row.soldQty,row.lostQty,row.damagedQty,row.returnedQty,row.unresolvedQty));true
    }.getOrDefault(false)
    fun surplus(row:CountLine):Long=maxOf(0,Math.subtractExact(StandRules.total(listOf(row.countedQty,row.soldQty,row.lostQty,row.damagedQty,row.returnedQty)),row.expectedQty))
}
