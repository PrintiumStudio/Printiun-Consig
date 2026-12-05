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

@Composable fun SettlementListScreen(state:FinanceState,filter:(FinanceFilter)->Unit,select:(String)->Unit,discard:()->Unit,back:()->Unit){
    var start by remember(state.filter.start){mutableStateOf(state.filter.start)}
    var end by remember(state.filter.end){mutableStateOf(state.filter.end)}
    Column(Modifier.fillMaxSize().padding(12.dp)){
        Text("Acertos semanais",style=MaterialTheme.typography.headlineSmall)
        OutlinedTextField(state.filter.query,{filter(state.filter.copy(query=it,page=0))},label={Text("Buscar comércio ou expositor")},modifier=Modifier.fillMaxWidth().testTag("finance-search"))
        var expanded by remember{mutableStateOf(false)}
        Box{TextButton({expanded=true}){Text("Status: "+state.filter.status)}
            DropdownMenu(expanded,{expanded=false}){listOf("ALL","OPEN","CLOSED","CANCELLED","REVERSED").forEach{v->DropdownMenuItem(text={Text(v)},onClick={expanded=false;filter(state.filter.copy(status=v,page=0))})}}}
        Row{OutlinedTextField(start,{start=it},label={Text("Início")},modifier=Modifier.weight(1f));OutlinedTextField(end,{end=it},label={Text("Fim")},modifier=Modifier.weight(1f))}
        TextButton({filter(state.filter.copy(start=start,end=end,page=0))}){Text("Aplicar período")}
        state.message?.let{Text(it)}
        if(state.pending!=null)TextButton(discard,enabled=!state.busy){Text("Resolver ou descartar intenção pendente")}
        if(state.loading)CircularProgressIndicator()
        if(!state.loading&&state.visits.isEmpty())Text("Nenhum acerto encontrado")
        LazyColumn(Modifier.weight(1f)){items(state.visits,key={it.id}){v->TextButton({select(v.id)}){Text(v.merchantName+" / "+v.standCode+"\n"+v.periodStart+" — "+v.periodEnd+" | "+v.status)}}}
        Row{TextButton({filter(state.filter.copy(page=state.filter.page-1))},enabled=state.filter.page>0){Text("Anterior")};TextButton({filter(state.filter.copy(page=state.filter.page+1))},enabled=state.visits.size==50){Text("Próxima")};TextButton(back){Text("Voltar")}}
    }
}
