package com.printium.consign.domain

import com.printium.consign.data.Merchant
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId

object MerchantRules {
    fun commission(bps:Int)=bps.also{require(it in 0..10000)}
    fun day(day:Int)=day.also{require(it in 1..7)}
    fun draft(d:MerchantDraft)=d.copy(name=CatalogRules.text(d.name,120,true),contact=CatalogRules.text(d.contact,200),address=CatalogRules.text(d.address,200),commissionBps=commission(d.commissionBps),visitDay=day(d.visitDay))
    fun edit(old:Merchant,d:MerchantDraft)=old.copy(
        name=if(d.name==old.name)old.name else CatalogRules.text(d.name,120,true),
        contact=if(d.contact==old.contact)old.contact else CatalogRules.text(d.contact,200),
        address=if(d.address==old.address)old.address else CatalogRules.text(d.address,200),
        commissionBps=commission(d.commissionBps),visitDay=day(d.visitDay))
    fun checkSnapshot(expected:Merchant,current:Merchant) {
        if(expected!=current)throw RuleViolation(Failure.STALE_REVISION)
    }
    fun dates(day:Int,clock:Clock=Clock.systemUTC()):List<LocalDate> {
        day(day)
        val today=LocalDate.now(clock.withZone(ZoneId.of("America/New_York")))
        return (0L..13L).map(today::plusDays).filter{it.dayOfWeek.value==day}
    }
    fun like(query:String)=CatalogRules.like(query)
}
