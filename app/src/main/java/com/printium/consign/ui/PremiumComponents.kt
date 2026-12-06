package com.printium.consign.ui
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
    Canvas(Modifier.fillMaxWidth().height(16.dp)){
        val w=size.width;val h=size.height
        val curve=Path().apply{
            if(!reverse){moveTo(0f,0f);cubicTo(w*.35f,h,w*.6f,-h*.3f,w,0f);cubicTo(w*.6f,h*.12f,w*.28f,h*1.1f,0f,h*.45f)}
            else{moveTo(0f,h*.55f);cubicTo(w*.4f,-h*.1f,w*.7f,h*1.2f,w,h*.1f);lineTo(w,h*.5f);cubicTo(w*.68f,h*1.4f,w*.4f,h*.25f,0f,h*.72f)}
            close()
        }
        drawPath(curve,brush=Brush.horizontalGradient(listOf(PremiumGold,PremiumChampagne,PremiumGold)))
    }
}
@Composable fun PremiumModuleCard(item:PremiumDestination,enabled:Boolean,onClick:()->Unit,modifier:Modifier=Modifier){
    val shape=RoundedCornerShape(16.dp)
    val label=if(item.id=="catalog") "Catálogo" else item.label
    Row(modifier.heightIn(min=76.dp).clip(shape).background(Brush.verticalGradient(listOf(Color(0xff166141),PremiumDeep)))
        .border(1.dp,Brush.horizontalGradient(listOf(PremiumGold,Color(0xff3b9468))),shape)
        .clickable(enabled=enabled,role=Role.Button,onClick=onClick).semantics{contentDescription=item.label}.testTag("premium-module-"+item.id).padding(6.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
        Box(Modifier.size(32.dp).clip(RoundedCornerShape(11.dp)).background(PremiumIvory),contentAlignment=Alignment.Center){PremiumIcon(item.icon,PremiumForest)}
        Text(label,Modifier.weight(1f).testTag("premium-module-label-"+item.id),color=if(enabled)PremiumIvory else Color(0xffb0c2b5),fontWeight=FontWeight.SemiBold,fontSize=14.sp,lineHeight=18.sp)
        PremiumIcon("chevron",PremiumChampagne,Modifier.size(10.dp))
    }
}
@Composable fun PremiumSectionTitle(title:String,modifier:Modifier=Modifier){
    Text(title,modifier.semantics{heading()},style=MaterialTheme.typography.headlineSmall,color=LocalContentColor.current,fontWeight=FontWeight.SemiBold)
}
