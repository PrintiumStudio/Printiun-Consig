package com.printium.consign.domain
import java.time.Clock

object ReportRules{
    val kinds=listOf("EXECUTIVE","SALES","RANKING","SETTLEMENTS","CASH","STOCK","MOVEMENTS","MERCHANT")
    const val MAX_ROWS=10000
    fun bounded(n:Int){require(n in 0..MAX_ROWS)}
    fun filter(f:ReportFilter,clock:Clock){SalesRankingRules.validate(f.window,clock);require(f.merchantId.length<=160&&f.standId.length<=160&&f.category.length<=80)}
    fun visibility(kind:String,f:ReportFilter,public:Boolean){require(kind in kinds);require(!public||(kind=="MERCHANT"&&f.merchantId.isNotBlank()));require(kind!="MERCHANT"||public)}
    fun history(value:String?)=value?:"Histórico indisponível / Historical value unavailable"
    fun text(value:String?)=ReportCell(value)
    fun qty(value:Long)=ReportCell(value.toString(),true)
    fun cents(value:Long?)=ReportCell(value?.let{FinanceRules.usd(it)},true)
    fun snapshot(kind:String,f:ReportFilter,at:Long,public:Boolean,headers:List<String>,rows:List<List<ReportCell>>,notes:List<String>):ReportSnapshot{
        visibility(kind,f,public);bounded(rows.size);require(headers.isNotEmpty()&&headers.size<=24&&headers.distinct().size==headers.size)
        require(rows.all{it.size==headers.size})
        if(public)require(headers.none{it.lowercase().contains("cost")||it.lowercase().contains("margin")||it.lowercase().contains("custo")||it.lowercase().contains("margem")})
        val fields=listOf(kind,f.window.start,f.window.end,f.merchantId,f.standId,f.category,at.toString(),public.toString(),headers.size.toString())+headers+notes+rows.flatMap{r->r.flatMap{listOf(it.numeric.toString(),(it.text!=null).toString(),it.text.orEmpty())}}
        return ReportSnapshot(kind,f,at,public,headers.toList(),rows.map{it.toList()},notes.toList(),FinanceRules.fingerprint(fields))
    }
}
