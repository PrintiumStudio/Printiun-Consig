package com.printium.consign.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.printium.consign.R

// The original artwork and launcher remain byte-identical; mask only exterior corners in UI.
@Composable fun PremiumBrandLogo(size:Dp,description:String?,modifier:Modifier=Modifier){
    Image(painterResource(R.drawable.consignium_logo),contentDescription=description,modifier=modifier.size(size).clip(RoundedCornerShape(percent=24)))
}

@Composable fun ConsigniumBrandHeader(){
    Surface(color=PremiumDeep,contentColor=Color.White,modifier=Modifier.fillMaxWidth()){
        Row(Modifier.padding(horizontal=12.dp,vertical=8.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
            PremiumBrandLogo(48.dp,null)
            Text(stringResource(R.string.app_name),style=MaterialTheme.typography.titleLarge)
        }
    }
}

@Composable fun ConsigniumStartup(){
    Surface(Modifier.fillMaxSize(),color=ConsigniumForest,contentColor=Color.White){
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally){
            Image(painterResource(R.drawable.consignium_logo),contentDescription=null,modifier=Modifier.size(144.dp))
            Spacer(Modifier.height(16.dp))
            Text(stringResource(R.string.app_name),style=MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(16.dp))
            CircularProgressIndicator(color=ConsigniumGold)
            Spacer(Modifier.height(12.dp))
            Text("Verificando recuperação...",style=MaterialTheme.typography.bodyMedium)
        }
    }
}
