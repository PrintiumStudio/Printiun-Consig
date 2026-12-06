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

@Composable fun ReplenishmentScreen(s:PlanningState,recalculate:(Int,Int,Map<String,Long>)->Unit,preview:(PlanRequest)->Unit,rotate:()->Unit,back:()->Unit,importXml:(()->Unit)?=null){
    val snap=s.snapshot
    if(snap==null){Text(s.message?:"Carregando expositor");return}
    var horizon by remember(snap.stand.id,s.horizon){mutableStateOf(s.horizon.toString())}
    var buffer by remember(snap.stand.id,s.buffer){mutableStateOf(s.buffer.toString())}
    val targets=remember(snap.stand.id,s.targets){mutableStateMapOf<String,String>().apply{s.targets.forEach{(k,v)->put(k,v.toString())}}}
    val quantities=remember(s.replenishment){mutableStateMapOf<String,String>().apply{s.replenishment.filter{it.proposed>0}.take(100).forEach{put(it.product.id,it.proposed.toString())}}}
    var reason by remember(snap.stand.id){mutableStateOf("")}
    var query by remember{mutableStateOf("")}
    var error by remember{mutableStateOf(false)}
    val enabled=!s.busy&&!s.loading&&!snap.open&&snap.stand.active&&snap.merchant.active
    val dirty=horizon!=s.horizon.toString()||buffer!=s.buffer.toString()||targets.filterValues{it.isNotBlank()}!=s.targets.mapValues{it.value.toString()}
    LazyColumn(Modifier.fillMaxSize().padding(16.dp).testTag("replenish-list")){
        item{Text("Reposição — "+snap.stand.normalizedCode);Text("Ocupação ${snap.occupied}/${snap.stand.capacity} | Vagas ${snap.stand.capacity-snap.occupied}");Text(snap.window.start+" — "+snap.window.end)
            if(snap.open)Text("Visita aberta — movimentações bloqueadas")
            OutlinedTextField(horizon,{horizon=it},label={Text("Horizonte em dias (1–28)")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number))
            OutlinedTextField(buffer,{buffer=it},label={Text("Segurança (%)")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number))
            Button({try{recalculate(horizon.toInt(),buffer.toInt(),targets.filterValues{it.isNotBlank()}.mapValues{it.value.toLong()});error=false}catch(_:Exception){error=true}},enabled=!s.loading){Text("Recalcular")}
            if(importXml!=null)TextButton(importXml,enabled=enabled&&!dirty,modifier=Modifier.testTag("replenish-import-xml")){Text("Importar reposição XML")}
            TextButton(rotate){Text("Rotação de produtos")}
            OutlinedTextField(query,{query=it},label={Text("Buscar SKU / nome")})
            if(error)Text("Confira os valores.");s.message?.let{Text(it)}
        }
        items(s.replenishment.filter{it.product.sku.contains(query,true)||it.product.name.contains(query,true)},key={it.product.id}){r->
            val id=r.product.id
            Text(r.product.sku+" — "+r.product.name);Text("No expositor: ${r.product.standQty} | Central: ${r.product.centralQty}")
            Text("Meta: ${r.target?.toString()?:"Dados insuficientes"} | Necessidade: ${r.need} | Sugestão: ${r.proposed}")
            Text("Falta de espaço: ${r.spaceShortage} | Falta central: ${r.centralShortage}")
            if(r.thresholdWarning)Text("Atenção: estoque central no limite de reposição")
            if(r.evidence.censored)Text("Possível ruptura; estimativa indicativa")
            OutlinedTextField(targets[id].orEmpty(),{targets[id]=it},label={Text("Meta manual (opcional)")},modifier=Modifier.testTag("target-"+id),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number))
            OutlinedTextField(quantities[id].orEmpty(),{quantities[id]=it},label={Text("Quantidade a entregar")},modifier=Modifier.testTag("delivery-"+id),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),enabled=enabled)
            HorizontalDivider()
        }
        item{OutlinedTextField(reason,{reason=it},label={Text("Motivo")})
            Button({try{val lines=quantities.filterValues{it.isNotBlank()&&it!="0"}.map{TransferLine(it.key,it.value.toLong())};preview(PlanRequest("REPLENISH",snap.stand.id,snap.window,s.horizon,s.buffer,s.targets,deliveries=lines,reason=reason));error=false}catch(_:Exception){error=true}},enabled=enabled&&!dirty&&reason.isNotBlank(),modifier=Modifier.testTag("replenish-preview")){Text("Revisar entrega")}
            TextButton(back){Text("Voltar")}
        }
    }
}
