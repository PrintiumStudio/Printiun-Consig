package com.printium.consign.ui
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import android.net.Uri
import com.printium.consign.domain.*

@Composable fun ReceiptScreen(r:ReceiptSnapshot,busy:Boolean,message:String?,save:(Uri)->Unit,back:()->Unit){
    val launcher=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")){uri->uri?.let(save)}
    Column(Modifier.fillMaxSize().padding(12.dp)){
        Text("Comprovante / Receipt",style=MaterialTheme.typography.headlineSmall)
        Text("Escolha o destino do PDF. Fora do aplicativo, o arquivo não fica protegido pelo sandbox.")
        message?.let{Text(it)}
        Button({launcher.launch(ReceiptRules.filename(r))},enabled=!busy){Text("Salvar PDF")}
        TextButton(back,enabled=!busy){Text("Voltar")}
        LazyColumn(Modifier.weight(1f)){items(ReceiptRules.lines(r)){line->Text(line)}}
    }
}
