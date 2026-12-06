package com.printium.consign.ui
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
@Composable fun PremiumSettingsScreen(enabled:Boolean,navigate:(String)->Unit){
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
        PremiumSectionTitle(androidx.compose.ui.res.stringResource(com.printium.consign.R.string.premium_settings_title))
        Text("Consignium · Gestão local")
        Text("Seus dados permanecem neste dispositivo. Não há conta ou sincronização obrigatória.")
        listOf(PremiumDestination("delivery","Entregas","delivery"),PremiumDestination("agenda","Agenda","agenda"),
            PremiumDestination("planning","Planejamento","rotation"),PremiumDestination("backup","Backup seguro","backup"),
            PremiumDestination("restore","Restauração","restore")).forEach{
            PremiumModuleCard(it,enabled,{navigate(it.id)},Modifier.fillMaxWidth())
        }
    }
}
