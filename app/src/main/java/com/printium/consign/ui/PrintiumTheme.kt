package com.printium.consign.ui
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
@Composable fun PrintiumTheme(content:@Composable ()->Unit){
    val dark=isSystemInDarkTheme()
    val colors=if(dark)darkColorScheme(primary=Color(0xffa7c7ff),onPrimary=Color(0xff092d60),secondary=Color(0xff83d5c8),onSecondary=Color(0xff00382f))else lightColorScheme(primary=Color(0xff163e73),onPrimary=Color.White,secondary=Color(0xff00695d),onSecondary=Color.White)
    MaterialTheme(colorScheme=colors,content=content)
}
