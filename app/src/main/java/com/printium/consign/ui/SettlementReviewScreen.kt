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

@Composable fun SettlementReviewScreen(p:SettlementPreview,busy:Boolean,message:String?,confirm:()->Unit,back:()->Unit){
    var dialog by remember(p.fingerprint){mutableStateOf(false)}
    val t=p.totals
    LazyColumn(Modifier.fillMaxSize().padding(12.dp).testTag("review-list")){
        item{Text("Revisar acerto",style=MaterialTheme.typography.headlineSmall);Text(p.draft.merchant.name+" / "+p.draft.stand.normalizedCode);Text(p.draft.visit.periodStart+" — "+p.draft.visit.periodEnd)}
        items(p.draft.rows,key={it.count.productId}){r->Text(r.product.skuNormalized+" | Vendidas "+r.count.soldQty+" | Unit. "+ReceiptRules.money(r.product.priceCents)+" | Desconto "+ReceiptRules.money(r.count.draftDiscountCents))}
        item{
            Text("Bruto: "+ReceiptRules.money(t.gross));Text("Descontos: "+ReceiptRules.money(t.discounts));Text("Líquido: "+ReceiptRules.money(t.net));Text("Imposto separado: "+ReceiptRules.money(t.tax))
            Text("Comissão: "+ReceiptRules.money(t.commission)+" ("+java.math.BigDecimal.valueOf(p.draft.merchant.commissionBps.toLong(),2).toPlainString()+"%)");Text("Printium a receber: "+ReceiptRules.money(t.due));Text("Custo vendido (interno): "+(t.productionCost?.let(ReceiptRules::money)?:"Indisponível"))
            Text("Margem interna antes de despesas: "+(FinanceRules.margin(t)?.let(ReceiptRules::money)?:"Indisponível"))
            message?.let{Text(it)}
            Button({dialog=true},enabled=!busy,modifier=Modifier.testTag("finance-close")){Text("Confirmar acerto")}
            TextButton(back,enabled=!busy){Text("Voltar à contagem")}
        }
    }
    if(dialog)AlertDialog(onDismissRequest={dialog=false},title={Text("Fechar acerto definitivamente?")},text={Text("Printium a receber: "+ReceiptRules.money(t.due)+". Confira as quantidades.")},confirmButton={TextButton({dialog=false;confirm()},enabled=!busy){Text("Confirmar")}},dismissButton={TextButton({dialog=false}){Text("Cancelar")}})
}
