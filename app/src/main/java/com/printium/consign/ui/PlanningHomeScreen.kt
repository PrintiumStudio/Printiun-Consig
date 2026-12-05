package com.printium.consign.ui
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.printium.consign.domain.*

@Composable fun PlanningHomeScreen(s:PlanningState,rank:()->Unit,select:(String)->Unit,production:()->Unit,history:()->Unit,page:(Int)->Unit,discard:()->Unit,back:()->Unit){
    var discardConfirm by remember{mutableStateOf(false)}
    LazyColumn(Modifier.fillMaxSize().padding(12.dp)){
        item{Text("Planejamento inteligente",style=MaterialTheme.typography.headlineSmall);Text("Sugestões locais. Nenhuma movimentação automática.");s.message?.let{Text(it)}
            if(s.pending!=null)TextButton({discardConfirm=true},enabled=!s.busy){Text("Resolver intenção pendente")}
            Button(rank,enabled=!s.busy){Text("Ranking de vendas")}
            Button(production,enabled=!s.busy){Text("Planejar / registrar produção")}
            Button(history,enabled=!s.busy){Text("Histórico")}
            Text("Escolha um expositor para reposição ou rotação")
            if(s.loading)CircularProgressIndicator()
            if(!s.loading&&s.stands.isEmpty())Text("Nenhum expositor ativo")
        }
        items(s.stands,key={it.id}){stand->TextButton({select(stand.id)},enabled=!s.busy){Text(stand.label+" | "+stand.capacity+" peças"+if(stand.open)" — visita aberta" else "")}}
        item{Row{TextButton({page(s.standPage-1)},enabled=s.standPage>0){Text("Anterior")};TextButton({page(s.standPage+1)},enabled=s.stands.size==50){Text("Próxima")};TextButton(back){Text("Voltar")}}}
    }
    if(discardConfirm)AlertDialog(onDismissRequest={discardConfirm=false},title={Text("Resolver intenção anterior?")},text={Text("O histórico será consultado. Uma intenção não executada será descartada; um registro confirmado não será apagado.")},confirmButton={TextButton({discardConfirm=false;discard()}){Text("Confirmar")}},dismissButton={TextButton({discardConfirm=false}){Text("Cancelar")}})
}
