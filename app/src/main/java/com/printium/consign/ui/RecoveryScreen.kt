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
import androidx.compose.ui.unit.dp
import com.printium.consign.data.BackupRepository
import kotlinx.coroutines.launch
@Composable fun RecoveryScreen(repo:BackupRepository,retry:()->Unit){
    var file by remember{mutableStateOf<Uri?>(null)}
    var secret by remember{mutableStateOf("")}
    var busy by remember{mutableStateOf(false)}
    var message by remember{mutableStateOf<String?>(null)}
    val scope=rememberCoroutineScope()
    val open=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){file=it}
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)){
        Text("Recuperação necessária",style=MaterialTheme.typography.headlineSmall)
        Text("Dados preservados. Gravações bloqueadas. Não desinstale, não apague dados nem o marcador.")
        Button(retry,enabled=!busy){Text("Verificar novamente")}
        Text("Confira uma cópia de segurança sem substituir os dados atuais.")
        Button({open.launch(arrayOf("application/octet-stream","*/*"))},enabled=!busy){Text("Selecionar cópia")}
        BackupPassword(secret,{secret=it},null,null,!busy)
        Button({val selected=requireNotNull(file);val password=secret.toCharArray();secret="";busy=true;scope.launch{
            try{val proof=repo.verify(selected,password);message="Cópia íntegra: "+proof.digest.take(16)+". Nenhum dado foi substituído."}catch(_:Exception){message="Não foi possível validar a cópia."}finally{password.fill('\u0000');busy=false}
        }},enabled=!busy&&file!=null&&secret.length in 12..128){Text("Verificar cópia sem restaurar")}
        if(busy)CircularProgressIndicator()
        message?.let{Text(it)}
        Text("Se a inconsistência persistir, preserve o aparelho e a cópia verificada. A substituição assistida exige autorização específica e preservação dos dados atuais.")
    }
}
