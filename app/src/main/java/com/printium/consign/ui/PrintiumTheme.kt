package com.printium.consign.ui
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val ConsigniumForest=Color(0xff073c2b)
val ConsigniumGold=Color(0xffe9c45c)
val PremiumDeep=Color(0xff032c20)
val PremiumForest=Color(0xff064731)
val PremiumGreen=Color(0xff16844f)
val PremiumGold=Color(0xffd4af37)
val PremiumChampagne=Color(0xffffe39b)
val PremiumIvory=Color(0xfff5f8f2)

// Scoped Premium Light tokens. Existing operational color scheme remains unchanged.
val LightCanvas=Color(0xfff7f5f0)
val LightSurface=Color.White
val LightSage=Color(0xffe7eee3)
val LightForest=ConsigniumForest
val LightGold=Color(0xffc49a38)
val LightInk=Color(0xff172b23)
val LightMuted=Color(0xff4e6257)
val LightOutline=Color(0xffdadfd7)
val LightGoldDark=Color(0xff85651b)

@Composable fun PrintiumTheme(content:@Composable ()->Unit){
    val colors=lightColorScheme(primary=PremiumForest,onPrimary=Color.White,
        primaryContainer=Color(0xffd9eee1),onPrimaryContainer=PremiumDeep,
        secondary=Color(0xff735600),onSecondary=Color.White,
        secondaryContainer=Color(0xffffe9b6),onSecondaryContainer=Color(0xff362800),
        background=PremiumIvory,onBackground=PremiumDeep,surface=PremiumIvory,onSurface=PremiumDeep,
        surfaceVariant=Color(0xffe3ece5),onSurfaceVariant=Color(0xff334d40),
        outline=Color(0xff62776c),error=Color(0xffa42124),onError=Color.White)
    MaterialTheme(colorScheme=colors,shapes=Shapes(
        extraSmall=RoundedCornerShape(8.dp),small=RoundedCornerShape(12.dp),
        medium=RoundedCornerShape(16.dp),large=RoundedCornerShape(20.dp),extraLarge=RoundedCornerShape(24.dp))){
        Surface(Modifier.fillMaxSize(),color=colors.background,content=content)
    }
}
