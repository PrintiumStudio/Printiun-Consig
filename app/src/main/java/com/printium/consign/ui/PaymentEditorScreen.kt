package com.printium.consign.ui
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.printium.consign.domain.*

@Composable fun PaymentEditorScreen(d:FinanceDetail,busy:Boolean,message:String?,save:(Long,String,String,Boolean)->Unit,back:()->Unit){
    var amount by remember(d.fingerprint){mutableStateOf("")}
    var method by remember{mutableStateOf("CASH")}
    var reference by remember{mutableStateOf("")}
    var expanded by remember{mutableStateOf(false)}
    var confirm by remember{mutableStateOf(false)}
    var excessConfirmed by remember{mutableStateOf(false)}
    val cents=runCatching{CatalogRules.parseUsd(amount)}.getOrNull()
    val excess=cents!=null&&cents>d.balance
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)){
        Text("Registrar pagamento manual");Text("Saldo: "+ReceiptRules.money(d.balance))
        OutlinedTextField(amount,{amount=it;excessConfirmed=false},label={Text("Valor USD")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),modifier=Modifier.testTag("payment-amount"))
        Box{TextButton({expanded=true}){Text("Método: "+method)};DropdownMenu(expanded,{expanded=false}){FinanceRules.methods.sorted().forEach{m->DropdownMenuItem(text={Text(m)},onClick={method=m;expanded=false})}}}
        OutlinedTextField(reference,{reference=it},label={Text("Referência opcional (sem dados bancários)")})
        if(excess){Text("Excesso: "+ReceiptRules.money(requireNotNull(cents)-d.balance));Row{Checkbox(excessConfirmed,{excessConfirmed=it});Text("Confirmo o valor excedente.")}}
        message?.let{Text(it)}
        Button({confirm=true},enabled=!busy&&cents!=null&&cents>0&&(!excess||excessConfirmed),modifier=Modifier.testTag("payment-review")){Text("Revisar pagamento")}
        TextButton(back,enabled=!busy){Text("Voltar")}
    }
    if(confirm&&cents!=null)AlertDialog(onDismissRequest={confirm=false},title={Text("Confirmar registro?")},text={Text(ReceiptRules.money(cents)+" | "+method+" — registro manual, não transfere dinheiro.")},confirmButton={TextButton({confirm=false;save(cents,method,reference,excessConfirmed)},enabled=!busy){Text("Confirmar")}},dismissButton={TextButton({confirm=false}){Text("Cancelar")}})
}
