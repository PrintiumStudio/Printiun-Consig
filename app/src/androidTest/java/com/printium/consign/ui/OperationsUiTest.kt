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
class OperationsUiTest{
    @get:Rule val compose=createComposeRule()
    private val m=Merchant("m","Loja","","",3000,1)
    private val s=Stand("s","m","STAND",50,"2026-12-05")
    @Test fun PC03I25Search(){compose.setContent{MaterialTheme{var state by remember{mutableStateOf(OperationsState(merchants=listOf(m)))};MerchantListScreen(state,{f->state=state.copy(filter=f,merchants=if(f.query.isEmpty())listOf(m)else emptyList())},{},{})}};compose.onNodeWithText("Buscar comércio").performTextInput("none");compose.onNodeWithText("Nenhum comércio").assertExists()}
    @Test fun PC03I26Invalid(){var saved=false;compose.setContent{MaterialTheme{MerchantEditorScreen(null,false,null,{saved=true},{})}};compose.onNodeWithText("Salvar").performScrollTo().performClick();compose.onNodeWithText("Dados inválidos.").performScrollTo().assertIsDisplayed();compose.runOnIdle{assertFalse(saved)}}
    @Test fun PC03I27Stand(){compose.setContent{MaterialTheme{StandDetailScreen(OperationsState(stand=s),{},{},{_,_->},{_,_->},{_,_->},{},{},{})}};compose.onNodeWithText("Capacidade: 50").assertExists()}
    @Test fun PC03I28Delivery(){compose.setContent{MaterialTheme{DeliveryScreen(OperationsState(options=listOf(LocationOption("a","Central",null),LocationOption("b","Stand","s"))),{_,_->},{_,_,_->},{})}};compose.onNodeWithText("Consultar disponibilidade").assertIsNotEnabled()}
    @Test fun PC03I29Stale(){compose.setContent{MaterialTheme{MerchantEditorScreen(m,false,"Dados alterados.",{},{})}};compose.onNodeWithText("Dados alterados.").performScrollTo().assertIsDisplayed();compose.onNodeWithText("Salvar").performScrollTo().assertIsEnabled()}
    @Test fun PC03I30AgendaFont(){compose.setContent{val d=LocalDensity.current;CompositionLocalProvider(LocalDensity provides Density(d.density,2f)){MaterialTheme{VisitScheduleScreen(OperationsState(),{},{},{},{})}}};compose.onNodeWithText("Nenhuma visita planejada").assertExists()}
}
