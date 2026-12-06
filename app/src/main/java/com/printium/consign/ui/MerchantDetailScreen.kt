package com.printium.consign.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.printium.consign.domain.MerchantRules

@Composable fun MerchantDetailScreen(state:OperationsState,edit:()->Unit,activate:(Boolean)->Unit,newStand:()->Unit,select:(String)->Unit,back:()->Unit,nextPage:()->Unit,previousPage:()->Unit){
    val m=state.merchant
    if(m==null){Text(state.message?:"Carregando comércio");return}
    Column(Modifier.fillMaxSize().padding(16.dp)){
        PremiumSectionTitle(m.name)
        Text(m.contact);Text(m.address);Text("Comissão: "+m.commissionBps/100+"."+ (m.commissionBps%100).toString().padStart(2,'0')+"%")
        Text("Próxima visita: "+MerchantRules.dates(m.visitDay).first())
        Text(if(m.active)"Ativo" else "Inativo")
        Row{TextButton(edit,enabled=!state.busy){Text("Editar")};TextButton({activate(!m.active)},enabled=!state.busy){Text(if(m.active)"Inativar" else "Reativar")}}
        Button(newStand,enabled=m.active&&!state.busy){Text("Novo expositor")}
        state.message?.let{Text(it)}
        LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(6.dp)){items(state.stands,key={it.id}){s->OutlinedButton({select(s.id)},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text(s.normalizedCode+" — capacidade "+s.capacity)}}}
        Row{TextButton(previousPage){Text("Anterior")};TextButton(nextPage,enabled=state.stands.size==100){Text("Próxima")};TextButton(back){Text("Voltar")}}
    }
}
