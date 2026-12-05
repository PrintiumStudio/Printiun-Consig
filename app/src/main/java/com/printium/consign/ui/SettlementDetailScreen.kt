package com.printium.consign.ui
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.printium.consign.domain.*

@Composable fun SettlementDetailScreen(d:FinanceDetail,busy:Boolean,message:String?,pay:()->Unit,reverse:(String,String)->Unit,cancel:(Boolean,String)->Unit,receipt:()->Unit,refresh:()->Unit,back:()->Unit){
    val s=d.settlement
    var target by remember(s.id){mutableStateOf<String?>(null)}
    var reason by remember{mutableStateOf("")}
    var returned by remember{mutableStateOf(false)}
    LazyColumn(Modifier.fillMaxSize().padding(12.dp)){
        item{Text("Detalhe do acerto",style=MaterialTheme.typography.headlineSmall);Text(s.merchantNameSnapshot?:"Nome histórico indisponível");Text(s.standCodeSnapshot?:"Código histórico indisponível");Text(s.periodStart+" — "+s.periodEnd)
            Text(FinanceRules.status(s.status,s.printiumDueCents,d.received));Text("Original a receber: "+ReceiptRules.money(s.printiumDueCents));Text("Recebido líquido: "+ReceiptRules.money(d.received));Text(if(d.balance<0)"Excesso: "+ReceiptRules.money(-d.balance) else "Saldo: "+ReceiptRules.money(d.balance));message?.let{Text(it)}
            Button(pay,enabled=s.status=="CLOSED"&&!busy){Text("Registrar pagamento")}
            Button(receipt,enabled=!busy){Text("Comprovante")}
            TextButton(refresh,enabled=!busy){Text("Atualizar dados")}
            Text("Pagamentos")
        }
        items(d.payments,key={it.id}){p->Text(p.method+" "+ReceiptRules.money(p.amountCents)+" "+if(p.reversalOf!=null)"Estorno" else "Recebido")
            if(p.reversalOf==null&&d.payments.none{it.reversalOf==p.id}&&s.status=="CLOSED")TextButton({target=p.id;reason=""},enabled=!busy){Text("Estornar pagamento")}}
        item{Text("Vendas")}
        items(d.sales,key={it.id}){line->Text(line.skuSnapshot+" "+line.nameSnapshot+" × "+line.qty+" | "+ReceiptRules.money(line.netCents))}
        item{TextButton({target="CANCEL";reason="";returned=false},enabled=s.status=="CLOSED"&&d.received==0L&&!busy){Text("Cancelar acerto")};TextButton(back,enabled=!busy){Text("Voltar")}}
    }
    target?.let{t->AlertDialog(onDismissRequest={target=null},title={Text(if(t=="CANCEL")"Cancelar acerto?" else "Estornar integralmente?")},text={Column{OutlinedTextField(reason,{reason=it},label={Text("Motivo")});if(t=="CANCEL")Row{Checkbox(returned,{returned=it});Text("Todas as unidades vendidas foram fisicamente devolvidas.")}}},confirmButton={TextButton({target=null;if(t=="CANCEL")cancel(returned,reason)else reverse(t,reason)},enabled=!busy&&reason.isNotBlank()&&(t!="CANCEL"||returned)){Text("Confirmar")}},dismissButton={TextButton({target=null}){Text("Voltar")}})}
}
