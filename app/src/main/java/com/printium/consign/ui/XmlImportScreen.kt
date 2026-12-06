package com.printium.consign.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.printium.consign.domain.*

@Composable fun XmlImportScreen(s:XmlImportState,model:XmlImportViewModel,back:()->Unit,initialDone:(String)->Unit,countDone:(String)->Unit,replenishDone:(String,Map<String,Long>)->Unit){
    val resolver=LocalContext.current.contentResolver
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null)model.load(resolver,uri)}
    var confirm by remember{mutableStateOf(false)}
    val snap=s.snapshot
    LazyColumn(Modifier.fillMaxSize().padding(16.dp).testTag("xml-import-list"),verticalArrangement=Arrangement.spacedBy(8.dp)){
        item{
            PremiumSectionTitle("Importar XML")
            Text(when(s.mode){XmlInventoryMode.INITIAL_INVENTORY->"Cadastro inicial";XmlInventoryMode.COUNT_REVIEW->"Contagem / baixa revisada";XmlInventoryMode.REPLENISHMENT_PLAN->"Reposição"})
            Text("Nenhuma venda ou transferência é inferida automaticamente. Confira cada item.")
            Button({picker.launch(arrayOf("application/xml","text/xml","application/octet-stream"))},enabled=!s.busy,modifier=Modifier.heightIn(min=48.dp).testTag("xml-pick")){Text("Selecionar arquivo XML")}
            s.message?.let{Text(it)}
            if(s.busy)CircularProgressIndicator()
            if(snap!=null){
                Text(snap.stand.normalizedCode+" — "+snap.merchant.name)
                Text("Ocupação: "+snap.occupied+" / "+snap.stand.capacity)
                if(s.mode==XmlInventoryMode.INITIAL_INVENTORY&&(snap.open||snap.occupied!=0L))Text("Cadastro inicial exige expositor vazio e sem visita aberta.")
                if(s.mode==XmlInventoryMode.COUNT_REVIEW){
                    val missing=snap.visit?.rows?.count{v->snap.rows.none{it.product?.id==v.product.id}}?:0
                    Text("SKUs ausentes do XML: $missing. Confira as linhas restantes no acerto.")
                }
                if(s.mode==XmlInventoryMode.REPLENISHMENT_PLAN&&snap.open)Text("Finalize a visita antes da reposição.")
                TextButton(model::mapSkus,enabled=!s.busy&&!s.completed){Text("Conferir SKUs alterados (reinicia a revisão)")}
            }
        }
        if(snap!=null)itemsIndexed(snap.rows){i,r->
            val e=s.edits[i];val enabled=!s.busy&&!s.completed
            Card(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                Text(r.item.description,style=MaterialTheme.typography.titleMedium)
                Text(if(r.product==null)"SKU não localizado" else "Catálogo: "+r.product.name+" · "+usd(r.product.priceCents))
                Text("Foto: "+r.item.quantity+" · "+r.item.quantityStatus+" · "+r.item.priceStatus)
                OutlinedTextField(e.sku,{model.edit(i,e.copy(sku=it,reviewed=false))},label={Text("SKU")},enabled=enabled,modifier=Modifier.fillMaxWidth().testTag("xml-sku-$i"))
                if(s.mode!=XmlInventoryMode.REPLENISHMENT_PLAN)OutlinedTextField(e.quantity,{model.edit(i,e.copy(quantity=it,reviewed=false))},label={Text("Quantidade física conferida")},enabled=enabled,modifier=Modifier.fillMaxWidth())
                when(s.mode){
                    XmlInventoryMode.INITIAL_INVENTORY->{
                        OutlinedTextField(e.price,{model.edit(i,e.copy(price=it,reviewed=false))},label={Text("Preço em centavos USD")},enabled=enabled&&r.product==null,modifier=Modifier.fillMaxWidth())
                        Text("Central: "+r.centralQty)
                        TextButton({model.edit(i,e.copy(source=if(e.source==XmlStockSource.EXISTING_CENTRAL)XmlStockSource.DECLARED_PHYSICAL_RECEIPT else XmlStockSource.EXISTING_CENTRAL,reviewed=false))},enabled=enabled&&r.product!=null){Text(if(e.source==XmlStockSource.EXISTING_CENTRAL)"Origem: estoque central registrado" else "Origem: entrada física ainda não registrada")}
                    }
                    XmlInventoryMode.COUNT_REVIEW->{
                        Text("Esperado: "+(r.count?.expectedQty?.toString()?:"não localizado na visita"))
                        OutlinedTextField(e.sold,{model.edit(i,e.copy(sold=it,reviewed=false))},label={Text("Vendidas")},enabled=enabled,modifier=Modifier.fillMaxWidth())
                        OutlinedTextField(e.lost,{model.edit(i,e.copy(lost=it,reviewed=false))},label={Text("Perdidas")},enabled=enabled,modifier=Modifier.fillMaxWidth())
                        OutlinedTextField(e.damaged,{model.edit(i,e.copy(damaged=it,reviewed=false))},label={Text("Avariadas")},enabled=enabled,modifier=Modifier.fillMaxWidth())
                        OutlinedTextField(e.returned,{model.edit(i,e.copy(returned=it,reviewed=false))},label={Text("Devolvidas")},enabled=enabled,modifier=Modifier.fillMaxWidth())
                    }
                    XmlInventoryMode.REPLENISHMENT_PLAN->{
                        Text("No expositor: "+r.standQty+" · Central: "+r.centralQty)
                        OutlinedTextField(e.target,{model.edit(i,e.copy(target=it,reviewed=false))},label={Text("Meta no expositor")},enabled=enabled,modifier=Modifier.fillMaxWidth())
                    }
                }
                Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){Checkbox(e.reviewed,{model.edit(i,e.copy(reviewed=it))},enabled=enabled,modifier=Modifier.testTag("xml-reviewed-$i"));Text("Conferi SKU, quantidade e valores; autorizo esta proposta.")}
            }}
        }
        item{
            if(snap!=null&&s.mode!=XmlInventoryMode.REPLENISHMENT_PLAN)OutlinedTextField(s.reason,model::reason,label={Text("Motivo / origem confirmada")},enabled=!s.busy&&!s.completed,modifier=Modifier.fillMaxWidth())
            Button({confirm=true},enabled=snap!=null&&!s.busy&&!s.completed&&s.edits.isNotEmpty()&&s.edits.all{it.reviewed}&&(s.mode==XmlInventoryMode.REPLENISHMENT_PLAN||s.reason.isNotBlank()),modifier=Modifier.fillMaxWidth().heightIn(min=48.dp).testTag("xml-confirm")){Text("Revisar e confirmar")}
            TextButton(back,enabled=!s.busy){Text("Voltar")}
        }
    }
    if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text("Confirmar importação revisada?")},text={Text(if(s.mode==XmlInventoryMode.INITIAL_INVENTORY)"Registrar produtos, entradas físicas declaradas e transferência inicial." else if(s.mode==XmlInventoryMode.COUNT_REVIEW)"Salvar contagem revisada. O acerto será confirmado separadamente." else "Levar metas ao planejamento. Nenhuma movimentação agora.")},confirmButton={TextButton({confirm=false;when(s.mode){XmlInventoryMode.INITIAL_INVENTORY->model.confirmInitial(initialDone);XmlInventoryMode.COUNT_REVIEW->model.confirmCount(countDone);XmlInventoryMode.REPLENISHMENT_PLAN->model.replenish(replenishDone)}}){Text("Confirmar")}},dismissButton={TextButton({confirm=false}){Text("Cancelar")}})
}
