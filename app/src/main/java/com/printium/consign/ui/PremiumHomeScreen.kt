package com.printium.consign.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.printium.consign.R

@Composable fun PremiumHomeScreen(model:PremiumHomeUiModel,enabled:Boolean,onDestination:(String)->Unit,retry:()->Unit){
    BoxWithConstraints(Modifier.fillMaxSize().background(LightCanvas)){
        val scale=LocalDensity.current.fontScale
        val twoColumns=maxWidth>=340.dp&&scale<=1.35f
        val kpiColumns=if(maxWidth>=700.dp&&scale<=1.1f)4 else if(maxWidth>=300.dp&&scale<=1.5f)2 else 1
        val horizontalKpi=maxWidth>=350.dp&&scale<=1.1f
        val logoSize=if(maxWidth>=392.dp)68.dp else 60.dp
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).testTag("premium-home"),horizontalAlignment=Alignment.CenterHorizontally){
            Column(Modifier.fillMaxWidth().background(LightForest).testTag("light-header-surface")){
                if(twoColumns){
                    Row(Modifier.fillMaxWidth().padding(horizontal=24.dp,vertical=10.dp).testTag("premium-header"),
                        horizontalArrangement=Arrangement.spacedBy(12.dp,Alignment.CenterHorizontally),verticalAlignment=Alignment.CenterVertically){
                        PremiumBrandLogo(logoSize,"Marca Consignium",Modifier.testTag("premium-logo"))
                        Text("Consignium",Modifier.weight(1f,fill=false).testTag("premium-wordmark"),style=TextStyle(fontSize=26.sp,lineHeight=34.sp,letterSpacing=0.sp,fontWeight=FontWeight.Bold),color=LightSurface,textAlign=TextAlign.Center)
                    }
                }else{
                    Column(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=8.dp).testTag("premium-header"),
                        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(4.dp)){
                        PremiumBrandLogo(logoSize,"Marca Consignium",Modifier.testTag("premium-logo"))
                        Text("Consignium",Modifier.fillMaxWidth().testTag("premium-wordmark"),style=TextStyle(fontSize=24.sp,lineHeight=32.sp,letterSpacing=0.sp,fontWeight=FontWeight.Bold),color=LightSurface,textAlign=TextAlign.Center)
                    }
                }
                PremiumRibbon()
            }
            Spacer(Modifier.height(16.dp))
            Text(androidx.compose.ui.res.stringResource(R.string.premium_home_title),Modifier.fillMaxWidth().padding(horizontal=12.dp).semantics{heading()}.testTag("premium-title"),style=TextStyle(fontSize=24.sp,lineHeight=32.sp,letterSpacing=0.sp,fontWeight=FontWeight.Bold),color=LightForest,textAlign=TextAlign.Center)
            Text("Gestão inteligente de consignados",Modifier.fillMaxWidth().padding(horizontal=16.dp),style=TextStyle(fontSize=14.sp,lineHeight=20.sp),color=LightMuted,textAlign=TextAlign.Center)
            Spacer(Modifier.height(14.dp))
            Surface(Modifier.fillMaxWidth().padding(horizontal=16.dp).testTag("premium-kpi-grid"),
                shape=RoundedCornerShape(16.dp),color=LightSurface,shadowElevation=2.dp,
                border=androidx.compose.foundation.BorderStroke(1.dp,LightOutline)){
                Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                    val labels=listOf("Produtos","Stands","Vendas · 7 dias","A repor")
                    val icons=listOf("products","stands","sales","rotation")
                    labels.indices.chunked(kpiColumns).forEachIndexed{rowIndex,indices->
                        if(rowIndex>0)HorizontalDivider(color=LightOutline)
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                            indices.forEach{i->
                                Column(Modifier.weight(1f).testTag("premium-kpi-"+i)){
                                    if(horizontalKpi){
                                        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                                            LightKpiIcon(icons[i],i)
                                            Column(Modifier.weight(1f)){LightKpiText(labels[i],model.values?.get(i)?:"—",i)}
                                        }
                                    }else{
                                        Column(Modifier.fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(4.dp)){
                                            LightKpiIcon(icons[i],i)
                                            LightKpiText(labels[i],model.values?.get(i)?:"—",i,center=true)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Text(model.period.start+" — "+model.period.end+" · USD",style=TextStyle(fontSize=12.sp,lineHeight=18.sp),color=LightForest,textAlign=TextAlign.Center,
                        modifier=Modifier.fillMaxWidth().clip(RoundedCornerShape(9.dp)).background(LightSage).padding(6.dp).testTag("light-period"))
                    Text("A repor: produtos centrais no ou abaixo do mínimo",style=TextStyle(fontSize=12.sp,lineHeight=18.sp),color=LightMuted,textAlign=TextAlign.Center,modifier=Modifier.fillMaxWidth())
                    if(model.loading)LinearProgressIndicator(Modifier.fillMaxWidth().testTag("premium-loading"),color=LightForest)
                    model.error?.let{Text(it,color=LightInk);TextButton(retry,enabled=enabled,modifier=Modifier.testTag("premium-retry"),colors=ButtonDefaults.textButtonColors(contentColor=LightForest)){Text("Tentar novamente")}}
                }
            }
            Column(Modifier.padding(horizontal=16.dp,vertical=16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
                premiumModules.chunked(if(twoColumns)2 else 1).forEach{items->
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)){
                        items.forEach{item->PremiumModuleCard(item,enabled,{onDestination(item.id)},Modifier.weight(1f))}
                    }
                }
            }
        }
    }
}

@Composable private fun LightKpiIcon(icon:String,index:Int){
    Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(LightSage).testTag("light-kpi-icon-"+index),contentAlignment=Alignment.Center){
        PremiumIcon(icon,LightForest)
    }
}
@Composable private fun LightKpiText(label:String,value:String,index:Int,center:Boolean=false){
    val align=if(center)TextAlign.Center else TextAlign.Start
    Text(label,Modifier.fillMaxWidth(),style=TextStyle(fontSize=13.sp,lineHeight=18.sp),color=LightMuted,textAlign=align)
    Text(value,Modifier.fillMaxWidth().testTag("light-kpi-value-"+index),style=TextStyle(fontSize=20.sp,lineHeight=26.sp,fontWeight=FontWeight.Bold,letterSpacing=0.sp),color=LightForest,textAlign=align)
}
