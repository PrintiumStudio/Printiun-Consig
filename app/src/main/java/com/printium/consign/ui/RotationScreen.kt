package com.printium.consign.ui
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import com.printium.consign.domain.*

@Composable fun RotationScreen(s:PlanningState,preview:(PlanRequest)->Unit,back:()->Unit){
    val snap=s.snapshot
    if(snap==null){Text(s.message?:"Carregando");return}
    val returns=remember(snap.stand.id){mutableStateMapOf<String,String>()};val deliveries=remember(snap.stand.id){mutableStateMapOf<String,String>()}
    var reason by remember{mutableStateOf("")};var query by remember{mutableStateOf("")};var error by remember{mutableStateOf(false)}
    val enabled=!snap.open&&snap.stand.active&&snap.merchant.active&&!s.loading&&!s.busy
    LazyColumn(Modifier.fillMaxSize().padding(12.dp).testTag("rotation-list")){
        item{Text("Rotação — "+snap.stand.normalizedCode);Text("Retirar e substituir fisicamente; não é venda.");Text("Ocupação ${snap.occupied}/${snap.stand.capacity}")
            if(snap.open)Text("Visita aberta — bloqueado");s.message?.let{Text(it)};if(error)Text("Confira as quantidades.")
            Text("Candidatos à retirada")
        }
        items(s.candidates,key={it.product.id}){c->
            val p=c.product;Text(p.sku+" | "+p.standQty+" no expositor")
            Text(when(c.reason){"INACTIVE"->"Inativo";"SLOW"->"Sem giro observado";"INSUFFICIENT"->"Observar mais";else->"Vendas observadas"})
            Text("${c.evidence.sold} vendas / ${c.evidence.days} dias")
            OutlinedTextField(returns[p.id].orEmpty(),{returns[p.id]=it},label={Text("Retirar")},enabled=enabled,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number))
        }
        item{Text("Substitutos ativos — histórico local, ou escolha manual");OutlinedTextField(query,{query=it},label={Text("Buscar substituto")})}
        items(snap.products.filter{it.active&&it.centralQty>0&&(it.sku.contains(query,true)||it.name.contains(query,true))}.sortedWith(compareByDescending<PlanningProduct>{snap.demand[it.id]?.sold?:0}.thenBy{it.sku}),key={"delivery-"+it.id}){p->
            Text(p.sku+" | Central "+p.centralQty+" | Vendas locais "+(snap.demand[p.id]?.sold?.toString()?:"sem evidência"))
            OutlinedTextField(deliveries[p.id].orEmpty(),{deliveries[p.id]=it},label={Text("Entregar")},enabled=enabled,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number))
        }
        item{OutlinedTextField(reason,{reason=it},label={Text("Motivo da rotação")})
            Button(
                onClick={
                    try {
                        val returned=returns.filterValues{it.isNotBlank()&&it!="0"}
                            .map{TransferLine(it.key,it.value.toLong())}
                        val delivered=deliveries.filterValues{it.isNotBlank()&&it!="0"}
                            .map{TransferLine(it.key,it.value.toLong())}
                        RotationRules.lines(returned,delivered)
                        preview(PlanRequest("ROTATION",snap.stand.id,snap.window,
                            returns=returned,deliveries=delivered,reason=reason))
                        error=false
                    } catch(_:Exception) {
                        error=true
                    }
                },
                enabled=enabled&&reason.isNotBlank()
            ){Text("Revisar rotação")}
            TextButton(back){Text("Voltar")}
        }
    }
}
