package com.printium.consign.ui
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.printium.consign.domain.*
import com.printium.consign.data.*
import org.junit.*
import org.junit.Assert.*
class PlanningUiTest{
    @get:Rule val compose=createComposeRule()
    private val w=PlanningWindow("2026-11-01","2026-11-30")
    private val p=PlanningProduct("p","A","Item A","",true,0,null,10,3,100)
    private val q=PlanningProduct("q","B","Item B","",true,0,null,10,0,100)
    private val snapshot=PlanningStandSnapshot(Stand("s","m","S",10,"2026-11-01"),Merchant("m","Store","","",3000,1),"l",0,0,3,false,w,7,listOf(p,q),mapOf("p" to ObservedDemand(14,14,2)))
    private val r=PlanRequest("ROTATION","s",w,returns=listOf(TransferLine("p",2)),deliveries=listOf(TransferLine("q",2)),reason="fixture")
    private val preview=PlanPreview(r,"fp",0,0,10,10,10,listOf(PlanBalance(p,2,0,0,12,1),PlanBalance(q,0,2,0,8,2)))
    @Test fun PC05I33Ranking(){
        var called:RankingFilter?=null
        val state=PlanningState(filter=RankingFilter(w),ranks=listOf(SalesRank(p,14,7000,ObservedDemand(14,14,2)),SalesRank(q,1,500,ObservedDemand())))
        compose.setContent{MaterialTheme{SalesRankingScreen(state,{called=it},{_,_->},{})}}
        compose.onNodeWithTag("rank-list").performScrollToIndex(0)
        compose.onNodeWithText("Ordenar por receita").performScrollTo().performClick()
        compose.runOnIdle{assertEquals("NET",called!!.sort)}
        compose.onNodeWithTag("rank-list").performScrollToIndex(2)
        compose.onNodeWithText("Dados insuficientes").assertExists()
    }
    @Test fun PC05I34Targets(){
        var called:Map<String,Long>?=null
        val state=PlanningState(snapshot=snapshot,replenishment=ReplenishmentRules.plan(snapshot,7,20,emptyMap()))
        compose.setContent{MaterialTheme{ReplenishmentScreen(state,{_,_,t->called=t},{},{},{})}}
        compose.onNodeWithTag("replenish-list").performScrollToIndex(1)
        compose.onNodeWithTag("target-p").performScrollTo().performTextReplacement("8")
        compose.onNodeWithTag("replenish-list").performScrollToIndex(0)
        compose.onNodeWithText("Recalcular").performScrollTo().performClick()
        compose.runOnIdle{assertEquals(mapOf("p" to 8L),called)}
    }
    @Test fun PC05I35Shortage(){
        val line=ReplenishmentLine(p,ObservedDemand(),12,9,7,4,2,3,false)
        compose.setContent{MaterialTheme{ReplenishmentScreen(PlanningState(snapshot=snapshot,replenishment=listOf(line)),{_,_,_->},{},{},{})}}
        compose.onNodeWithTag("replenish-list").performScrollToIndex(1)
        compose.onNodeWithText("Falta de espaço: 2 | Falta central: 3").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("delivery-p").performScrollTo().assertTextContains("4")
    }
    @Test fun PC05I36Cancel(){
        var called=0
        compose.setContent{MaterialTheme{PlanningReviewScreen(preview,false,null,{called++},{},{})}}
        compose.onNodeWithTag("planning-review-list").performScrollToIndex(3)
        compose.onNodeWithTag("planning-confirm").performClick()
        compose.onNodeWithText("Cancelar").performClick()
        compose.runOnIdle{assertEquals(0,called)}
    }
    @Test fun PC05I37Swap(){
        var result:PlanRequest?=null
        compose.setContent{MaterialTheme{PlanningReviewScreen(preview,false,null,{result=preview.request},{},{})}}
        compose.onNodeWithTag("planning-review-list").performScrollToIndex(3)
        compose.onNodeWithTag("planning-confirm").performClick()
        compose.onNodeWithText("Confirmar").performClick()
        compose.runOnIdle{assertEquals(r.returns,result!!.returns);assertEquals(r.deliveries,result!!.deliveries)}
    }
    @Test fun PC05I38Production(){
        var request:PlanRequest?=null
        val state=PlanningState(products=listOf(p),production=ProductionPlan(listOf(ProductionNeed("p","A","Item",9,2,0,7,7,0)),emptyList(),0))
        compose.setContent{MaterialTheme{ProductionPlanScreen(state,{_,_,_,_->},{},{request=it},{})}}
        compose.onNodeWithTag("production-list").performScrollToIndex(4)
        compose.onNodeWithTag("actual-p").performScrollTo().performTextReplacement("3")
        compose.onNodeWithTag("production-list").performScrollToIndex(5)
        compose.onNodeWithText("Motivo / lote concluído").performScrollTo().performTextInput("pronto")
        compose.onNodeWithTag("production-review").performScrollTo().performClick()
        compose.runOnIdle{assertEquals(3L,request!!.deliveries.single().qty);assertEquals("PRODUCTION",request!!.kind)}
    }
    @Test fun PC05I39BusyRetry(){
        var called=0;var reloaded=0
        compose.setContent{MaterialTheme{var busy by remember{mutableStateOf(true)};PlanningReviewScreen(preview,busy,"Dados alterados.",{called++},{reloaded++},{}) ;LaunchedEffect(Unit){busy=false}}}
        compose.onNodeWithTag("planning-review-list").performScrollToIndex(3)
        compose.onNodeWithText("Atualizar revisão").performScrollTo().performClick()
        compose.runOnIdle{assertEquals(1,reloaded);assertEquals(0,called)}
    }
    @Test fun PC05I40HistoryFont(){
        var back=0
        compose.setContent{val density=LocalDensity.current;CompositionLocalProvider(LocalDensity provides Density(density.density,2f)){MaterialTheme{PlanningHistoryScreen(PlanningState(),{},{},{back++})}}}
        compose.onNodeWithText("Nenhum registro").assertExists()
        compose.onNodeWithText("Voltar").performScrollTo().performClick()
        compose.runOnIdle{assertEquals(1,back)}
    }
}
