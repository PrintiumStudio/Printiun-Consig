package com.printium.consign.ui
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.printium.consign.domain.*

@Composable fun ReportsScreen(s:DashboardState,preview:(String,ReportFilter,Boolean)->Unit,back:()->Unit){
    val f=s.filter?:return
    var kind by remember{mutableStateOf("EXECUTIVE")}
    var start by remember(f){mutableStateOf(f.window.start)};var end by remember(f){mutableStateOf(f.window.end)}
    var merchant by remember(f){mutableStateOf(f.merchantId)};var stand by remember(f){mutableStateOf(f.standId)};var category by remember{mutableStateOf("")}
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)){
        Text("Relatórios",style=MaterialTheme.typography.headlineSmall)
        ReportRules.kinds.forEach{k->Row{RadioButton(kind==k,{kind=k});Text(when(k){"EXECUTIVE"->"Resumo executivo";"SALES"->"Vendas";"RANKING"->"Ranking";"SETTLEMENTS"->"Acertos";"CASH"->"Caixa";"STOCK"->"Estoque";"MOVEMENTS"->"Movimentações";else->"Comércio — perfil público"})}}
        OutlinedTextField(start,{start=it},label={Text("Início")});OutlinedTextField(end,{end=it},label={Text("Fim")})
        OutlinedTextField(merchant,{merchant=it},label={Text("ID comércio")},modifier=Modifier.testTag("report-merchant"))
        OutlinedTextField(stand,{stand=it},label={Text("ID expositor")})
        if(kind in listOf("SALES","RANKING","STOCK","MOVEMENTS"))OutlinedTextField(category,{category=it},label={Text("Categoria atual")})
        Text(if(kind=="MERCHANT")"Sem custos, margens ou informações de outros comércios." else "Relatório interno, confidencial.")
        s.message?.let{Text(it)};if(s.loading)CircularProgressIndicator()
        Button({preview(kind,ReportFilter(PlanningWindow(start,end),merchant,stand,if(kind in listOf("SALES","RANKING","STOCK","MOVEMENTS"))category else ""),kind=="MERCHANT")},enabled=!s.loading&&(kind!="MERCHANT"||merchant.isNotBlank()),modifier=Modifier.testTag("report-preview")){Text("Gerar prévia")}
        TextButton(back){Text("Voltar")}
    }
}
