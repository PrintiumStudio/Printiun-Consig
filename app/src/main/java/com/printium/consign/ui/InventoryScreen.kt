package com.printium.consign.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.printium.consign.data.*
import com.printium.consign.domain.*

@Composable
fun InventoryScreen(p:Product,central:Long,busy:Boolean,message:String?,produce:(Long)->Unit,
    reconcile:(Long,Long,String)->Unit,back:()->Unit){
    var qty by rememberSaveable(p.id){mutableStateOf("")}
    var counted by rememberSaveable(p.id){mutableStateOf("")}
    var reason by rememberSaveable(p.id){mutableStateOf("")}
    var confirm by remember{mutableStateOf<Triple<Long,Long,String>?>(null)}
    var production by remember{mutableStateOf<Long?>(null)}
    var error by remember{mutableStateOf<String?>(null)}
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
        OutlinedButton(back,enabled=!busy){Text("Voltar")}
        Text("Estoque — "+p.name,style=MaterialTheme.typography.headlineSmall)
        Text("Saldo central: $central un.")
        if(!p.active)Text("Produto inativo: apenas redução auditada permitida.")
        OutlinedTextField(qty,{qty=it},label={Text("Unidades produzidas")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),enabled=!busy&&p.active,modifier=Modifier.fillMaxWidth().testTag("produce-qty"))
        Button({try{production=InventoryRules.quantity(qty.toLong());error=null}catch(_:IllegalArgumentException){error="Quantidade inválida."}},enabled=!busy&&p.active,modifier=Modifier.heightIn(min=48.dp).testTag("produce-preview")){Text("Registrar produção")}
        HorizontalDivider()
        OutlinedTextField(counted,{counted=it},label={Text("Contagem física")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),enabled=!busy,modifier=Modifier.fillMaxWidth().testTag("count-qty"))
        OutlinedTextField(reason,{reason=it},label={Text("Motivo do ajuste")},enabled=!busy,modifier=Modifier.fillMaxWidth().testTag("adjust-reason"))
        Button({
            try{
                val actual=counted.toLong(); val delta=InventoryRules.delta(central,actual,central)
                require(p.active||delta<0)
                confirm=Triple(central,actual,CatalogRules.text(reason,200,true));error=null
            }catch(_:IllegalArgumentException){error="Confira contagem e motivo."}
        },enabled=!busy,modifier=Modifier.heightIn(min=48.dp).testTag("adjust-preview")){Text("Revisar ajuste")}
        (error?:message)?.let{Text(it)}
    }
    production?.let{n->AlertDialog(onDismissRequest={production=null},title={Text("Confirmar produção?")},text={Text("$n unidades serão adicionadas ao estoque central.")},
        confirmButton={Button({production=null;produce(n)},enabled=!busy){Text("Confirmar")}},dismissButton={TextButton({production=null}){Text("Cancelar")}})}
    confirm?.let{(expected,actual,why)->AlertDialog(onDismissRequest={confirm=null},title={Text("Confirmar ajuste?")},
        text={Text("Esperado: $expected · Contado: $actual · Diferença: "+(actual-expected)+"\nMotivo: $why\nNão será registrado como venda.")},
        confirmButton={Button({confirm=null;reconcile(expected,actual,why)},enabled=!busy){Text("Confirmar")}},dismissButton={TextButton({confirm=null}){Text("Cancelar")}})}
}
