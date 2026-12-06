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

@Composable fun CountEditorScreen(d:VisitDraft,busy:Boolean,message:String?,save:(List<CountEdit>,Long)->Unit,review:()->Unit,refresh:(String)->Unit,back:()->Unit,importXml:(()->Unit)?=null){
    val edits=remember(d.visit.id,d.visit.draftRevision){mutableStateMapOf<String,List<String>>()}
    var tax by remember(d.visit.id,d.visit.draftRevision){mutableStateOf(FinanceRules.usd(d.visit.draftTaxCents))}
    var reason by remember{mutableStateOf("")}
    var reset by remember{mutableStateOf(false)}
    var error by remember{mutableStateOf(false)}
    val dirty=edits.isNotEmpty()||tax!=FinanceRules.usd(d.visit.draftTaxCents)
    val editable=d.visit.status=="OPEN"&&!d.stale&&!busy
    LazyColumn(Modifier.fillMaxSize().padding(16.dp).testTag("count-list")){
        item{PremiumSectionTitle("Contagem semanal");Text(d.merchant.name+" / "+d.stand.normalizedCode)
            Text("Reconciliados: "+d.rows.count{CountDraftRules.ready(it.count)}+" / "+d.rows.size)
            Text("Confira cada SKU. Perdas, avarias e devoluções são separadas das vendas.")
            if(d.stale)Text("Estoque alterado. Reinicie a contagem com confirmação.")
            if(d.visit.status!="OPEN")Text("Visita "+d.visit.status+" — somente leitura")
            if(importXml!=null)TextButton(importXml,enabled=editable&&!dirty,modifier=Modifier.testTag("count-import-xml")){Text("Importar contagem XML")}
            if(dirty&&importXml!=null)Text("Salve as alterações antes de importar.")
            message?.let{Text(it)}
        }
        items(d.rows,key={it.count.productId}){r->
            val c=r.count;val defaults=listOf(c.countedQty,c.soldQty,c.lostQty,c.damagedQty,c.returnedQty).map{it.toString()}+FinanceRules.usd(c.draftDiscountCents)
            val values=edits[c.productId]?:defaults
            Text(r.product.skuNormalized+" — "+r.product.name);Text("Esperado: "+c.expectedQty+" | Não resolvido: "+c.unresolvedQty+" | Excesso: "+CountDraftRules.surplus(c))
            listOf("Contadas","Vendidas","Perdidas","Avariadas","Devolvidas","Desconto USD").forEachIndexed{i,label->
                OutlinedTextField(values[i],{v->edits[c.productId]=values.toMutableList().also{it[i]=v}},enabled=editable,label={Text(label)},modifier=Modifier.fillMaxWidth().testTag("count-"+c.productId+"-"+i),keyboardOptions=KeyboardOptions(keyboardType=if(i==5)KeyboardType.Decimal else KeyboardType.Number))
            }
            HorizontalDivider()
        }
        item{
            OutlinedTextField(tax,{tax=it},enabled=editable,label={Text("Imposto separado USD")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal))
            if(error)Text("Confira quantidades e valores.")
            Button({try{val changes=edits.map{(id,v)->CountEdit(id,v[0].toLong(),v[1].toLong(),v[2].toLong(),v[3].toLong(),v[4].toLong(),CatalogRules.parseUsd(v[5]))};error=false;save(changes,CatalogRules.parseUsd(tax))}catch(_:Exception){error=true}},enabled=editable&&dirty,modifier=Modifier.testTag("count-save")){Text("Salvar rascunho")}
            Button(review,enabled=editable&&!dirty&&d.rows.all{CountDraftRules.ready(it.count)},modifier=Modifier.testTag("count-review")){Text("Revisar acerto")}
            if(d.visit.status=="OPEN"){OutlinedTextField(reason,{reason=it},label={Text("Motivo para reiniciar")});TextButton({reset=true},enabled=!busy&&reason.isNotBlank()){Text("Reiniciar contagem")}}
            TextButton(back,enabled=!busy){Text("Voltar")}
        }
    }
    if(reset)AlertDialog(onDismissRequest={reset=false},title={Text("Descartar rascunho?")},text={Text("A contagem, os descontos e o imposto serão reiniciados.")},confirmButton={TextButton({reset=false;refresh(reason)}){Text("Confirmar")}},dismissButton={TextButton({reset=false}){Text("Cancelar")}})
}
