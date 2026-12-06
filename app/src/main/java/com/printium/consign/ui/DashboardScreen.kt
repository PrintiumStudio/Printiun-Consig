package com.printium.consign.ui
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.printium.consign.domain.*

@Composable fun DashboardScreen(s:DashboardState,apply:(ReportFilter)->Unit,preset:(Int,Boolean)->Unit,reports:()->Unit,backup:()->Unit,filtersInitiallyExpanded:Boolean=true){
    var filtersExpanded by androidx.compose.runtime.saveable.rememberSaveable{mutableStateOf(filtersInitiallyExpanded)}
    val f=s.filter
    var start by remember(f){mutableStateOf(f?.window?.start.orEmpty())}
    var end by remember(f){mutableStateOf(f?.window?.end.orEmpty())}
    var merchant by remember(f){mutableStateOf(f?.merchantId.orEmpty())}
    var stand by remember(f){mutableStateOf(f?.standId.orEmpty())}
    var today by remember{mutableStateOf(false)}
    val d=s.dashboard
    LazyColumn(Modifier.fillMaxSize().padding(12.dp).testTag("dashboard-list")){
        item{
            Surface(color=ConsigniumForest,contentColor=androidx.compose.ui.graphics.Color.White,shape=MaterialTheme.shapes.large,modifier=Modifier.fillMaxWidth()){
                Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
                    Text("Painel executivo",style=MaterialTheme.typography.headlineSmall)
                    Text(androidx.compose.ui.res.stringResource(com.printium.consign.R.string.brand_subtitle),color=ConsigniumGold,style=MaterialTheme.typography.bodyMedium)
                }
            }
            Row{Button(reports){Text("Relatórios")};Spacer(Modifier.width(8.dp));Button(backup){Text("Backup")}}
            TextButton({filtersExpanded=!filtersExpanded},modifier=Modifier.testTag("dashboard-filters")){Text(if(filtersExpanded)"Ocultar filtros" else "Filtros avançados")}
            if(filtersExpanded){
            Row{listOf(7,28,56,84).forEach{days->TextButton({preset(days,today)}){Text("${days}d")}}}
            Row{Checkbox(today,{today=it});Text("Incluir hoje (parcial)")}
            OutlinedTextField(start,{start=it},label={Text("Início AAAA-MM-DD")})
            OutlinedTextField(end,{end=it},label={Text("Fim AAAA-MM-DD")})
            OutlinedTextField(merchant,{merchant=it},label={Text("ID comércio (opcional)")})
            OutlinedTextField(stand,{stand=it},label={Text("ID expositor (opcional)")})
            Button({apply(ReportFilter(PlanningWindow(start,end),merchant,stand))},enabled=!s.loading,modifier=Modifier.testTag("dashboard-apply")){Text("Aplicar filtros")}
            }
            s.message?.let{Text(it)};if(s.loading)CircularProgressIndicator()
        }
        if(d!=null){
            item{
                val t=d.totals;Text("Capturado: "+ReceiptRules.date(d.capturedAt));Text("Vendas por fim do período semanal: ${d.filter.window.start} — ${d.filter.window.end}")
                Text("Vendas líquidas: "+ReceiptRules.money(t.net),style=MaterialTheme.typography.titleLarge);Text("Peças vendidas: "+t.qty)
                Text("Bruto "+ReceiptRules.money(t.gross)+" | Descontos "+ReceiptRules.money(t.discounts))
                Text("Comissão: "+ReceiptRules.money(t.commission)+" | Tax separado: "+ReceiptRules.money(t.tax))
                Text("Printium original: "+ReceiptRules.money(t.due));Text("Recebido dos acertos (inclusive fora da janela): "+ReceiptRules.money(t.received))
                Text("Saldo positivo: "+ReceiptRules.money(t.outstanding)+" | Excesso: "+ReceiptRules.money(t.excess))
                Text("Sem pagamento ${t.unpaid} | Parcial ${t.partial} | Pago ${t.paid} | Excesso ${t.overpaid}")
                Text("Custo vendido: "+(t.cost?.let(ReceiptRules::money)?:"Indisponível (${t.unknownCost} linhas)"))
                Text("Margem interna antes de despesas: "+(t.cost?.let{ReceiptRules.money(Money.subtract(t.due,it))}?:"Indisponível"))
                HorizontalDivider();Text("Caixa pela data do lançamento")
                Text("Recebimentos "+ReceiptRules.money(d.cash.receipts)+" | Estornos "+ReceiptRules.money(d.cash.reversals));Text("Caixa líquido "+ReceiptRules.money(d.cash.net))
                HorizontalDivider();Text("Estoque atual — central global; expositores conforme filtro")
                Text("Central ${d.stock.central} | Distribuído ${d.stock.distributed} | Inativos ${d.stock.inactive}")
                val total=Money.add(d.stock.central,d.stock.distributed)
                if(total>0)LinearProgressIndicator(progress={d.stock.central.toDouble().div(total).toFloat()},modifier=Modifier.fillMaxWidth())
                Text("Catálogo ativo ${d.activeProducts} | Comércios ${d.merchants} | Expositores ${d.stands}")
                Text("Alertas: ${d.stock.low} abaixo/no limiar | ${d.stock.fullStands} cheios | ${d.openVisits} visitas abertas")
                Text("Vendas semanais — USD")
            }
            items(d.weekly,key={it.week}){w->Text(w.week+" | "+ReceiptRules.money(w.net));val max=d.weekly.maxOfOrNull{it.net}?:0;if(max>0)LinearProgressIndicator(progress={w.net.toDouble().div(max).toFloat()},modifier=Modifier.fillMaxWidth())}
            item{Text("Top 10 por unidades")}
            items(d.top,key={it.id}){r->Text(r.sku+" — "+r.name+" | "+r.qty+" | "+ReceiptRules.money(r.net))}
        }
    }
}
