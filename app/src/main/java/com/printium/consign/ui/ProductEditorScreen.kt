package com.printium.consign.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import com.printium.consign.data.Product

@Composable
fun ProductEditorScreen(old:Product?,busy:Boolean,message:String?,save:(EditorInput,Uri?,Boolean)->Unit,cancel:()->Unit) {
    val initial=remember(old?.id,old?.catalogRevision){EditorInput.from(old)}
    var sku by rememberSaveable(old?.id){mutableStateOf(initial.sku)}
    var name by rememberSaveable(old?.id){mutableStateOf(initial.name)}
    var category by rememberSaveable(old?.id){mutableStateOf(initial.category)}
    var variant by rememberSaveable(old?.id){mutableStateOf(initial.variant)}
    var price by rememberSaveable(old?.id){mutableStateOf(initial.price)}
    var cost by rememberSaveable(old?.id){mutableStateOf(initial.cost)}
    var threshold by rememberSaveable(old?.id){mutableStateOf(initial.threshold)}
    var active by rememberSaveable(old?.id){mutableStateOf(initial.active)}
    var uri by remember{mutableStateOf<Uri?>(null)}
    var remove by rememberSaveable(old?.id){mutableStateOf(false)}
    var localError by remember{mutableStateOf<String?>(null)}
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()){selected->if(selected!=null){uri=selected;remove=false}}
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text(if(old==null)"Novo produto" else "Editar produto",style=MaterialTheme.typography.headlineSmall)
        OutlinedTextField(sku,{sku=it},label={Text("SKU")},readOnly=old!=null,enabled=!busy,singleLine=true,modifier=Modifier.fillMaxWidth().testTag("editor-sku"))
        OutlinedTextField(name,{name=it},label={Text("Nome")},enabled=!busy,modifier=Modifier.fillMaxWidth().testTag("editor-name"))
        OutlinedTextField(category,{category=it},label={Text("Categoria")},enabled=!busy,modifier=Modifier.fillMaxWidth())
        OutlinedTextField(variant,{variant=it},label={Text("Variante")},enabled=!busy,modifier=Modifier.fillMaxWidth())
        OutlinedTextField(price,{price=it},label={Text("Preço USD")},enabled=!busy,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),modifier=Modifier.fillMaxWidth().testTag("editor-price"))
        OutlinedTextField(cost,{cost=it},label={Text("Custo USD (opcional)")},enabled=!busy,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),modifier=Modifier.fillMaxWidth())
        OutlinedTextField(threshold,{threshold=it},label={Text("Limite de reposição (opcional)")},enabled=!busy,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),modifier=Modifier.fillMaxWidth())
        Row { Checkbox(active,{active=it},enabled=!busy);Text(if(active)"Ativo" else "Inativo",modifier=Modifier.padding(top=12.dp)) }
        OutlinedButton({picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))},enabled=!busy,modifier=Modifier.heightIn(min=48.dp)){Text(if(uri==null)"Selecionar foto" else "Foto selecionada")}
        if(old?.photoId!=null||uri!=null)OutlinedButton({uri=null;remove=true},enabled=!busy){Text("Remover foto")}
        if(remove)Text("Foto será removida ao salvar.")
        (localError?:message)?.let{Text(it,color=MaterialTheme.colorScheme.error)}
        Button({
            val input=EditorInput(sku,name,category,variant,price,cost,threshold,active)
            try {
                val draft=input.draft(old)
                if(old==null)com.printium.consign.domain.CatalogRules.draft(draft)
                localError=null;save(input,uri,remove)
            }catch(_:IllegalArgumentException){localError="Confira SKU, nome, preço e quantidades."}
        },enabled=!busy,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp).testTag("editor-save")){Text("Salvar")}
        OutlinedButton(cancel,enabled=!busy,modifier=Modifier.fillMaxWidth()){Text("Cancelar")}
    }
}
