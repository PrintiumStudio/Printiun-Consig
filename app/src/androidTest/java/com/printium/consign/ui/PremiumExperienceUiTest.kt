package com.printium.consign.ui

import android.view.WindowManager
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.printium.consign.ConsignApplication
import com.printium.consign.MainActivity
import com.printium.consign.domain.*
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*

class PremiumExperienceUiTest {
    @get:Rule val compose=createComposeRule()
    private val clock=Clock.fixed(Instant.parse("2026-12-06T12:00:00Z"),ZoneOffset.UTC)
    private val filter=ReportFilter(DashboardRules.window(7,clock))
    private fun snapshot(f:ReportFilter=filter,products:Int=0,stands:Int=0,net:Long=0,low:Int=0)=
        DashboardSnapshot(f,clock.millis(),DashboardTotals(net=net),CashTotals(),StockTotals(0,0,0,low,0),0,stands,products,0,emptyList(),emptyList())
    private fun model(s:DashboardState=DashboardState(filter=filter,dashboard=snapshot()))=premiumHomeModel(s,clock)
    private fun home(m:PremiumHomeUiModel=model(),enabled:Boolean=true,dest:(String)->Unit={},retry:()->Unit={}){
        compose.setContent{PrintiumTheme{PremiumHomeScreen(m,enabled,dest,retry)}}
    }
    private fun module(id:String)=compose.onNodeWithTag("premium-module-"+id)
    private fun nav(id:String)=compose.onNodeWithTag("premium-nav-"+id)
    private fun kpi(i:Int,value:String)=compose.onNode(hasText(value) and hasAnyAncestor(hasTestTag("premium-kpi-"+i)))
    private fun waitTag(tag:String){compose.waitUntil(30_000){compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()}}
    @Test fun PC084I01Home(){
        home();compose.onNodeWithTag("premium-logo").assertExists();compose.onNodeWithText("Painel Principal").assertExists()
    }
    @Test fun PC084I02Zero(){
        home();kpi(0,"0").assertExists();kpi(1,"0").assertExists();kpi(2,ReceiptRules.money(0)).assertExists();kpi(3,"0").assertExists()
    }
    @Test fun PC084I03Loading(){
        home(model(DashboardState(filter=filter,loading=true)));kpi(0,"—").assertExists();compose.onNodeWithTag("premium-loading").assertExists();kpi(0,"0").assertDoesNotExist()
    }
    @Test fun PC084I04Retry(){
        var calls=0;home(model(DashboardState(filter=filter,message="Dados indisponíveis")),retry={calls++})
        compose.onNodeWithText("Dados indisponíveis").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("premium-retry").performScrollTo().performClick();compose.runOnIdle{assertEquals(1,calls)}
    }
    @Test fun PC084I05Window(){
        val wrong=ReportFilter(DashboardRules.window(28,clock))
        assertNull(model(DashboardState(filter=wrong,dashboard=snapshot(wrong,products=99))).values)
        val scoped=filter.copy(merchantId="fixture")
        assertNull(model(DashboardState(filter=scoped,dashboard=snapshot(scoped,products=99))).values)
        assertEquals(filter.window,model().period)
    }
    @Test fun PC084I06Money(){
        home(model(DashboardState(filter=filter,dashboard=snapshot(products=4,stands=2,net=12345,low=3))))
        kpi(2,ReceiptRules.money(12345)).assertExists();kpi(3,"3").assertExists()
        compose.onNodeWithText("A repor: produtos centrais no ou abaixo do mínimo").assertExists()
    }
    @Test fun PC084I07Cards(){
        val seen=mutableListOf<String>();home(dest={seen.add(it)})
        val expected=listOf("catalog","inventory","merchants","finance","sales","planning","reports","dashboard","backup","restore")
        expected.forEach{module(it).performScrollTo().performClick()}
        compose.runOnIdle{assertEquals(expected,seen)}
    }
    @Test fun PC084I08Navigation(){
        val seen=mutableListOf<String>()
        compose.setContent{PrintiumTheme{PremiumBottomNavigation("home",true){seen.add(it)}}}
        val expected=listOf("home","catalog","merchants","reports","settings")
        expected.forEach{nav(it).assertExists();nav(it).performClick()}
        compose.runOnIdle{assertEquals(expected,seen)}
    }
    @Test fun PC084I09Settings(){
        val seen=mutableListOf<String>()
        compose.setContent{PrintiumTheme{PremiumSettingsScreen(true){seen.add(it)}}}
        listOf("delivery","agenda","planning").forEach{module(it).performScrollTo().performClick()}
        compose.runOnIdle{assertEquals(listOf("delivery","agenda","planning"),seen)}
    }
    @Test fun PC084I10Recreate(){
        ActivityScenario.launch(MainActivity::class.java).use{scenario->
            waitTag("premium-nav-settings");nav("settings").performClick();module("agenda").assertExists()
            scenario.recreate();waitTag("premium-module-agenda");module("agenda").assertExists()
            nav("home").performClick();waitTag("premium-home")
        }
    }
    @Test fun PC084I11Busy(){
        var calls=0;home(enabled=false,dest={calls++});module("restore").performScrollTo().assertIsNotEnabled();module("catalog").performScrollTo().assertIsNotEnabled()
        compose.runOnIdle{assertEquals(0,calls)}
    }
    @Test fun PC084I12Filters(){
        var selected:ReportFilter?=null
        compose.setContent{PrintiumTheme{DashboardScreen(DashboardState(filter=filter),{selected=it},{_,_->},{},{},false)}}
        compose.onNodeWithTag("dashboard-apply").assertDoesNotExist()
        compose.onNodeWithTag("dashboard-filters").performScrollTo().performClick()
        compose.onNodeWithTag("dashboard-apply").performScrollTo().performClick()
        compose.runOnIdle{assertEquals(filter,selected)}
    }
    @Test fun PC084I13Semantics(){
        home();compose.onNodeWithText("Painel Principal").assert(SemanticsMatcher.expectValue(SemanticsProperties.Heading,Unit))
        compose.onNodeWithContentDescription("Marca Consignium").assertExists();module("catalog").assertHasClickAction()
    }
    @Test fun PC084I14Font(){
        compose.setContent{val d=LocalDensity.current;CompositionLocalProvider(LocalDensity provides Density(d.density,2f)){PrintiumTheme{PremiumHomeScreen(model(),true,{},{})}}}
        module("restore").performScrollTo().assertIsDisplayed()
    }
    @Test fun PC084I15Compact(){
        compose.setContent{PrintiumTheme{Box(Modifier.width(300.dp).height(480.dp)){PremiumHomeScreen(model(),true,{},{})}}}
        module("restore").performScrollTo().assertIsDisplayed();module("catalog").performScrollTo().assertIsDisplayed()
    }
    @Test fun PC084I16ShortViewport(){
        compose.setContent{PrintiumTheme{Box(Modifier.fillMaxWidth().height(280.dp)){PremiumHomeScreen(model(),true,{},{})}}}
        module("restore").performScrollTo().assertIsDisplayed()
    }
    @Test fun PC084I17Export(){
        var calls=0
        compose.setContent{MaterialTheme{BackupScreen(BackupState(),{_,_->calls++},{_,_->calls++},{_,_->calls++},{}, "EXPORT")}}
        compose.onNodeWithText("Salvar backup").performScrollTo().assertIsNotEnabled();compose.runOnIdle{assertEquals(0,calls)}
    }
    @Test fun PC084I18Restore(){
        var calls=0
        compose.setContent{MaterialTheme{BackupScreen(BackupState(),{_,_->calls++},{_,_->calls++},{_,_->calls++},{}, "RESTORE")}}
        compose.onNodeWithText("Validar para restaurar").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Nenhum arquivo selecionado").performScrollTo().assertIsDisplayed();compose.runOnIdle{assertEquals(0,calls)}
    }
    @Test fun PC084I19Secure(){
        ActivityScenario.launch(MainActivity::class.java).use{scenario->
            waitTag("premium-home");module("restore").performScrollTo().performClick();waitTag("backup-go")
            compose.onNodeWithTag("backup-go").performScrollTo().assertIsNotEnabled()
            scenario.onActivity{assertTrue(it.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0)}
            compose.onNodeWithText("Voltar").performScrollTo().performClick();waitTag("premium-home")
            scenario.onActivity{assertEquals(0,it.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE)}
        }
    }
    @Test fun PC084I20Refresh(){
        val app=ApplicationProvider.getApplicationContext<ConsignApplication>()
        val f=app.reports.defaultFilter(7,false)
        ActivityScenario.launch(MainActivity::class.java).use{
            waitTag("premium-nav-settings");nav("settings").performClick();waitTag("premium-module-delivery")
            val before=runBlocking{app.reports.dashboard(f).activeProducts}
            val id=UUID.randomUUID().toString()
            runBlocking{app.repository.createProduct("pc084-"+id,"P"+id,"Fixture PC084",500,100)}
            val after=runBlocking{app.reports.dashboard(f).activeProducts};assertEquals(before+1,after)
            nav("home").performClick();waitTag("premium-home")
            compose.waitUntil(30_000){compose.onAllNodes(hasText(after.toString()) and hasAnyAncestor(hasTestTag("premium-kpi-0"))).fetchSemanticsNodes().isNotEmpty()}
        }
    }
}
