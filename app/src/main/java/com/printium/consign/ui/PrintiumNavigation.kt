package com.printium.consign.ui
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
@Composable fun PrintiumNavigation(route:String,enabled:Boolean,actions:List<Pair<String,()->Unit>>){
    Column(Modifier.fillMaxWidth()){
        ConsigniumBrandHeader()
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal=4.dp),horizontalArrangement=Arrangement.spacedBy(4.dp)){
            actions.forEach{(label,action)->TextButton(action,enabled=enabled,modifier=Modifier.heightIn(min=48.dp).testTag("nav-"+label)){Text(label)}}
        }
        HorizontalDivider()
    }
}

@Composable fun PremiumBottomNavigation(route:String,enabled:Boolean,navigate:(String)->Unit){
    Surface(color=PremiumDeep,contentColor=PremiumIvory){
        Column(Modifier.fillMaxWidth()){
            HorizontalDivider(color=PremiumGold,thickness=1.dp)
            BoxWithConstraints(Modifier.fillMaxWidth()){
            val scale=LocalDensity.current.fontScale
            val compact=maxWidth<350.dp||scale>1.1f
            Row(if(compact)Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal=4.dp) else Modifier.fillMaxWidth().padding(horizontal=2.dp),horizontalArrangement=Arrangement.SpaceEvenly){
                premiumTabs.forEach{item->
                    val displayLabel=if(item.id=="settings") "Ajustes" else item.label
                    val active=when(item.id){"catalog"->route in setOf("catalog","inventory");"merchants"->route=="merchants";"reports"->route in setOf("reports","dashboard");else->route==item.id}
                    TextButton(onClick={navigate(item.id)},enabled=enabled,
                        modifier=(if(compact)Modifier.widthIn(min=(84*scale.coerceAtLeast(1f)).dp) else Modifier.weight(1f)).heightIn(min=56.dp).testTag("premium-nav-"+item.id).semantics{selected=active;contentDescription=item.label},
                        colors=ButtonDefaults.textButtonColors(contentColor=if(active)PremiumChampagne else PremiumIvory),
                        contentPadding=PaddingValues(horizontal=2.dp,vertical=5.dp)){
                        Column(horizontalAlignment=Alignment.CenterHorizontally){
                            PremiumIcon(item.icon,if(active)PremiumChampagne else PremiumIvory)
                            Text(displayLabel,Modifier.testTag("premium-nav-label-"+item.id),style=MaterialTheme.typography.labelSmall,textAlign=TextAlign.Center,maxLines=1,softWrap=false)
                        }
                    }
                }
            }
            }
        }
    }
}
