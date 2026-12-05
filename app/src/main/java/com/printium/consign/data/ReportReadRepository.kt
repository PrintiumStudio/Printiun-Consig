package com.printium.consign.data
import androidx.room.withTransaction
import com.printium.consign.domain.*
import java.time.Clock

class ReportReadRepository(private val db:ConsignDatabase,private val clock:Clock=Clock.systemUTC()){
    private val dao=db.coreDao()
    fun defaultFilter(days:Int=28,includeToday:Boolean=false)=ReportFilter(DashboardRules.window(days,clock,includeToday))
    private fun <T> limit(rows:List<T>)=rows.also{ReportRules.bounded(it.size)}
    private data class Data(val settlements:List<FinanceReportRow>,val sales:List<ReportSale>,val cash:List<ReportPayment>,val stock:List<InventoryReportRow>,val stands:List<StandReport>,val merchants:Int)
    private suspend fun data(f:ReportFilter):Data{
        ReportRules.filter(f,clock)
        val sets=limit(dao.reportSettlements(f.window.start,f.window.end,f.merchantId,f.standId))
        val sales=limit(dao.reportSales(f.window.start,f.window.end,f.merchantId,f.standId)).groupBy{it.settlementId}
        val pays=limit(dao.reportCohortPayments(f.window.start,f.window.end,f.merchantId,f.standId)).groupBy{it.settlementId}
        val rows=sets.map{DashboardRules.reconcile(it,sales[it.id].orEmpty(),pays[it.id].orEmpty())}
        val ids=rows.filter{DashboardRules.cohort(it.settlement,f.window)}.map{it.settlement.id}.toSet()
        val (start,end)=DashboardRules.bounds(f.window)
        return Data(rows,sales.filterKeys{it in ids}.values.flatten().filter{f.category.isEmpty()||it.category==f.category},limit(dao.reportCash(start,end,f.merchantId,f.standId)),limit(dao.reportInventory(f.category,f.merchantId,f.standId)),limit(dao.reportStands(f.merchantId,f.standId)),dao.reportMerchantCount(f.merchantId))
    }
    private fun dashboard(f:ReportFilter,d:Data,at:Long):DashboardSnapshot{
        val (a,b)=DashboardRules.bounds(f.window)
        return DashboardSnapshot(f,at,DashboardRules.totals(d.settlements),DashboardRules.cash(d.cash,a,b),DashboardRules.stock(d.stock,d.stands),d.merchants,d.stands.count{it.active},d.stock.count{it.central&&it.active},d.stands.sumOf{it.openVisits},DashboardRules.weekly(d.settlements),DashboardRules.ranking(d.sales).take(10))
    }
    suspend fun dashboard(f:ReportFilter)=db.withTransaction{val d=data(f);dashboard(f,d,clock.millis())}
    suspend fun report(kind:String,f:ReportFilter,public:Boolean=false):ReportSnapshot=db.withTransaction{
        ReportRules.visibility(kind,f,public);val d=data(f);val at=clock.millis();val dash=dashboard(f,d,at)
        val notes=mutableListOf("USD | Período / Period: "+f.window.start+" — "+f.window.end,"Emissão / Issued: "+ReceiptRules.date(at),"Vendas atribuídas ao fim do acerto semanal; caixa pela data do pagamento.","Estoque atual; comissão/saldo por acerto, não por categoria.","Não é nota fiscal / Not a tax invoice")
        if(public)notes.add("Comércio / Merchant: "+f.merchantId) else notes.add("Interno — confidencial")
        fun t(s:String?)=ReportRules.text(s)
        fun q(n:Long)=ReportRules.qty(n)
        fun m(n:Long?)=ReportRules.cents(n)
        val header:List<String>;val rows:List<List<ReportCell>>
        when(kind){
            "SALES"->{header=listOf("Acerto","SKU","Nome histórico","Qtd","Unit USD","Desconto USD","Líquido USD","Custo unit USD");rows=d.sales.map{listOf(t(it.settlementId),t(it.skuSnapshot),t(it.nameSnapshot),q(it.qty),m(it.priceCents),m(it.discountCents),m(it.netCents),m(it.costCents))}}
            "RANKING"->{header=listOf("SKU","Nome histórico","Qtd","Líquido USD");rows=DashboardRules.ranking(d.sales).map{listOf(t(it.sku),t(it.name),q(it.qty),m(it.net))}}
            "SETTLEMENTS","MERCHANT"->{
                require(f.category.isEmpty()){"Finance reports cannot be filtered by category"}
                val common=listOf("ID","Comércio / Merchant","Expositor / Stand","Início / Start","Fim / End","Status","Qtd / Qty","Bruto USD / Gross","Desconto USD / Discount","Líquido USD / Net","Tax USD","Comissão USD / Commission","Printium USD / Due","Recebido USD / Received","Saldo USD / Balance")
                header=if(public)common else common+listOf("Custo USD","Margem USD")
                rows=d.settlements.map{r->val s=r.settlement
                    val commonRow=listOf(t(s.id),t(ReportRules.history(s.merchantNameSnapshot)),t(ReportRules.history(s.standCodeSnapshot)),t(s.periodStart),t(s.periodEnd),t(s.status),q(r.qty),m(s.grossCents),m(s.adjustmentCents),m(r.net),m(s.taxCents),m(s.commissionCents),m(s.printiumDueCents),m(r.received),m(r.balance))
                    if(public)commonRow else commonRow+listOf(m(r.cost),m(r.cost?.let{Money.subtract(s.printiumDueCents,it)}))
                }
            }
            "CASH"->{require(f.category.isEmpty());header=listOf("Acerto","Data NY","Tipo","Método","USD");rows=d.cash.map{listOf(t(it.settlementId),t(ReceiptRules.date(it.paidAt)),t(if(it.reversalOf==null)"RECEIPT" else "REVERSAL"),t(it.method),m(if(it.reversalOf==null)it.amountCents else Math.negateExact(it.amountCents)))}}
            "STOCK"->{header=listOf("Local atual","SKU","Nome atual","Qtd","Ativo","Limiar");rows=d.stock.map{listOf(t(it.label),t(it.sku),t(it.name),q(it.qty),t(it.active.toString()),it.threshold?.let(::q)?:t(null))}}
            "MOVEMENTS"->{val(a,b)=DashboardRules.bounds(f.window);header=listOf("Referência","Data NY","SKU atual","Tipo","Qtd","Origem","Destino");rows=limit(dao.reportMovements(a,b,f.merchantId,f.standId,f.category)).map{listOf(t(it.referenceId),t(ReceiptRules.date(it.occurredAt)),t(it.sku),t(it.type),q(it.qty),t(it.source),t(it.destination))}}
            else->{require(f.category.isEmpty());header=listOf("Indicador","Unidade","Valor");val a=dash.totals;val c=dash.cash;val s=dash.stock
                rows=listOf("Vendidas" to q(a.qty),"Bruto" to m(a.gross),"Descontos" to m(a.discounts),"Líquido" to m(a.net),"Tax separado" to m(a.tax),"Comissão" to m(a.commission),"Printium original" to m(a.due),"Recebido coorte" to m(a.received),"Saldo a receber" to m(a.outstanding),"Excesso" to m(a.excess),"Custo vendido" to m(a.cost),"Margem interna" to m(a.cost?.let{Money.subtract(a.due,it)}),"Caixa líquido" to m(c.net),"Central" to q(s.central),"Distribuído" to q(s.distributed)).map{(k,v)->listOf(t(k),t(if(k in listOf("Vendidas","Central","Distribuído"))"peças" else "USD"),v)}
            }
        }
        ReportRules.snapshot(kind,f,at,public,header,rows,notes)
    }
}
