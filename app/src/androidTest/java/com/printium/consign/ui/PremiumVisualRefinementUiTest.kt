package com.printium.consign.ui

import android.view.WindowManager
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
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
class PremiumVisualRefinementUiTest {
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
    @Test fun PC085I01Header(){
        home();node("premium-header").assertIsDisplayed();node("premium-title").assert(SemanticsMatcher.expectValue(SemanticsProperties.Heading,Unit));noOverflow(node("premium-wordmark"));noOverflow(node("premium-title"))
    }
    @Test fun PC085I02Logo(){
        home();val logo=node("premium-logo");logo.assertContentDescriptionEquals("Marca Consignium")
        val b=logo.fetchSemanticsNode().boundsInRoot
        assertEquals(b.width,b.height,1f)
        assertTrue(b.width<=with(compose.density){76.dp.toPx()}+1f)
        val bitmap=logo.captureToImage().toPixelMap()
        for((x,y) in listOf(0 to 0,(bitmap.width-1) to 0,0 to (bitmap.height-1),(bitmap.width-1) to (bitmap.height-1))){
            val c=bitmap[x,y];assertFalse("white logo corner",c.red>.9f&&c.green>.9f&&c.blue>.9f)
        }
    }
    @Test fun PC085I03Compact320(){home(width=320);noOverflow(node("premium-wordmark"));checkCard("catalog");checkCard("restore")}
    @Test fun PC085I04Normal360(){home(width=360);checkCard("catalog");checkCard("merchants");checkCard("finance")}
    @Test fun PC085I05Wide411(){home(width=411);checkCard("planning");checkCard("reports");checkCard("restore")}
    @Test fun PC085I06Font130(){home(width=360,scale=1.3f);checkCard("catalog");checkCard("planning");checkCard("finance")}
    @Test fun PC085I07Font200(){home(width=320,scale=2f);checkCard("catalog");checkCard("restore")}
    @Test fun PC085I08ShortViewport(){home(width=411,height=280);checkCard("restore");checkCard("catalog")}
    @Test fun PC085I09NavLabels(){
        nav(width=360);listOf("home","catalog","merchants","reports","settings").forEach{tab(it).assertIsDisplayed();touch(tab(it));noOverflow(tabLabel(it),true)}
        tabLabel("settings").assertTextEquals("Ajustes")
    }
    @Test fun PC085I10NavDestinations(){
        val seen=mutableListOf<String>();nav(width=320,scale=2f,dest={seen.add(it)})
        val ids=listOf("home","catalog","merchants","reports","settings")
        ids.forEach{tab(it).performScrollTo().assertIsDisplayed();noOverflow(tabLabel(it),true);tab(it).performClick()}
        tab("settings").assertIsSelected().assertContentDescriptionEquals("Configurações")
        compose.runOnIdle{assertEquals(ids,seen)}
    }
    @Test fun PC085I11TouchAndLabels(){
        home(width=360);premiumModules.forEach{checkCard(it.id)}
        card("catalog").performScrollTo().assertContentDescriptionEquals("Catálogo de Produtos")
    }
    @Test fun PC085I12Routes(){
        val seen=mutableListOf<String>();home(dest={seen.add(it)})
        val expected=listOf("catalog","inventory","merchants","finance","sales","planning","reports","dashboard","backup","restore")
        expected.forEach{card(it).performScrollTo().performClick()};compose.runOnIdle{assertEquals(expected,seen)}
    }
    @Test fun PC085I13Kpi(){
        val zero=model();assertEquals(listOf("0","0",ReceiptRules.money(0),"0"),zero.values)
        val populated=model(4,2,12345,3);home(m=populated)
        listOf("4","2",ReceiptRules.money(12345),"3").forEachIndexed{i,value->kpi(i,value).assertExists()}
        compose.onNodeWithText(populated.period.start+" — "+populated.period.end+" · USD").assertExists()
        compose.onNodeWithText("A repor: produtos centrais no ou abaixo do mínimo").assertExists()
    }
    @Test fun PC085I14LoadingAndError(){
        val loading=premiumHomeModel(DashboardState(filter=filter,loading=true),clock)
        val error=premiumHomeModel(DashboardState(filter=filter,message="Fixture indisponível"),clock)
        assertNull(loading.values);assertNull(error.values)
        var retry=0;home(m=error,retry={retry++});kpi(0,"—").assertExists();kpi(0,"0").assertDoesNotExist()
        node("premium-retry").performScrollTo().performClick();compose.runOnIdle{assertEquals(1,retry)}
    }
    @Test fun PC085I15SystemBars(){
        ActivityScenario.launch(MainActivity::class.java).use{scenario->
            waitTag("premium-home");compose.waitForIdle()
            scenario.onActivity{a->
                val bars=WindowCompat.getInsetsController(a.window,a.window.decorView)
                assertFalse(bars.isAppearanceLightStatusBars);assertFalse(bars.isAppearanceLightNavigationBars)
            }
            card("restore").performScrollTo().performClick();waitTag("backup-go");compose.waitForIdle()
            scenario.onActivity{a->
                val bars=WindowCompat.getInsetsController(a.window,a.window.decorView)
                assertTrue(bars.isAppearanceLightStatusBars)
                if(android.os.Build.VERSION.SDK_INT>=27)assertTrue(bars.isAppearanceLightNavigationBars)
            }
            compose.onNodeWithText("Voltar").performScrollTo().performClick();waitTag("premium-home")
        }
    }
    @Test fun PC085I16SecureRecreation(){
        ActivityScenario.launch(MainActivity::class.java).use{scenario->
            waitTag("premium-home");card("restore").performScrollTo().performClick();waitTag("backup-go")
            node("backup-go").performScrollTo().assertIsNotEnabled();tab("home").assertDoesNotExist()
            scenario.onActivity{assertTrue(it.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0)}
            scenario.recreate();waitTag("backup-go");node("backup-go").performScrollTo().assertIsNotEnabled()
            scenario.onActivity{assertTrue(it.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0)}
            compose.onNodeWithText("Voltar").performScrollTo().performClick();waitTag("premium-home")
            scenario.onActivity{assertEquals(0,it.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE)}
        }
    }
}
