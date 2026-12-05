package com.printium.consign.domain

import com.printium.consign.data.Stand
import java.time.LocalDate

object StandRules {
    fun code(value:String)=CatalogRules.sku(value)
    fun capacity(qty:Long)=qty.also{require(it in 1..1_000_000)}
    fun date(value:String)=value.also{require(LocalDate.parse(it).toString()==it)}
    fun draft(d:StandDraft)=d.copy(code=code(d.code),capacity=capacity(d.capacity),installedDate=date(d.installedDate))
    fun total(values:Iterable<Long>)=values.fold(0L){sum,n->require(n>=0);Math.addExact(sum,n)}
    fun checkCapacity(occupied:Long,capacity:Long){if(occupied>capacity)throw RuleViolation(Failure.CAPACITY)}
    fun canDeactivate(occupied:Long,open:Int){if(open>0)throw RuleViolation(Failure.OPEN_VISIT);if(occupied!=0L)throw RuleViolation(Failure.CANCEL_BLOCKED)}
    fun checkSnapshot(expected:Stand,current:Stand){if(expected!=current)throw RuleViolation(Failure.STALE_REVISION)}
}
