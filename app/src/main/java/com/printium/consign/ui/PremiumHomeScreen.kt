package com.printium.consign.ui
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.printium.consign.R

@Composable fun PremiumHomeScreen(model:PremiumHomeUiModel,enabled:Boolean,onDestination:(String)->Unit,retry:()->Unit){
    BoxWithConstraints(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(PremiumDeep,PremiumForest,PremiumDeep)))){
        val scale=LocalDensity.current.fontScale
        val twoColumns=maxWidth>=340.dp&&scale<=1.35f
        val kpiColumns=if(maxWidth>=480.dp&&scale<=1.1f)4 else if(maxWidth>=300.dp&&scale<=1.5f)2 else 1
        val logoSize=if(maxWidth>=392.dp)76.dp else 64.dp
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).testTag("premium-home"),horizontalAlignment=Alignment.CenterHorizontally){
            PremiumRibbon()
            if(twoColumns){
                Row(Modifier.fillMaxWidth().padding(horizontal=16.dp).testTag("premium-header"),horizontalArrangement=Arrangement.spacedBy(10.dp,Alignment.CenterHorizontally),verticalAlignment=Alignment.CenterVertically){
                    PremiumBrandLogo(logoSize,"Marca Consignium",Modifier.testTag("premium-logo"))
                    Text("Consignium",Modifier.weight(1f).testTag("premium-wordmark"),style=TextStyle(fontSize=26.sp,lineHeight=34.sp,letterSpacing=0.sp,fontWeight=FontWeight.Bold),color=PremiumIvory,textAlign=TextAlign.Start)
                }
            }else{
                Column(Modifier.fillMaxWidth().padding(horizontal=12.dp).testTag("premium-header"),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(4.dp)){
                    PremiumBrandLogo(logoSize,"Marca Consignium",Modifier.testTag("premium-logo"))
                    Text("Consignium",Modifier.fillMaxWidth().testTag("premium-wordmark"),style=TextStyle(fontSize=24.sp,lineHeight=32.sp,letterSpacing=0.sp,fontWeight=FontWeight.Bold),color=PremiumIvory,textAlign=TextAlign.Center)
                }
            }
            Box(Modifier.padding(vertical=4.dp).width(100.dp).height(2.dp).background(PremiumGold))
            Text(androidx.compose.ui.res.stringResource(R.string.premium_home_title),Modifier.fillMaxWidth().padding(horizontal=12.dp).semantics{heading()}.testTag("premium-title"),style=TextStyle(fontSize=24.sp,lineHeight=32.sp,letterSpacing=0.sp,fontWeight=FontWeight.Bold),color=PremiumIvory,textAlign=TextAlign.Center)
            Text("Gestão inteligente de consignados",Modifier.padding(horizontal=16.dp),color=PremiumIvory,fontSize=14.sp,textAlign=TextAlign.Center)
            Spacer(Modifier.height(10.dp))
            Column(Modifier.fillMaxWidth().padding(horizontal=16.dp).border(1.dp,PremiumGold,RoundedCornerShape(18.dp)).padding(10.dp).testTag("premium-kpi-grid"),verticalArrangement=Arrangement.spacedBy(6.dp)){
                val labels=listOf("Produtos","Stands","Vendas · 7 dias","A repor")
                val icons=listOf("products","stands","sales","rotation")
                labels.indices.chunked(kpiColumns).forEach{indices->
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                        indices.forEach{i->
                            Column(Modifier.weight(1f).testTag("premium-kpi-"+i),horizontalAlignment=Alignment.CenterHorizontally){
                                PremiumIcon(icons[i],PremiumChampagne)
                                Text(labels[i],color=PremiumIvory,fontSize=13.sp,textAlign=TextAlign.Center)
                                Text(model.values?.get(i)?:"—",color=PremiumIvory,fontWeight=FontWeight.Bold,fontSize=20.sp,textAlign=TextAlign.Center)
                            }
                        }
                    }
                }
                Text(model.period.start+" — "+model.period.end+" · USD",color=PremiumChampagne,fontSize=12.sp,textAlign=TextAlign.Center,modifier=Modifier.fillMaxWidth())
                Text("A repor: produtos centrais no ou abaixo do mínimo",color=PremiumIvory,fontSize=12.sp,textAlign=TextAlign.Center,modifier=Modifier.fillMaxWidth())
                if(model.loading)LinearProgressIndicator(Modifier.fillMaxWidth().testTag("premium-loading"),color=PremiumGold)
                model.error?.let{Text(it,color=PremiumIvory);TextButton(retry,enabled=enabled,modifier=Modifier.testTag("premium-retry"),colors=ButtonDefaults.textButtonColors(contentColor=PremiumChampagne)){Text("Tentar novamente")}}
            }
            Column(Modifier.padding(horizontal=16.dp,vertical=12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                premiumModules.chunked(if(twoColumns)2 else 1).forEach{items->
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        items.forEach{item->PremiumModuleCard(item,enabled,{onDestination(item.id)},Modifier.weight(1f))}
                    }
                }
            }
            PremiumRibbon(reverse=true)
        }
    }
}
