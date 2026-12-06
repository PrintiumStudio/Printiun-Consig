package com.printium.consign.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.printium.consign.domain.MerchantFilter

@Composable fun MerchantListScreen(state:OperationsState,filter:(MerchantFilter)->Unit,select:(String)->Unit,create:()->Unit){
    Column(Modifier.fillMaxSize().padding(16.dp)){
        PremiumSectionTitle("Comércios")
        OutlinedTextField(state.filter.query,{filter(state.filter.copy(query=it,page=0))},label={Text("Buscar comércio")},modifier=Modifier.fillMaxWidth())
        Row{listOf("ALL" to "Todos","ACTIVE" to "Ativos","INACTIVE" to "Inativos").forEach{(key,label)->TextButton({filter(state.filter.copy(status=key,page=0))}){Text(label)}}}
        OutlinedTextField(state.filter.day.toString(),{v->v.toIntOrNull()?.takeIf{it in 0..7}?.let{filter(state.filter.copy(day=it,page=0))}},label={Text("Dia (0 todos, 1–7)")})
        Button(create){Text("Novo comércio")}
        state.message?.let{Text(it)}
        if(state.loading)CircularProgressIndicator()
        if(!state.loading&&state.merchants.isEmpty())Text("Nenhum comércio")
        LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(6.dp)){items(state.merchants,key={it.id}){m->OutlinedButton({select(m.id)},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text(m.name+" — "+if(m.active)"Ativo" else "Inativo")}}}
        Row{TextButton({filter(state.filter.copy(page=state.filter.page-1))},enabled=state.filter.page>0){Text("Anterior")};TextButton({filter(state.filter.copy(page=state.filter.page+1))},enabled=state.merchants.size==50){Text("Próxima")}}
    }
}
