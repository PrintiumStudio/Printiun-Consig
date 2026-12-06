package com.printium.consign.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.printium.consign.data.Stand
import com.printium.consign.domain.*
import java.time.LocalDate

@Composable fun StandEditorScreen(old:Stand?,busy:Boolean,message:String?,save:(StandDraft)->Unit,back:()->Unit){
    var code by rememberSaveable(old?.id){mutableStateOf(old?.normalizedCode.orEmpty())}
    var capacity by rememberSaveable(old?.id){mutableStateOf(old?.capacity?.toString().orEmpty())}
    var date by rememberSaveable(old?.id){mutableStateOf(old?.installedDate?:LocalDate.now().toString())}
    var error by rememberSaveable{mutableStateOf(false)}
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)){
        Text("Cadastro de expositor")
        OutlinedTextField(code,{code=it},readOnly=old!=null,label={Text("Código")})
        OutlinedTextField(capacity,{capacity=it},label={Text("Capacidade de peças")})
        OutlinedTextField(date,{date=it},label={Text("Instalação AAAA-MM-DD")})
        if(error)Text("Dados inválidos.")
        message?.let{Text(it)}
        Button({try{val d=StandDraft(code,capacity.toLong(),date);if(old==null)StandRules.draft(d)else{if(d.capacity!=old.capacity)StandRules.capacity(d.capacity);if(d.installedDate!=old.installedDate)StandRules.date(d.installedDate)};error=false;save(d)}catch(_:Exception){error=true}},enabled=!busy){Text("Salvar")}
        TextButton(back,enabled=!busy){Text("Cancelar")}
    }
}
