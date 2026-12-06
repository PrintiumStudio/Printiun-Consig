package com.printium.consign.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.printium.consign.data.Visit
import java.time.LocalDate

@Composable fun StandDetailScreen(state:OperationsState,edit:()->Unit,activate:(Boolean)->Unit,open:(String,String)->Unit,cancel:(Visit,String)->Unit,refresh:(Visit,String)->Unit,back:()->Unit,nextPage:()->Unit,previousPage:()->Unit,settlement:(String)->Unit={},planning:(String)->Unit={},importXml:(()->Unit)?=null){
    val s=state.stand
    if(s==null){Text(state.message?:"Carregando expositor");return}
    var start by rememberSaveable(s.id){mutableStateOf(LocalDate.now().minusDays(6).toString())}
    var end by rememberSaveable(s.id){mutableStateOf(LocalDate.now().toString())}
    var reason by rememberSaveable(s.id){mutableStateOf("")}
    var refreshCandidate by remember{mutableStateOf<Visit?>(null)}
    LazyColumn(Modifier.fillMaxSize().padding(16.dp).testTag("stand-list")){
        item{PremiumSectionTitle(s.normalizedCode);Text("Capacidade: "+s.capacity);Text("Ocupação: "+state.occupied);Text("Vagas: "+(s.capacity-state.occupied));Text(if(s.active)"Ativo" else "Inativo")
            Row{TextButton(edit,enabled=!state.busy){Text("Editar")};TextButton({activate(!s.active)},enabled=!state.busy){Text(if(s.active)"Inativar" else "Reativar")}}
            TextButton({planning(s.id)},enabled=s.active&&!state.busy){Text("Planejar reposição / rotação")}
            if(importXml!=null)TextButton(importXml,enabled=s.active&&!state.busy&&state.occupied==0L,modifier=Modifier.testTag("stand-import-xml")){Text("Importar inventário XML")}
            state.message?.let{Text(it)}
            Text("Estoque por SKU")}
        items(state.stock.size){i->val row=state.stock[i];Text(row.skuNormalized+" — "+row.qty)}
        item{Text("Visitas");OutlinedTextField(start,{start=it},label={Text("Início AAAA-MM-DD")});OutlinedTextField(end,{end=it},label={Text("Fim AAAA-MM-DD")});Button({open(start,end)},enabled=s.active&&!state.busy){Text("Abrir visita")};OutlinedTextField(reason,{reason=it},label={Text("Motivo de cancelamento/recontagem")})}
        items(state.visits.size){i->val v=state.visits[i];Text(v.periodStart+" — "+v.periodEnd+" "+v.status);TextButton({settlement(v.id)},enabled=!state.busy){Text("Contagem / acerto")};if(v.status=="OPEN")Row{TextButton({cancel(v,reason)},enabled=!state.busy&&reason.isNotBlank()){Text("Cancelar visita")};TextButton({refreshCandidate=v},enabled=!state.busy&&reason.isNotBlank()){Text("Atualizar contagem")}}}
        item{Text("Movimentações")}
        items(state.ledger.size){i->val l=state.ledger[i];Text(l.type+" "+l.qty+" — "+l.reason+"\nReferência: "+l.referenceId)}
        item{Row{TextButton(previousPage){Text("Anterior")};TextButton(nextPage,enabled=maxOf(state.ledger.size,state.stock.size,state.visits.size)==100){Text("Próxima")};TextButton(back){Text("Voltar")}}}
    }
    refreshCandidate?.let{v->AlertDialog(onDismissRequest={refreshCandidate=null},title={Text("Atualizar contagem?")},text={Text("A atualização usa o estoque atual e substitui o rascunho anterior.")},confirmButton={TextButton({refreshCandidate=null;refresh(v,reason)},enabled=!state.busy){Text("Confirmar atualização")}},dismissButton={TextButton({refreshCandidate=null}){Text("Cancelar")}})}
}
