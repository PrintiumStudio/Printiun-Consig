package com.printium.consign.ui
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.printium.consign.domain.*

@Composable fun SalesRankingScreen(s:PlanningState,apply:(RankingFilter)->Unit,preset:(Int,Boolean)->Unit,back:()->Unit){
    val f=s.filter
    if(f==null){Text("Carregando");return}
    var query by remember(f){mutableStateOf(f.query)}
    var category by remember(f){mutableStateOf(f.category)}
    var start by remember(f){mutableStateOf(f.window.start)}
    var end by remember(f){mutableStateOf(f.window.end)}
    var includeToday by remember{mutableStateOf(false)}
    var merchant by remember(f){mutableStateOf(f.merchantId)}
    var stand by remember(f){mutableStateOf(f.standId)}
    LazyColumn(Modifier.fillMaxSize().padding(12.dp).testTag("rank-list")){
        item{Text("Ranking de vendas",style=MaterialTheme.typography.headlineSmall)
            Text("Vendas confirmadas por fim do período semanal. Receita líquida de descontos, antes de comissão e imposto.")
            Row{listOf(28,56,84).forEach{d->TextButton({preset(d,includeToday)}){Text("${d}d")}}}
            Row{Checkbox(includeToday,{includeToday=it});Text("Incluir hoje (parcial)")}
            OutlinedTextField(start,{start=it},label={Text("Início AAAA-MM-DD")});OutlinedTextField(end,{end=it},label={Text("Fim AAAA-MM-DD")})
            OutlinedTextField(query,{query=it},label={Text("SKU / nome atual")},modifier=Modifier.testTag("rank-query"))
            OutlinedTextField(category,{category=it},label={Text("Categoria atual")})
            OutlinedTextField(merchant,{merchant=it},label={Text("ID do comércio (opcional)")})
            OutlinedTextField(stand,{stand=it},label={Text("ID do expositor (opcional)")})
            Button({apply(f.copy(window=PlanningWindow(start,end),query=query,category=category,merchantId=merchant,standId=stand,page=0))}){Text("Aplicar filtros")}
            TextButton({apply(f.copy(sort=if(f.sort=="QTY")"NET" else "QTY",page=0))}){Text(if(f.sort=="QTY")"Ordenar por receita" else "Ordenar por unidades")}
            s.message?.let{Text(it)};if(s.loading)CircularProgressIndicator()
            if(s.ranks.isEmpty()&&!s.loading)Text("Dados insuficientes / nenhum resultado")
        }
        itemsIndexed(s.ranks,key={_,r->r.product.id}){i,r->
            Text("${f.page.toLong()*50+i+1}º ${r.product.sku} — ${r.product.name}");Text("Vendidas: ${r.qty} | ${ReceiptRules.money(r.netCents)}")
            Text("Central: ${r.product.centralQty} | Expositor: ${r.product.standQty}")
            Text("Distribuído global: ${r.distributedQty?.toString()?:"Não consultado"}")
            if(r.historicalLabels.isNotEmpty())Text("Snapshots de vendas: "+r.historicalLabels.joinToString("; "))
            Text(if(r.evidence.inconsistent)"Histórico inconsistente" else if(r.evidence.days==0L)"Dados insuficientes" else "${r.evidence.visits} visitas / ${r.evidence.days} dias observáveis")
            if(r.evidence.censored)Text("Possível ruptura: demanda não observada integralmente")
            HorizontalDivider()
        }
        item{Row{TextButton({apply(f.copy(page=f.page-1))},enabled=f.page>0){Text("Anterior")};TextButton({apply(f.copy(page=f.page+1))},enabled=s.ranks.size==50){Text("Próxima")};TextButton(back){Text("Voltar")}}}
    }
}
