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

@Composable fun PlanningReviewScreen(p:PlanPreview,busy:Boolean,message:String?,confirm:()->Unit,reload:()->Unit,back:()->Unit){
    var dialog by remember(p.fingerprint){mutableStateOf(false)}
    LazyColumn(Modifier.fillMaxSize().padding(12.dp).testTag("planning-review-list")){
        item{Text("Revisar "+when(p.request.kind){"REPLENISH"->"reposição";"ROTATION"->"rotação";else->"produção concluída"})
            Text("Central "+if(p.request.standId.isNotEmpty())"↔ expositor "+p.request.standId else "(produção)")
            if(p.capacity!=null)Text("Ocupação: ${p.occupied} → ${p.after} / ${p.capacity}")
            Text("Motivo: "+p.request.reason);message?.let{Text(it)}
        }
        items(p.balances,key={it.product.id}){b->Text(b.product.sku+" — "+b.product.name);Text("Retirar ${b.returned} | Entregar ${b.delivered} | Produzidas ${b.produced}");Text("Central: ${b.product.centralQty} → ${b.centralAfter}");if(p.capacity!=null)Text("Expositor: ${b.product.standQty} → ${b.standAfter}")}
        item{Button({dialog=true},enabled=!busy,modifier=Modifier.testTag("planning-confirm")){Text("Confirmar movimentação")};TextButton(reload,enabled=!busy){Text("Atualizar revisão")};TextButton(back,enabled=!busy){Text("Voltar")}}
    }
    if(dialog)AlertDialog(onDismissRequest={dialog=false},title={Text("Confirmar registro físico?")},text={Text("Confirme que as quantidades revisadas correspondem às peças efetivamente movimentadas ou prontas.")},confirmButton={TextButton({dialog=false;confirm()},enabled=!busy){Text("Confirmar")}},dismissButton={TextButton({dialog=false}){Text("Cancelar")}})
}
