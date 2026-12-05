package com.printium.consign.ui
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.printium.consign.data.*
import com.printium.consign.domain.*
import org.junit.*
import org.junit.Assert.*

class FinalExperienceTest{
    @get:Rule val compose=createComposeRule()
    private val w=PlanningWindow("2026-11-01","2026-11-28")
    private val filter=ReportFilter(w)
    private val m=Merchant("m","Store","","",3000,1)
    private val stand=Stand("s","m","STAND",50,"2026-11-01")
    private val visit=Visit("v","s","2026-11-01","2026-11-07","OPEN",1,0)
    private val p=Product("p","SKU","Item","","",null,500,100)
    private val draft=VisitDraft(visit,m,stand,listOf(DraftRow(CountLine("v","p",1,0,1,0,0,0,0),p)),0)
    private val review=RestoreReview("fixture",0,"a".repeat(64),"b".repeat(64),mapOf("products" to 2L),mapOf("products" to 1L),1,1,mapOf("products" to RestoreDelta(0,1,0,1)))
    @Test fun PC07I41Navigation(){
        var selected=""
        compose.setContent{PrintiumTheme{PrintiumNavigation("home",true,listOf("Início" to {selected="home"},"Catálogo" to {selected="catalog"},"Estoque" to {selected="inventory"},"Acertos" to {selected="finance"},"Relatórios" to {selected="reports"}))}}
        compose.onNodeWithTag("nav-Acertos").performScrollTo().performClick();compose.runOnIdle{assertEquals("finance",selected)}
        compose.onNodeWithTag("nav-Relatórios").performScrollTo().performClick();compose.runOnIdle{assertEquals("reports",selected)}
    }
    @Test fun PC07I42Stand(){
        var chosen=""
        compose.setContent{MaterialTheme{StandDetailScreen(OperationsState(stand=stand),{},{},{_,_->},{_,_->},{_,_->},{},{},{},planning={chosen=it})}}
        compose.onNodeWithText("Planejar reposição / rotação").performClick();compose.runOnIdle{assertEquals("s",chosen)}
    }
    @Test fun PC07I43Refresh(){
        var refresh=0
        compose.setContent{MaterialTheme{StandDetailScreen(OperationsState(stand=stand,visits=listOf(visit)),{},{},{_,_->},{_,_->},{_,_->refresh++},{},{},{})}}
        // Real scrollable editor: reason, then reset confirmation must not mutate before explicit approval.
        compose.onNodeWithTag("stand-list").performScrollToIndex(1)
        compose.onNodeWithText("Motivo de cancelamento/recontagem").performScrollTo().performTextInput("fixture")
        compose.onNodeWithTag("stand-list").performScrollToIndex(2)
        compose.onNodeWithText("Atualizar contagem").performScrollTo().performClick()
        compose.onNodeWithText("Cancelar").performClick();compose.runOnIdle{assertEquals(0,refresh)}
    }
    @Test fun PC07I44Settlement(){
        var calls=0
        val preview=SettlementPreview(draft,SettlementRules.totals(listOf(SettlementRules.Line(1,500,0,100)),3000,0),"fp")
        compose.setContent{MaterialTheme{SettlementReviewScreen(preview,false,null,{calls++},{})}}
        compose.onNodeWithTag("review-list").performScrollToIndex(2)
        compose.onNodeWithTag("finance-close").performScrollTo().performClick();compose.onNodeWithText("Cancelar").performClick()
        compose.runOnIdle{assertEquals(0,calls)}
        compose.onNodeWithTag("finance-close").performClick();compose.onNodeWithText("Confirmar").performClick();compose.runOnIdle{assertEquals(1,calls)}
    }
    @Test fun PC07I45Estimate(){
        val plan=ProductionPlan(listOf(ProductionNeed("p","SKU","Item",5,0,0,5,5,0)),emptyList(),0)
        compose.setContent{MaterialTheme{ProductionPlanScreen(PlanningState(production=plan),{_,_,_,_->},{},{},{})}}
        compose.onNodeWithTag("production-list").performScrollToIndex(2)
        compose.onNodeWithTag("minutes-p").performScrollTo().performTextInput("7")
        compose.onNodeWithText("Minutos-máquina: 35 | Material g: Desconhecido").performScrollTo().assertExists()
    }
    @Test fun PC07I46Report(){
        var writes=0
        val r=ReportRules.snapshot("MERCHANT",filter.copy(merchantId="m"),0,true,listOf("SKU"),listOf(listOf(ReportRules.text("Item"))),emptyList())
        compose.setContent{MaterialTheme{ReportPreviewScreen(r,false,null,{_,_->writes++},{})}}
        compose.onNodeWithText("PDF").assertIsEnabled();compose.onNodeWithText("CSV").assertIsEnabled();compose.runOnIdle{assertEquals(0,writes)}
    }
    @Test fun PC07I47Review(){
        compose.setContent{MaterialTheme{RestoreReviewScreen(BackupState(review=review),{_,_->},{},{})}}
        compose.onNodeWithText("products: +0 / −1 / alterados 0 / iguais 1").performScrollTo().assertExists()
        compose.onNodeWithTag("restore-phrase").performScrollTo().performTextInput("RESTAURAR");compose.onNodeWithTag("restore-confirm").performScrollTo().assertIsNotEnabled()
    }
    @Test fun PC07I48Font(){
        var calls=0
        compose.setContent{val d=LocalDensity.current;CompositionLocalProvider(LocalDensity provides Density(d.density,2f)){PrintiumTheme{PrintiumNavigation("home",false,listOf("Catálogo" to {calls++},"Acertos" to {calls++}))}}}
        compose.onNodeWithTag("nav-Acertos").performScrollTo().assertIsNotEnabled();compose.runOnIdle{assertEquals(0,calls)}
    }
}
