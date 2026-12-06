package com.printium.consign.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.printium.consign.data.Merchant
import com.printium.consign.domain.*

@Composable fun MerchantEditorScreen(old:Merchant?,busy:Boolean,message:String?,save:(MerchantDraft)->Unit,back:()->Unit){
    var name by rememberSaveable(old?.id){mutableStateOf(old?.name.orEmpty())}
    var contact by rememberSaveable(old?.id){mutableStateOf(old?.contact.orEmpty())}
    var address by rememberSaveable(old?.id){mutableStateOf(old?.address.orEmpty())}
    var bps by rememberSaveable(old?.id){mutableStateOf((old?.commissionBps?:3000).toString())}
    var day by rememberSaveable(old?.id){mutableStateOf((old?.visitDay?:1).toString())}
    var error by rememberSaveable{mutableStateOf(false)}
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)){
        Text("Cadastro de comércio")
        OutlinedTextField(name,{name=it},label={Text("Nome")})
        OutlinedTextField(contact,{contact=it},label={Text("Contato")})
        OutlinedTextField(address,{address=it},label={Text("Endereço")})
        OutlinedTextField(bps,{bps=it},label={Text("Comissão em pontos-base (3000 = 30%)")})
        OutlinedTextField(day,{day=it},label={Text("Dia semanal (1–7)")})
        if(error)Text("Dados inválidos.")
        message?.let{Text(it)}
        Button({try{val d=MerchantDraft(name,contact,address,bps.toInt(),day.toInt());if(old==null)MerchantRules.draft(d)else MerchantRules.edit(old,d);error=false;save(d)}catch(_:IllegalArgumentException){error=true}},enabled=!busy){Text("Salvar")}
        TextButton(back,enabled=!busy){Text("Cancelar")}
    }
}
