package com.printium.consign.ui
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

val ConsigniumForest=Color(0xff073c2b)
val ConsigniumGold=Color(0xffe9c45c)

@Composable fun PrintiumTheme(content:@Composable ()->Unit){
    val dark=isSystemInDarkTheme()
    val colors=if(dark)darkColorScheme(
        primary=ConsigniumGold,onPrimary=Color(0xff173327),
        primaryContainer=Color(0xff18543c),onPrimaryContainer=Color(0xfff3fff7),
        secondary=Color(0xff9ed7b5),onSecondary=Color(0xff113c28),
        background=Color(0xff101c17),onBackground=Color(0xffe6f2e9),
        surface=Color(0xff15251d),onSurface=Color(0xffe6f2e9)
    )else lightColorScheme(
        primary=Color(0xff176044),onPrimary=Color.White,
        primaryContainer=Color(0xffdbf2e4),onPrimaryContainer=ConsigniumForest,
        secondary=Color(0xff765600),onSecondary=Color.White,
        secondaryContainer=Color(0xffffe6a1),onSecondaryContainer=Color(0xff392900),
        background=Color(0xfff7faf7),onBackground=Color(0xff17251d),
        surface=Color(0xfff7faf7),onSurface=Color(0xff17251d)
    )
    MaterialTheme(colorScheme=colors){
        Surface(Modifier.fillMaxSize(),color=colors.background,content=content)
    }
}
