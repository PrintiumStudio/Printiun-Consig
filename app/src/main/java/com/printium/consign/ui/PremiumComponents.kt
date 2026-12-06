package com.printium.consign.ui
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
data class PremiumDestination(val id:String,val label:String,val icon:String)
val premiumModules=listOf(
    PremiumDestination("catalog","Catálogo de Produtos","catalog"),PremiumDestination("inventory","Estoque","inventory"),
    PremiumDestination("merchants","Parceiros & Stands","partners"),PremiumDestination("finance","Acertos Semanais","settlement"),
    PremiumDestination("sales","Vendas & Contagem","sales"),PremiumDestination("planning","Reposição & Rotação","rotation"),
    PremiumDestination("reports","Relatórios","reports"),PremiumDestination("dashboard","Dashboard","dashboard"),
    PremiumDestination("backup","Backup Seguro","backup"),PremiumDestination("restore","Restauração","restore"))
val premiumTabs=listOf(PremiumDestination("home","Início","home"),PremiumDestination("catalog","Produtos","products"),
    PremiumDestination("merchants","Stands","stands"),PremiumDestination("reports","Relatórios","reports"),
    PremiumDestination("settings","Configurações","settings"))
@Composable fun PremiumRibbon(reverse:Boolean=false){
    // Only one quiet transition at the forest header. Retain the public signature.
    if(!reverse)Canvas(Modifier.fillMaxWidth().height(16.dp)){
        val w=size.width;val h=size.height
        val edge=Path().apply{moveTo(0f,h*.15f);cubicTo(w*.34f,h*1.3f,w*.70f,-h*.15f,w,h*.16f)}
        val fill=Path().apply{
            moveTo(0f,h*.15f);cubicTo(w*.34f,h*1.3f,w*.70f,-h*.15f,w,h*.16f)
            lineTo(w,h);lineTo(0f,h);close()
        }
        drawPath(fill,LightCanvas)
        drawPath(edge,LightGold,style=Stroke(width=1.5.dp.toPx()))
    }
}
@Composable fun PremiumModuleCard(item:PremiumDestination,enabled:Boolean,onClick:()->Unit,modifier:Modifier=Modifier){
    val shape=RoundedCornerShape(14.dp)
    val label=when(item.id){
        "catalog"->"Catálogo"
        "merchants"->"Parceiros e stands"
        "finance"->"Acertos semanais"
        "sales"->"Vendas e contagem"
        "planning"->"Reposição e rotação"
        "backup"->"Backup seguro"
        else->item.label
    }
    Row(modifier.heightIn(min=72.dp).shadow(1.dp,shape).clip(shape).background(LightSurface)
        .border(1.dp,LightOutline,shape)
        .clickable(enabled=enabled,role=Role.Button,onClick=onClick).semantics{contentDescription=item.label}.testTag("premium-module-"+item.id).padding(8.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
        Box(Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(LightSage),contentAlignment=Alignment.Center){PremiumIcon(item.icon,LightForest)}
        Text(label,Modifier.weight(1f).testTag("premium-module-label-"+item.id),style=TextStyle(fontSize=14.sp,lineHeight=19.sp,fontWeight=FontWeight.SemiBold,letterSpacing=0.sp),color=if(enabled)LightInk else LightMuted)
        PremiumIcon("chevron",LightGoldDark,Modifier.size(10.dp))
    }
}
@Composable fun PremiumSectionTitle(title:String,modifier:Modifier=Modifier){
    Text(title,modifier.semantics{heading()},style=MaterialTheme.typography.headlineSmall,color=LocalContentColor.current,fontWeight=FontWeight.SemiBold)
}
