package com.printium.consign.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.printium.consign.domain.*

@Composable fun DeliveryScreen(state:OperationsState,preview:(String,String)->Unit,submit:(DeliveryPreview,List<TransferLine>,String)->Unit,back:()->Unit,optionsPage:(Int)->Unit={},stockPage:(String,String,Int)->Unit={_,_,_->}){
    var from by rememberSaveable{mutableStateOf("")}
    var to by rememberSaveable{mutableStateOf("")}
    var reason by rememberSaveable{mutableStateOf("")}
    val quantities=remember(from,to,state.preview?.fromRevision,state.preview?.toRevision){mutableStateMapOf<String,String>()}
    val available=remember(from,to,state.preview?.fromRevision,state.preview?.toRevision){mutableStateMapOf<String,StandStock>()}
    LaunchedEffect(state.preview){state.preview?.available?.forEach{row->if(row.productId in quantities)available[row.productId]=row}}
    var confirm by remember(state.preview){mutableStateOf(false)}
    val p=state.preview
    val lines=quantities.mapNotNull{(id,q)->q.toLongOrNull()?.takeIf{it>0}?.let{TransferLine(id,it)}}.sortedBy{it.productId}
    val valid=p!=null&&p.from.id==from&&p.to.id==to&&lines.size in 1..100&&quantities.all{(id,q)->q.isBlank()||q.toLongOrNull()?.let{n->n in 1..1_000_000&&n<=((available[id]?:p.available.firstOrNull{it.productId==id})?.qty?:0)}==true}&&reason.isNotBlank()&&runCatching{p.capacity?.let{TransferRules.capacity(p.destinationQty,lines,it)};true}.getOrDefault(false)
    LazyColumn(Modifier.fillMaxSize().padding(12.dp)){
        item{Text("Entrega / devolução / transferência",style=MaterialTheme.typography.headlineSmall);Text("Origem: "+(state.options.firstOrNull{it.id==from}?.label?:from.ifBlank{"Selecione"}))}
        items(state.options.size){i->val o=state.options[i];TextButton({from=o.id;confirm=false}){Text("Origem: "+o.label)}}
        item{Row{TextButton({optionsPage(maxOf(0,state.optionsPage-1))},enabled=state.optionsPage>0){Text("Locais anteriores")};TextButton({optionsPage(state.optionsPage+1)},enabled=state.options.size==100){Text("Mais locais")}};Text("Destino: "+(state.options.firstOrNull{it.id==to}?.label?:to.ifBlank{"Selecione"}))}
        items(state.options.size){i->val o=state.options[i];TextButton({to=o.id;confirm=false},enabled=o.id!=from){Text("Destino: "+o.label)}}
        item{Button({preview(from,to)},enabled=from.isNotBlank()&&to.isNotBlank()&&from!=to&&!state.busy){Text("Consultar disponibilidade")};state.message?.let{Text(it)}}
        if(p!=null){
            item{Text("Destino ocupado: "+p.destinationQty+" / "+(p.capacity?.toString()?:"sem limite"))}
            items(p.available.size){i->val stock=p.available[i];OutlinedTextField(quantities[stock.productId].orEmpty(),{if(it.isBlank()){quantities.remove(stock.productId);available.remove(stock.productId)}else if(stock.productId in quantities||quantities.size<100){quantities[stock.productId]=it;available[stock.productId]=stock};confirm=false},label={Text(stock.skuNormalized+" disponível "+stock.qty)},enabled=stock.active||p.to.standId==null)}
            item{Row{TextButton({stockPage(from,to,maxOf(0,state.previewPage-1))},enabled=state.previewPage>0){Text("SKUs anteriores")};TextButton({stockPage(from,to,state.previewPage+1)},enabled=p.available.size==100){Text("Mais SKUs")}};Text("Selecionados: "+lines.size+" / 100");OutlinedTextField(reason,{reason=it;confirm=false},label={Text("Motivo")});Button({confirm=true},enabled=valid&&!state.busy){Text("Revisar entrega")}}
        }
        item{TextButton(back,enabled=!state.busy){Text("Voltar")}}
    }
    if(confirm&&p!=null)AlertDialog(onDismissRequest={confirm=false},title={Text("Confirmar transferência")},text={Text(p.from.label+" → "+p.to.label+"\n"+lines.size+" SKUs, "+TransferRules.total(lines)+" peças")},confirmButton={TextButton({confirm=false;submit(p,lines,reason)},enabled=valid&&!state.busy){Text("Confirmar")}},dismissButton={TextButton({confirm=false}){Text("Cancelar")}})
}
