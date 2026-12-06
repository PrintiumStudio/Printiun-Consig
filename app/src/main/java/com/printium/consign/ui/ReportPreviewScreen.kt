package com.printium.consign.ui
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.printium.consign.domain.*

@Composable fun ReportPreviewScreen(r:ReportSnapshot,busy:Boolean,message:String?,save:(Uri,String)->Unit,back:()->Unit){
    val pdf=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")){it?.let{u->save(u,"pdf")}}
    val csv=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")){it?.let{u->save(u,"csv")}}
    var page by remember(r.digest){mutableIntStateOf(0)}
    Column(Modifier.fillMaxSize().padding(16.dp)){
        Text("Prévia — "+r.kind);Text("${r.rows.size} registros | "+r.digest.take(16));Text("Arquivos legíveis fora do sandbox. Escolha um destino de confiança.")
        message?.let{Text(it)}
        Row{Button({pdf.launch(CsvRules.filename(r,"pdf"))},enabled=!busy){Text("PDF")};Spacer(Modifier.width(8.dp));Button({csv.launch(CsvRules.filename(r,"csv"))},enabled=!busy){Text("CSV")}}
        LazyColumn(Modifier.weight(1f)){
            item{r.notes.forEach{Text(it)}}
            items(r.rows.drop(page*50).take(50)){row->Text(r.headers.zip(row).joinToString("\n"){(h,c)->h+": "+(c.text?:"—")});HorizontalDivider()}
        }
        Row{TextButton({page--},enabled=page>0){Text("Anterior")};TextButton({page++},enabled=(page+1)*50<r.rows.size){Text("Próxima")};TextButton(back,enabled=!busy){Text("Voltar")}}
    }
}
