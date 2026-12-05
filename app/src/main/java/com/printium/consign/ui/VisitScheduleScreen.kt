package com.printium.consign.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable fun VisitScheduleScreen(state:OperationsState,select:(String)->Unit,back:()->Unit,next:()->Unit,previous:()->Unit){
    Column(Modifier.fillMaxSize().padding(12.dp)){
        Text("Agenda — próximos 14 dias",style=MaterialTheme.typography.headlineSmall)
        if(state.loading)CircularProgressIndicator()
        state.message?.let{Text(it)}
        if(!state.loading&&state.schedule.isEmpty())Text("Nenhuma visita planejada")
        LazyColumn(Modifier.weight(1f)){items(state.schedule,key={it.stand.id+it.date.toString()}){v->TextButton({select(v.stand.id)}){Text(v.date.toString()+" — "+v.merchant.name+" / "+v.stand.normalizedCode)}}}
        Row{TextButton(previous){Text("Anterior")};TextButton(next){Text("Próxima")};TextButton(back){Text("Voltar")}}
    }
}
