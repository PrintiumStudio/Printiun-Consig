package com.printium.consign.ui
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.printium.consign.domain.*

@Composable fun RestoreReviewScreen(s:BackupState,safety:(Uri,CharArray)->Unit,restore:(String)->Unit,back:()->Unit){
    val r=s.review?:return
    var password by remember(r.backupId){mutableStateOf("")};var confirm by remember(r.backupId){mutableStateOf("")}
    var phrase by remember(r.backupId){mutableStateOf("")};var dialog by remember{mutableStateOf(false)}
    val create=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")){u->if(u!=null&&password==confirm&&password.length in 12..128){val p=password.toCharArray();password="";confirm="";safety(u,p)}}
    LazyColumn(Modifier.fillMaxSize().padding(12.dp).testTag("restore-list")){
        item{
            Text("Revisão da restauração",style=MaterialTheme.typography.headlineSmall);Text("ID: "+r.backupId);Text("Criado: "+ReceiptRules.date(r.createdAt))
            Text("Substituição integral. Registros posteriores poderão ser perdidos. Não é mesclagem.")
            for((table,n) in r.currentCounts){Text("$table: $n → "+(r.incomingCounts[table]?:0))}
            for((table,d) in r.differences){Text("$table: +${d.added} / −${d.removed} / alterados ${d.changed} / iguais ${d.unchanged}")}
            Text("Fotos: ${r.currentPhotos} → ${r.incomingPhotos}");Text("Impressão digital: "+r.incomingDigest.take(16))
            if(s.busy){CircularProgressIndicator();Text(s.stage)};s.message?.let{Text(it)}
            Text(if(s.safetyVerified)"Backup de segurança verificado" else "Backup de segurança obrigatório em destino separado")
            BackupPassword(password,{password=it},confirm,{confirm=it},!s.busy)
            Button({create.launch("PRINTIUM-SAFETY-"+System.currentTimeMillis()+".pcbackup")},enabled=!s.busy&&!s.recoveryRequired&&password.length in 12..128&&password==confirm){Text("Criar backup de segurança")}
            OutlinedTextField(phrase,{phrase=it},label={Text("Digite RESTAURAR")},modifier=Modifier.testTag("restore-phrase"))
            Button({dialog=true},enabled=!s.busy&&!s.recoveryRequired&&s.safetyVerified&&phrase=="RESTAURAR",modifier=Modifier.testTag("restore-confirm")){Text("Restaurar dados")}
            TextButton(back,enabled=!s.busy&&!s.recoveryRequired){Text("Cancelar")}
        }
    }
    if(dialog)AlertDialog(onDismissRequest={dialog=false},title={Text("Substituir todos os dados?")},text={Text("O backup de segurança foi verificado. Esta ação substitui os registros e restaura as fotos.")},confirmButton={TextButton({dialog=false;restore(phrase)},enabled=!s.busy){Text("Confirmar restauração")}},dismissButton={TextButton({dialog=false}){Text("Voltar")}})
}
