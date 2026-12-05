package com.printium.consign.domain
import com.printium.consign.data.Payment
import java.security.MessageDigest
import java.util.Locale

object FinanceRules{
    const val MAX_ROWS=10000
    val methods=setOf("CASH","CHECK","ZELLE","VENMO","CARD","OTHER")
    fun bounded(size:Int){require(size in 0..MAX_ROWS)}
    fun fingerprint(fields:List<String>):String=MessageDigest.getInstance("SHA-256").digest(fields.joinToString(""){"${it.length}:$it"}.toByteArray(Charsets.UTF_8)).joinToString(""){"%02x".format(Locale.ROOT,it.toInt() and 255)}
    fun verify(expected:String,actual:String){if(expected!=actual)throw RuleViolation(Failure.STALE_REVISION)}
    fun received(rows:List<Payment>):Long{
        bounded(rows.size)
        val originals=rows.filter{it.reversalOf==null}.associateBy{it.id}
        val reversed=rows.mapNotNull{it.reversalOf}
        require(reversed.distinct().size==reversed.size && rows.all{it.amountCents>0})
        rows.filter{it.reversalOf!=null}.forEach{r->require(originals[r.reversalOf]?.amountCents==r.amountCents)}
        return originals.values.filter{it.id !in reversed}.fold(0L){a,b->Money.add(a,b.amountCents)}
    }
    fun status(status:String,due:Long,received:Long):String{
        require(due>=0&&received>=0)
        return when{status=="REVERSED"->"REVERSED";received>due->"OVERPAID";received==due->"PAID";received==0L->"UNPAID";else->"PARTIAL"}
    }
    fun payment(amount:Long,method:String,reference:String,balance:Long,allowExcess:Boolean){
        CatalogRules.cents(amount);require(amount>0&&method in methods);CatalogRules.text(reference,200)
        if(amount>balance&&!allowExcess)throw RuleViolation(Failure.EXCESS_CONFIRMATION)
    }
    fun margin(t:SettlementRules.Totals)=t.productionCost?.let{Money.subtract(t.due,it)}
    fun usd(cents:Long)=java.math.BigDecimal.valueOf(cents,2).toPlainString()
}
