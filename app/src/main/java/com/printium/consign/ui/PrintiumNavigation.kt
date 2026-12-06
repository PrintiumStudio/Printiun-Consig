package com.printium.consign.ui
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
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
    Surface(color=LightSurface,contentColor=LightInk,modifier=Modifier.testTag("light-navigation-surface")){
        Column(Modifier.fillMaxWidth()){
            HorizontalDivider(color=LightOutline,thickness=1.dp)
            BoxWithConstraints(Modifier.fillMaxWidth()){
                val scale=LocalDensity.current.fontScale
                // Keep all five destinations visible at ordinary font sizes on narrow phones.
                // At enlarged font sizes use a genuinely scrollable row with generous measured widths.
                val compact=maxWidth<260.dp||scale>1.1f
                val rowModifier=if(compact) Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                    else Modifier.fillMaxWidth()
                Row(rowModifier,horizontalArrangement=Arrangement.Start){
                    premiumTabs.forEach{item->
                        val displayLabel=if(item.id=="settings") "Ajustes" else item.label
                        val active=when(item.id){"catalog"->route in setOf("catalog","inventory");"merchants"->route=="merchants";"reports"->route in setOf("reports","dashboard");else->route==item.id}
                        val color=if(!enabled) LightMuted else if(active) LightForest else LightInk
                        val cell=if(compact) Modifier.width((110*scale.coerceAtLeast(1f)).dp) else Modifier.weight(1f)
                        Column(cell.heightIn(min=56.dp)
                            .clickable(enabled=enabled,role=Role.Button,onClick={navigate(item.id)})
                            .testTag("premium-nav-"+item.id)
                            .semantics{selected=active;contentDescription=item.label}
                            .padding(horizontal=2.dp,vertical=4.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if(active)LightSage else LightSurface)
                            .padding(vertical=4.dp),
                            horizontalAlignment=Alignment.CenterHorizontally,
                            verticalArrangement=Arrangement.Center){
                            PremiumIcon(item.icon,color)
                            Spacer(Modifier.height(2.dp))
                            Text(displayLabel,Modifier.fillMaxWidth().testTag("premium-nav-label-"+item.id),
                                style=TextStyle(fontSize=10.sp,lineHeight=15.sp,letterSpacing=0.sp),
                                color=color,textAlign=TextAlign.Center,maxLines=1,softWrap=false)
                            Spacer(Modifier.height(3.dp))
                            Box(Modifier.width(24.dp).height(2.dp).clip(RoundedCornerShape(1.dp))
                                .background(if(active)LightGold else LightSurface).testTag("light-nav-indicator-"+item.id))
                        }
                    }
                }
            }
        }
    }
}
