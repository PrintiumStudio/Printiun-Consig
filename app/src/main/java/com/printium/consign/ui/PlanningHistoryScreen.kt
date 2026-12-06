package com.printium.consign.ui
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.printium.consign.domain.*

@Composable fun PlanningHistoryScreen(s:PlanningState,detail:(String)->Unit,page:(Int)->Unit,back:()->Unit){
    LazyColumn(Modifier.fillMaxSize().padding(16.dp)){
        item{Text("Histórico de planejamento");Text("Somente movimentações confirmadas");s.message?.let{Text(it)};if(s.history.isEmpty()&&!s.loading)Text("Nenhum registro")}
        items(s.history,key={it.id}){h->TextButton({detail(h.resultRef)}){Text(h.action+" | "+ReceiptRules.date(h.timestamp)+"\n"+h.resultRef+"\n"+h.reason)}}
        item{Row{TextButton({page(s.historyPage-1)},enabled=s.historyPage>0){Text("Anterior")};TextButton({page(s.historyPage+1)},enabled=s.history.size==50){Text("Próxima")}};Text("Movimentos da referência selecionada — nomes atuais")}
        items(s.movements,key={it.id}){m->Text(m.type+" | "+m.sku+" | "+m.qty+"\n"+(m.fromLocationId?:"Produção")+" → "+(m.toLocationId?:"Saída")+"\n"+m.referenceId)}
        item{TextButton(back){Text("Voltar")}}
    }
}
