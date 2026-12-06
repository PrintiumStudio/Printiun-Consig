package com.printium.consign.ui
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.printium.consign.domain.*

@Composable fun BackupPassword(password:String,set:(String)->Unit,confirm:String?,setConfirm:((String)->Unit)?,enabled:Boolean){
    var show by remember{mutableStateOf(false)}
    OutlinedTextField(password,set,label={Text("Senha do backup")},enabled=enabled,singleLine=true,visualTransformation=if(show)VisualTransformation.None else PasswordVisualTransformation(),modifier=Modifier.testTag("backup-password"))
    if(confirm!=null&&setConfirm!=null)OutlinedTextField(confirm,setConfirm,label={Text("Confirmar senha")},enabled=enabled,singleLine=true,visualTransformation=if(show)VisualTransformation.None else PasswordVisualTransformation(),modifier=Modifier.testTag("backup-confirm-password"))
    Row{Checkbox(show,{show=it});Text("Mostrar senha")}
}
@Composable fun BackupScreen(s:BackupState,export:(Uri,CharArray)->Unit,verify:(Uri,CharArray)->Unit,inspect:(Uri,CharArray)->Unit,back:()->Unit,initialAction:String="EXPORT"){
    var password by remember{mutableStateOf("")};var confirm by remember{mutableStateOf("")}
    var action by remember{mutableStateOf(if(initialAction=="RESTORE")"RESTORE" else "EXPORT")}
    var selected by remember{mutableStateOf<Uri?>(null)}
    val create=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")){u->
        if(u!=null&&password==confirm&&password.length in 12..128){val p=password.toCharArray();password="";confirm="";export(u,p)}
    }
    val open=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){u->selected=u}
    val valid=password.length in 12..128
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)){
        Text("Backup protegido",style=MaterialTheme.typography.headlineSmall)
        Text("AES-256-GCM | 14 tabelas e fotos. A senha é necessária também em outro aparelho. Sem recuperação de senha.")
        Text("O destino pode ser sincronizado pelo provedor escolhido. Guarde duas cópias verificadas.")
        s.lastVerified?.let{Text("Última verificação: "+ReceiptRules.date(it.verifiedAt)+" | "+it.digest.take(16));Text("A verificação anterior não garante que a cópia ainda esteja disponível.")}
        if(s.busy){CircularProgressIndicator();Text(s.stage)}
        s.message?.let{Text(it)};s.receipt?.let{Text("ID "+it.id+" | "+if(it.verified)"Verificado" else "Cópia não verificada")}
        if(s.recoveryRequired){Text("Recuperação necessária. Feche e reabra para conferir a transação; não apague dados.")}
        listOf("EXPORT","VERIFY","RESTORE").forEach{a->Row{RadioButton(action==a,{action=a;selected=null;password="";confirm=""},enabled=!s.busy);Text(when(a){"EXPORT"->"Criar backup";"VERIFY"->"Verificar backup";else->"Restaurar backup"})}}
        if(action!="EXPORT"){Button({open.launch(arrayOf("application/octet-stream","*/*"))},enabled=!s.busy&&!s.recoveryRequired){Text("Selecionar arquivo")};Text(if(selected!=null)"Arquivo selecionado" else "Nenhum arquivo selecionado")}
        BackupPassword(password,{password=it},if(action=="EXPORT")confirm else null,if(action=="EXPORT")({confirm=it})else null,!s.busy)
        Button({
            if(action=="EXPORT")create.launch("PRINTIUM-"+System.currentTimeMillis()+".pcbackup")
            else selected?.let{uri->val p=password.toCharArray();password="";confirm="";if(action=="VERIFY")verify(uri,p)else inspect(uri,p)}
        },enabled=!s.busy&&!s.recoveryRequired&&valid&&(if(action=="EXPORT")password==confirm else selected!=null),modifier=Modifier.testTag("backup-go")){Text(when(action){"EXPORT"->"Salvar backup";"VERIFY"->"Verificar";else->"Validar para restaurar"})}
        TextButton(back,enabled=!s.busy&&!s.recoveryRequired){Text("Voltar")}
    }
}
