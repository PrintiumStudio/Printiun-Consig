package com.printium.consign.ui

import android.view.WindowManager
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.test.core.app.ActivityScenario
import com.printium.consign.MainActivity
import com.printium.consign.domain.*
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import org.junit.*
import org.junit.Assert.*

@OptIn(ExperimentalTestApi::class)
class PremiumLightRefinementUiTest {
    @get:Rule val compose=createComposeRule()
    private val clock=Clock.fixed(Instant.parse("2026-12-06T12:00:00Z"),ZoneOffset.UTC)
    private val filter=ReportFilter(DashboardRules.window(7,clock))
    private fun model(products:Int=0,stands:Int=0,net:Long=0,low:Int=0):PremiumHomeUiModel{
        val snapshot=DashboardSnapshot(filter,clock.millis(),DashboardTotals(net=net),CashTotals(),StockTotals(0,0,0,low,0),0,stands,products,0,emptyList(),emptyList())
        return premiumHomeModel(DashboardState(filter=filter,dashboard=snapshot),clock)
    }
    private fun home(width:Int=411,scale:Float=1f,height:Int=650,m:PremiumHomeUiModel=model(),enabled:Boolean=true,dest:(String)->Unit={},retry:()->Unit={}){
        compose.setContent{
            val d=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density,scale)){
                PrintiumTheme{Box(Modifier.width(width.dp).height(height.dp)){PremiumHomeScreen(m,enabled,dest,retry)}}
            }
        }
    }
    private fun nav(width:Int=360,scale:Float=1f,enabled:Boolean=true,route:String="settings",dest:(String)->Unit={}){
        compose.setContent{
            val d=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density,scale)){
                PrintiumTheme{Box(Modifier.width(width.dp)){PremiumBottomNavigation(route,enabled,dest)}}
            }
        }
    }
    private fun node(tag:String,unmerged:Boolean=false)=compose.onNodeWithTag(tag,useUnmergedTree=unmerged)
    private fun card(id:String)=node("premium-module-"+id)
    private fun label(id:String)=node("premium-module-label-"+id,true)
    private fun tab(id:String)=node("premium-nav-"+id)
    private fun tabLabel(id:String)=node("premium-nav-label-"+id,true)
    private fun noOverflow(n:SemanticsNodeInteraction,single:Boolean=false){
        val layouts=mutableListOf<TextLayoutResult>()
        n.performSemanticsAction(SemanticsActions.GetTextLayoutResult){action->assertTrue(action(layouts))}
        assertTrue(layouts.isNotEmpty())
        layouts.forEach{assertFalse("text overflow",it.hasVisualOverflow);if(single)assertEquals(1,it.lineCount)}
    }
    private fun touch(n:SemanticsNodeInteraction){
        val b=n.fetchSemanticsNode().boundsInRoot
        val min=with(compose.density){48.dp.toPx()}
        assertTrue("touch width "+b.width,b.width>=min-1f)
        assertTrue("touch height "+b.height,b.height>=min-1f)
    }
    private fun checkCard(id:String){
        card(id).performScrollTo().assertIsDisplayed();touch(card(id));noOverflow(label(id))
    }
    private fun waitTag(tag:String){compose.waitUntil(30_000){compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()}}
    private fun kpi(i:Int,value:String)=compose.onNode(hasText(value) and hasAnyAncestor(hasTestTag("premium-kpi-"+i)))
    // Sample the interior of actual rendered nodes; exclude edge antialiasing.
    private fun colorFraction(n:SemanticsNodeInteraction,expected:Color,minFraction:Float){
        val image=n.captureToImage().toPixelMap()
        var matching=0;var count=0
        for(y in image.height/10 until image.height-image.height/10 step 2){
            for(x in image.width/10 until image.width-image.width/10 step 2){
                val p=image[x,y]
                if(kotlin.math.abs(p.red-expected.red)<.04f&&kotlin.math.abs(p.green-expected.green)<.04f&&kotlin.math.abs(p.blue-expected.blue)<.04f)matching++
                count++
            }
        }
        assertTrue("surface sample empty",count>0)
        assertTrue("expected "+expected+" fraction="+matching.toFloat()/count,matching.toFloat()/count>=minFraction)
    }
    private fun contrast(a:Color,b:Color):Float{
        val x=a.luminance();val y=b.luminance()
        return (maxOf(x,y)+.05f)/(minOf(x,y)+.05f)
    }
    @Test fun PC085AI01Brand(){
        home();colorFraction(node("light-header-surface"),LightForest,.45f)
        val logo=node("premium-logo");logo.assertContentDescriptionEquals("Marca Consignium")
        val b=logo.fetchSemanticsNode().boundsInRoot
        assertEquals(b.width,b.height,1f);assertTrue(b.width<=with(compose.density){76.dp.toPx()}+1f)
        noOverflow(node("premium-wordmark"));assertTrue(contrast(LightSurface,LightForest)>=4.5f)
    }
    @Test fun PC085AI02CanvasKpi(){
        home();colorFraction(node("premium-kpi-grid"),LightSurface,.38f)
        // Capture the heading region, which sits directly on the ivory canvas.
        colorFraction(node("premium-title"),LightCanvas,.35f)
    }
    @Test fun PC085AI03KpiIconsContrast(){
        home();for(i in 0..3){
            colorFraction(node("light-kpi-icon-"+i),LightSage,.4f)
            noOverflow(node("light-kpi-value-"+i))
        }
        assertTrue(contrast(LightForest,LightSurface)>=4.5f)
        assertTrue(contrast(LightMuted,LightSurface)>=4.5f)
        assertTrue(contrast(LightForest,LightSage)>=4.5f)
    }
    @Test fun PC085AI04KpiLayout(){
        home(width=360)
        val b=(0..3).map{node("premium-kpi-"+it).fetchSemanticsNode().boundsInRoot}
        assertTrue(b[0].left<b[1].left&&b[2].left<b[3].left)
        assertEquals(b[0].top,b[1].top,1f);assertEquals(b[2].top,b[3].top,1f)
        assertTrue(b[0].bottom<=b[2].top+1f)
        node("light-period").performScrollTo().assertTextEquals(model().period.start+" — "+model().period.end+" · USD")
        compose.onNodeWithText("A repor: produtos centrais no ou abaixo do mínimo").assertExists()
    }
    @Test fun PC085AI05WhiteCards(){
        home(width=360)
        for(id in listOf("catalog","inventory","finance","backup")){
            checkCard(id);colorFraction(card(id),LightSurface,.42f)
        }
        assertTrue(contrast(LightInk,LightSurface)>=4.5f)
        assertTrue(contrast(LightGoldDark,LightSurface)>=3f)
    }
    @Test fun PC085AI06RoutesAndNames(){
        val seen=mutableListOf<String>();home(dest={seen.add(it)})
        val expected=listOf("catalog","inventory","merchants","finance","sales","planning","reports","dashboard","backup","restore")
        expected.forEach{id->
            card(id).performScrollTo().assertContentDescriptionEquals(premiumModules.single{it.id==id}.label)
            card(id).performClick()
        }
        compose.runOnIdle{assertEquals(expected,seen)}
    }
    @Test fun PC085AI07FiveTabs(){
        nav(width=320,route="home")
        val ids=listOf("home","catalog","merchants","reports","settings")
        var end=0f
        ids.forEachIndexed{i,id->
            tab(id).assertIsDisplayed();touch(tab(id));noOverflow(tabLabel(id),true)
            val bounds=tab(id).fetchSemanticsNode().boundsInRoot
            if(i>0)assertTrue(bounds.left>=end-1f)
            end=bounds.right
        }
    }
    @Test fun PC085AI08Selected(){
        nav(width=360,route="settings")
        tab("settings").assertIsSelected().assertContentDescriptionEquals("Configurações")
        tab("home").assertIsNotSelected()
        colorFraction(tab("settings"),LightSage,.35f)
        colorFraction(tab("home"),LightSurface,.45f)
        colorFraction(node("light-nav-indicator-settings",true),LightGold,.6f)
        tabLabel("settings").assertTextEquals("Ajustes")
    }
    @Test fun PC085AI09LargeFontNav(){
        val seen=mutableListOf<String>();nav(width=320,scale=2f,dest={seen.add(it)})
        val ids=listOf("home","catalog","merchants","reports","settings")
        ids.forEach{tab(it).performScrollTo().assertIsDisplayed();noOverflow(tabLabel(it),true);tab(it).performClick()}
        compose.runOnIdle{assertEquals(ids,seen)}
    }
    @Test fun PC085AI10Disabled(){
        var calls=0
        compose.setContent{PrintiumTheme{Column(Modifier.fillMaxSize()){
            Box(Modifier.weight(1f)){PremiumHomeScreen(model(),false,{calls++},{calls++})}
            PremiumBottomNavigation("home",false){calls++}
        }}}
        tab("home").assertIsNotEnabled()
        card("catalog").performScrollTo().assertIsNotEnabled()
        card("restore").performScrollTo().assertIsNotEnabled()
        compose.runOnIdle{assertEquals(0,calls)}
    }
    @Test fun PC085AI11Font130(){
        home(width=360,scale=1.3f);noOverflow(node("premium-title"));checkCard("merchants");checkCard("planning")
    }
    @Test fun PC085AI12Font200(){
        home(width=320,scale=2f);noOverflow(node("premium-wordmark"));checkCard("finance");checkCard("restore")
    }
    @Test fun PC085AI13ShortLandscape(){
        home(width=411,height=280);checkCard("restore");checkCard("catalog")
    }
    @Test fun PC085AI14KpiStates(){
        val loading=premiumHomeModel(DashboardState(filter=filter,loading=true),clock)
        val error=premiumHomeModel(DashboardState(filter=filter,message="Fixture indisponível"),clock)
        assertNull(loading.values);assertNull(error.values)
        assertEquals(listOf("0","0",ReceiptRules.money(0),"0"),model().values)
        val populated=model(4,2,12345,3)
        var retry=0
        var current by mutableStateOf(populated)
        compose.setContent{PrintiumTheme{PremiumHomeScreen(current,true,{},{retry++})}}
        listOf("4","2",ReceiptRules.money(12345),"3").forEachIndexed{i,value->kpi(i,value).assertExists()}
        compose.runOnIdle{current=loading}
        kpi(0,"—").assertExists();node("premium-loading").assertExists();kpi(0,"0").assertDoesNotExist()
        compose.runOnIdle{current=error}
        node("premium-retry").performScrollTo().performClick();compose.runOnIdle{assertEquals(1,retry)}
    }
    @Test fun PC085AI15ActualBars(){
        ActivityScenario.launch(MainActivity::class.java).use{scenario->
            waitTag("premium-home");compose.waitForIdle()
            scenario.onActivity{a->
                val bars=WindowCompat.getInsetsController(a.window,a.window.decorView)
                assertFalse(bars.isAppearanceLightStatusBars);assertFalse(bars.isAppearanceLightNavigationBars)
            }
            colorFraction(node("light-navigation-surface"),LightSurface,.40f)
            card("restore").performScrollTo().performClick();waitTag("backup-go")
            scenario.onActivity{a->
                val bars=WindowCompat.getInsetsController(a.window,a.window.decorView)
                assertTrue(bars.isAppearanceLightStatusBars)
                if(android.os.Build.VERSION.SDK_INT>=27)assertTrue(bars.isAppearanceLightNavigationBars)
            }
            compose.onNodeWithText("Voltar").performScrollTo().performClick();waitTag("premium-home")
        }
    }
    @Test fun PC085AI16SecureRecovery(){
        ActivityScenario.launch(MainActivity::class.java).use{scenario->
            waitTag("premium-home");card("restore").performScrollTo().performClick();waitTag("backup-go")
            node("backup-go").performScrollTo().assertIsNotEnabled();tab("home").assertDoesNotExist()
            scenario.onActivity{assertTrue(it.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0)}
            scenario.recreate();waitTag("backup-go")
            scenario.onActivity{assertTrue(it.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0)}
            node("backup-go").performScrollTo().assertIsNotEnabled()
            compose.onNodeWithText("Voltar").performScrollTo().performClick();waitTag("premium-home")
            scenario.onActivity{assertEquals(0,it.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE)}
        }
    }
}
