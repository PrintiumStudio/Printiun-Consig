package com.printium.consign.ui
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
@Composable fun PrintiumNavigation(route:String,enabled:Boolean,actions:List<Pair<String,()->Unit>>){
    Column(Modifier.fillMaxWidth()){
        Text("PRINTIUM 3D CONSIGN",style=MaterialTheme.typography.titleMedium,modifier=Modifier.padding(horizontal=12.dp,vertical=4.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal=4.dp),horizontalArrangement=Arrangement.spacedBy(4.dp)){
            actions.forEach{(label,action)->TextButton(action,enabled=enabled,modifier=Modifier.heightIn(min=48.dp).testTag("nav-"+label)){Text(label)}}
        }
        HorizontalDivider()
    }
}
