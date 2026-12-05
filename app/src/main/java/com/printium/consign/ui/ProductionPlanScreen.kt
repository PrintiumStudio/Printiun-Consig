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

@Composable fun ProductionPlanScreen(s:PlanningState,calculate:(List<String>,Int,Int,Map<String,Long>)->Unit,page:(Int)->Unit,preview:(PlanRequest)->Unit,back:()->Unit){
    val selected=remember{mutableStateMapOf<String,Boolean>()}
    val reserves=remember{mutableStateMapOf<String,String>()}
    val actual=remember{mutableStateMapOf<String,String>()}
    val minutes=remember{mutableStateMapOf<String,String>()}
    val grams=remember{mutableStateMapOf<String,String>()}
    fun estimate(l:ProductionNeed):ProductionEstimate?=runCatching{ProductionRules.estimates(l.produce,minutes[l.productId]?.takeIf{it.isNotBlank()}?.toLong(),grams[l.productId]?.takeIf{it.isNotBlank()}?.let{java.math.BigDecimal(it.replace(",","." )).movePointRight(1).longValueExact()})}.getOrNull()
    var horizon by remember{mutableStateOf("7")};var buffer by remember{mutableStateOf("20")};var reason by remember{mutableStateOf("")}
    var query by remember{mutableStateOf("")};var error by remember{mutableStateOf(false)}
    LazyColumn(Modifier.fillMaxSize().padding(12.dp).testTag("production-list")){
        item{Text("Planejamento de produção");Text("Sugestões não reservam estoque nem iniciam impressão. Registre apenas peças prontas.");s.message?.let{Text(it)};if(error)Text("Confira os valores.")
            OutlinedTextField(horizon,{horizon=it},label={Text("Horizonte em dias")});OutlinedTextField(buffer,{buffer=it},label={Text("Segurança (%)")})
        }
        items(s.stands,key={it.id}){st->Row{Checkbox(selected[st.id]==true,{selected[st.id]=it},enabled=!st.open);Text(st.label+if(st.open)" — bloqueado" else "")}}
        item{Row{TextButton({page(s.standPage-1)},enabled=s.standPage>0){Text("Anterior")};TextButton({page(s.standPage+1)},enabled=s.stands.size==50){Text("Próxima")}}
            Button({try{calculate(selected.filterValues{it}.keys.toList(),horizon.toInt(),buffer.toInt(),reserves.filterValues{it.isNotBlank()}.mapValues{it.value.toLong()});error=false}catch(_:Exception){error=true}},enabled=!s.loading&&selected.any{it.value},modifier=Modifier.testTag("production-calculate")){Text("Calcular necessidade")}
            s.production?.let{Text("Falta de espaço: "+it.spaceShortage);Text("Bloqueados: "+it.blocked.size)}
        }
        items(s.production?.lines.orEmpty(),key={"need-"+it.productId}){l->
            Text(l.sku+" | Necessidade ${l.need} | Central ${l.central} | Produzir ${l.produce}");Text("Falta entrega ${l.deliveryShortage} | Falta reserva ${l.reserveShortage}")
            OutlinedTextField(reserves[l.productId].orEmpty(),{reserves[l.productId]=it},label={Text("Reserva central opcional")})
            OutlinedTextField(minutes[l.productId].orEmpty(),{minutes[l.productId]=it},label={Text("Minutos por peça (opcional)")},modifier=Modifier.testTag("minutes-"+l.productId),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number))
            OutlinedTextField(grams[l.productId].orEmpty(),{grams[l.productId]=it},label={Text("Gramas por peça (0,1 g; opcional)")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal))
            val e=estimate(l)
            Text(if(e==null)"Estimativa inválida" else "Minutos-máquina: ${e.minutes?:"Desconhecido"} | Material g: ${e.tenthsGram?.let{java.math.BigDecimal.valueOf(it,1).toPlainString()}?:"Desconhecido"}")
        }
        item{val lines=s.production?.lines.orEmpty();val estimates=lines.map(::estimate);if(lines.isNotEmpty()){val total=runCatching{if(estimates.any{it==null})null else ProductionRules.combined(estimates.filterNotNull())}.getOrNull();Text("Estimativa total (não registra estoque): ${total?.minutes?:"Desconhecido"} min | ${total?.tenthsGram?.let{java.math.BigDecimal.valueOf(it,1).toPlainString()}?:"Desconhecido"} g")};Text("Registrar produção concluída");OutlinedTextField(query,{query=it},label={Text("Buscar SKU")})}
        items(s.products.filter{it.sku.contains(query,true)||it.name.contains(query,true)},key={"actual-"+it.id}){p->
            Text(p.sku+" — "+p.name+" | Central "+p.centralQty)
            OutlinedTextField(actual[p.id].orEmpty(),{actual[p.id]=it},label={Text("Peças prontas")},modifier=Modifier.testTag("actual-"+p.id),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number))
        }
        item{OutlinedTextField(reason,{reason=it},label={Text("Motivo / lote concluído")})
            Button({try{preview(PlanRequest("PRODUCTION",deliveries=actual.filterValues{it.isNotBlank()&&it!="0"}.map{TransferLine(it.key,it.value.toLong())},reason=reason));error=false}catch(_:Exception){error=true}},enabled=!s.busy&&!s.loading&&reason.isNotBlank()&&actual.any{it.value.isNotBlank()&&it.value!="0"},modifier=Modifier.testTag("production-review")){Text("Revisar produção real")}
            TextButton(back){Text("Voltar")}
        }
    }
}
