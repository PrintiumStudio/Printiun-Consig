package com.printium.consign.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import com.printium.consign.domain.*
import com.printium.consign.data.*
import java.time.Instant
import java.time.ZoneId

@Composable
fun ProductDetailScreen(state:CatalogState,photos:PhotoStore,edit:()->Unit,back:()->Unit,
    activate:(Product,Boolean)->Unit,ledgerFilter:(LedgerFilter)->Unit,inventory:()->Unit) {
    var confirmation by remember{mutableStateOf(false)}
    val p=state.product
    val bitmap by produceState<Bitmap?>(null,state.photo){value=state.photo?.let{photos.verifiedBitmap(it)}}
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
        OutlinedButton(back){Text("Voltar")}
        if(state.detailLoading)CircularProgressIndicator()
        state.detailError?.let{Text(it)}
        if(p!=null){
            Text(p.name,style=MaterialTheme.typography.headlineSmall);Text(p.skuNormalized+" · "+p.category+" · "+p.variant)
            bitmap?.let{Image(it.asImageBitmap(),"Foto do produto",modifier=Modifier.fillMaxWidth().height(180.dp))}?:Text(if(p.photoId==null)"Sem foto" else "Foto indisponível")
            Text("Preço: "+usd(p.priceCents));Text("Custo: "+(p.costCents?.let(::usd)?:"Não informado"))
            p.costCents?.let{Text("Margem bruta estimada por unidade: "+usd(p.priceCents-it))}
            val central=state.balances.firstOrNull{it.locationId==CoreRepository.CENTRAL}?.qty?:0L
            Text("Central: $central")
            Text("Consignado: "+InventoryRules.total(state.balances.filter{it.locationId!=CoreRepository.CENTRAL}.map{it.qty}))
            Text("Total: "+InventoryRules.total(state.balances.map{it.qty}))
            state.balances.filter{it.locationId!=CoreRepository.CENTRAL}.forEach{Text(it.label+": "+it.qty)}
            if(!p.active)Text("Inativo — estoque e histórico preservados.")
            Button(edit,enabled=!state.busy){Text("Editar")}
            OutlinedButton({confirmation=true},enabled=!state.busy){Text(if(p.active)"Inativar" else "Reativar")}
            Button(inventory,enabled=!state.busy){Text("Registrar estoque")}
            state.message?.let{Text(it)}
            Text("Histórico de movimentações",style=MaterialTheme.typography.titleMedium)
            var loc by remember(p.id){mutableStateOf(state.ledgerFilter.location)}
            var type by remember(p.id){mutableStateOf(state.ledgerFilter.type)}
            var start by remember(p.id){mutableStateOf("")};var end by remember(p.id){mutableStateOf("")}
            var error by remember{mutableStateOf(false)}
            OutlinedTextField(loc,{loc=it},label={Text("ID do local (opcional)")})
            OutlinedTextField(type,{type=it},label={Text("Tipo (ex. PRODUCTION)")})
            OutlinedTextField(start,{start=it},label={Text("Desde (AAAA-MM-DD)")})
            OutlinedTextField(end,{end=it},label={Text("Até (AAAA-MM-DD)")})
            Button({
                try{
                    val zone=ZoneId.of("America/New_York")
                    val from=if(start.isBlank())0L else java.time.LocalDate.parse(start).atStartOfDay(zone).toInstant().toEpochMilli()
                    val to=if(end.isBlank())Long.MAX_VALUE else java.time.LocalDate.parse(end).plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()-1
                    require(from>=0 && to>=from);error=false;ledgerFilter(LedgerFilter(loc.trim(),type.trim().uppercase(java.util.Locale.ROOT),from,to))
                }catch(_:Exception){error=true}
            }){Text("Filtrar histórico")}
            if(error)Text("Período inválido.")
            state.ledger.forEach{m->Text(m.type+" · "+m.qty+" un. · "+Instant.ofEpochMilli(m.occurredAt).atZone(ZoneId.of("America/New_York")).toLocalDateTime()+"\n"+(m.fromLocationId?:"—")+" → "+(m.toLocationId?:"—")+"\n"+m.referenceId+" "+m.reason)}
            Row { OutlinedButton({ledgerFilter(state.ledgerFilter.copy(page=state.ledgerFilter.page-1))},enabled=state.ledgerFilter.page>0){Text("Anterior")}
                OutlinedButton({ledgerFilter(state.ledgerFilter.copy(page=state.ledgerFilter.page+1))},enabled=state.ledger.size==50){Text("Próxima")} }
        }
    }
    if(confirmation&&p!=null)AlertDialog(onDismissRequest={confirmation=false},title={Text(if(p.active)"Inativar produto?" else "Reativar produto?")},
        text={Text("O histórico e as quantidades existentes serão preservados.")},
        confirmButton={Button({confirmation=false;activate(p,!p.active)}){Text("Confirmar")}},dismissButton={TextButton({confirmation=false}){Text("Cancelar")}})
}
