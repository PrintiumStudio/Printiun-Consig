package com.printium.consign.data

import androidx.room.withTransaction
import com.printium.consign.domain.*
import java.time.Clock

class MerchantReadRepository(private val db:ConsignDatabase,private val clock:Clock=Clock.systemUTC()){
    private val dao=db.coreDao()
    fun merchants(f:MerchantFilter=MerchantFilter()):kotlinx.coroutines.flow.Flow<List<Merchant>>{
        require(f.status in listOf("ALL","ACTIVE","INACTIVE") && f.day in 0..7 && f.page>=0)
        return dao.observeMerchants(MerchantRules.like(f.query),f.status,f.day,50,f.page.toLong()*50)
    }
    fun merchant(id:String)=dao.observeMerchant(id)
    fun stands(id:String,page:Int=0)=dao.observeStands(id,page.also{require(it>=0)}.toLong()*100)
    fun stand(id:String)=dao.observeStand(id)
    fun visits(id:String,page:Int=0)=dao.observeStandVisits(id,page.also{require(it>=0)}.toLong()*100)
    fun ledger(location:String,page:Int=0)=dao.observeStandMovements(location,page.also{require(it>=0)}.toLong()*100)
    suspend fun stock(location:String,page:Int=0)=dao.locationStock(location,page.also{require(it>=0)}.toLong()*100)
    suspend fun location(stand:String)=dao.standLocation(stand)
    suspend fun options(page:Int=0)=dao.locationOptions(page.also{require(it>=0)}.toLong()*100)
    suspend fun delivery(id:String,page:Int=0)=dao.deliveryMovements(id,page.also{require(it>=0)}.toLong()*100)
    private suspend fun option(id:String):LocationOption{
        val l=requireNotNull(dao.location(id))
        if(l.type=="CENTRAL")return LocationOption(l.id,"Central",null)
        val s=requireNotNull(dao.stand(requireNotNull(l.standId)))
        val m=requireNotNull(dao.merchant(s.merchantId))
        return LocationOption(l.id,s.normalizedCode+" — "+m.name,s.id)
    }
    suspend fun preview(from:String,to:String,page:Int=0)=db.withTransaction{
        require(from!=to && page>=0)
        val dest=option(to)
        DeliveryPreview(option(from),dest,dao.revision(from),dao.revision(to),stock(from,page),
            StandRules.total(dao.balances(to).map{it.qty}),dest.standId?.let{dao.stand(it)?.capacity})
    }
    suspend fun occupied(location:String)=StandRules.total(dao.balances(location).map{it.qty})
    suspend fun sameName(name:String,exceptId:String)=dao.sameMerchantName(name.trim(),exceptId)
    suspend fun schedule(page:Int=0):List<ScheduledVisit> = db.withTransaction {
        require(page>=0)
        dao.scheduleStandIds(page.toLong()*100).flatMap{id->
            val s=requireNotNull(dao.stand(id));val m=requireNotNull(dao.merchant(s.merchantId))
            MerchantRules.dates(m.visitDay,clock).map{ScheduledVisit(m,s,it)}
        }.sortedWith(compareBy<ScheduledVisit>{it.date}.thenBy{it.merchant.id}.thenBy{it.stand.id})
    }
}
