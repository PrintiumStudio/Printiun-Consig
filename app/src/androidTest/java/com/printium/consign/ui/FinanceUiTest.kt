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
class FinanceUiTest{
    @get:Rule val compose=createComposeRule()
    private val visit=Visit("v","s","2026-12-01","2026-12-07","OPEN",0,0)
    private val merchant=Merchant("m","Store","","",3000,1)
    private val stand=Stand("s","m","STAND",50,"2026-12-01")
    private val product=Product("p","SKU","Item","","",null,500,100)
    private val row=CountLine("v","p",50,30,20,0,0,0,0)
    private val draft=VisitDraft(visit,merchant,stand,listOf(DraftRow(row,product)),0)
    private val preview=SettlementPreview(draft,SettlementRules.totals(listOf(SettlementRules.Line(20,500,0,100)),3000,500),"fp")
    private val settlement=Settlement("a","v","2026-12-01","2026-12-07",3000,10000,0,0,3000,7000,"CLOSED",0,"Store","STAND")
    private val detail=FinanceDetail(settlement,visit,emptyList(),emptyList(),0,7000,"fp")
    @Test fun PC04I36List(){compose.setContent{MaterialTheme{var s by remember{mutableStateOf(FinanceState(visits=listOf(VisitSummary("v","s","m","Store","STAND",visit.periodStart,visit.periodEnd,"OPEN",null))))};SettlementListScreen(s,{f->s=s.copy(filter=f,visits=emptyList())},{},{},{})}};compose.onNodeWithTag("finance-search").performTextInput("none");compose.onNodeWithText("Nenhum acerto encontrado").assertExists()}
    @Test fun PC04I37SaveDraft(){var saved:List<CountEdit>?=null;compose.setContent{MaterialTheme{CountEditorScreen(draft,false,null,{e,_->saved=e},{},{},{})}};compose.onNodeWithTag("count-list").performScrollToIndex(1);compose.onNodeWithTag("count-p-0").performScrollTo().performTextReplacement("29");compose.onNodeWithTag("count-list").performScrollToIndex(2);compose.onNodeWithTag("count-save").performScrollTo().performClick();compose.runOnIdle{assertEquals(29L,saved!!.single().counted)}}
    @Test fun PC04I38Block(){compose.setContent{MaterialTheme{CountEditorScreen(draft.copy(rows=listOf(DraftRow(row.copy(unresolvedQty=1),product))),false,null,{_,_->},{},{},{})}};compose.onNodeWithTag("count-list").performScrollToIndex(2);compose.onNodeWithTag("count-review").performScrollTo().assertIsNotEnabled()}
    @Test fun PC04I39Confirm(){var count=0;compose.setContent{MaterialTheme{SettlementReviewScreen(preview,false,null,{count++},{})}};compose.onNodeWithTag("review-list").performScrollToIndex(2);compose.onNodeWithTag("finance-close").performScrollTo().performClick();compose.onNodeWithText("Cancelar").performClick();compose.runOnIdle{assertEquals(0,count)};compose.onNodeWithTag("review-list").performScrollToIndex(2);compose.onNodeWithTag("finance-close").performScrollTo().performClick();compose.onNodeWithText("Confirmar").performClick();compose.runOnIdle{assertEquals(1,count)}}
    @Test fun PC04I40Excess(){var called=false;compose.setContent{MaterialTheme{PaymentEditorScreen(detail,false,null,{_,_,_,_->called=true},{})}};compose.onNodeWithTag("payment-amount").performTextInput("71.00");compose.onNodeWithTag("payment-review").performScrollTo().assertIsNotEnabled();compose.runOnIdle{assertFalse(called)}}
    @Test fun PC04I41Busy(){var called=false;compose.setContent{MaterialTheme{SettlementReviewScreen(preview,true,"Dados alterados.",{called=true},{})}};compose.onNodeWithTag("review-list").performScrollToIndex(2);compose.onNodeWithTag("finance-close").performScrollTo().assertIsNotEnabled();compose.runOnIdle{assertFalse(called)}}
    @Test fun PC04I42Font(){
        compose.setContent {
            val d=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density,2f)){
                MaterialTheme{PaymentEditorScreen(detail,false,null,{_,_,_,_->},{})}
            }
        }
        compose.onNodeWithTag("payment-review").performScrollTo().assertExists()
    }
}
