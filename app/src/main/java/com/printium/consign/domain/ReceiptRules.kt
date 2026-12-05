package com.printium.consign.domain
import java.time.Instant
import java.time.ZoneId
object ReceiptRules{
    fun money(cents:Long)="USD "+FinanceRules.usd(cents)
    fun date(time:Long)=Instant.ofEpochMilli(time).atZone(ZoneId.of("America/New_York")).toString()
    fun filename(r:ReceiptSnapshot)="PRINTIUM-"+r.id.replace(Regex("[^A-Za-z0-9_-]"),"_").take(80)+"-"+r.issuedAt+".pdf"
    fun lines(r:ReceiptSnapshot):List<String>{
        FinanceRules.bounded(r.sales.size);FinanceRules.bounded(r.payments.size)
        return buildList{
            add("PRINTIUM 3D CONSIGN")
            add("Comprovante de acerto / Settlement receipt")
            add("Não é nota fiscal / Not a tax invoice")
            add("ID: "+r.id)
            add("Comércio / Merchant: "+(r.merchantName?:"Nome histórico indisponível / Historical name unavailable"))
            add("Expositor / Stand: "+(r.standCode?:"Código histórico indisponível / Historical code unavailable"))
            add("Período / Period: "+r.start+" — "+r.end)
            add("Confirmado / Confirmed: "+date(r.confirmedAt))
            add("Emitido / Issued: "+date(r.issuedAt))
            add(if(r.status=="REVERSED")"CANCELADO / VOID — não cobrar / do not collect" else "Confirmado / Confirmed")
            add("Vendas / Sales")
            r.sales.forEach{s->add(s.sku+" — "+s.name);add("Qtd / Qty: "+s.qty+" | Unit: "+money(s.price)+" | Desconto / Discount: "+money(s.discount)+" | Líquido / Net: "+money(s.net))}
            add("Bruto / Gross: "+money(r.gross))
            add("Descontos / Discounts: "+money(r.discount))
            add("Líquido / Net: "+money(Money.net(r.gross,r.discount)))
            add("Imposto separado / Tax separate: "+money(r.tax))
            add("Comissão / Commission ("+FinanceRules.usd(r.bps.toLong())+"%): "+money(r.commission))
            add("Printium a receber / Printium due (original): "+money(r.due))
            add("Pagamentos / Payments")
            r.payments.forEach{p->add((if(p.reversedOriginal==null)"Recebimento / Receipt" else "Estorno / Reversal")+" "+money(p.amount)+" | "+p.method+" | "+date(p.timestamp));add("ID: "+p.id);p.reversedOriginal?.let{add("Original: "+it)}}
            add("Recebido líquido / Net received: "+money(r.received))
            add(if(r.balance<0)"Excesso / Overpaid: "+money(Math.negateExact(r.balance)) else "Saldo / Balance: "+money(r.balance))
            add("Estado na emissão / Status at issuance")
            add("Registro manual; não comprova transferência bancária / Manual record; not bank transfer evidence")
        }
    }
    fun wrap(text:String,max:Int):List<String>{
        require(max>0)
        return text.split('\n').flatMap{line->if(line.isEmpty())listOf("")else line.chunked(max)}
    }
    fun pages(lines:List<String>,rows:Int=43):List<List<String>>{
        require(rows>0);val result=lines.flatMap{wrap(it,72)}.chunked(rows)
        require(result.size in 1..100);return result
    }
}
