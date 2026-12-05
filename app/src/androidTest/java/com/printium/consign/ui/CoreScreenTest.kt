package com.printium.consign.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.Density
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.*

class CoreScreenTest {
    @get:Rule val compose=createComposeRule()
    @Test fun emptyState() { compose.setContent { MaterialTheme { CoreScreen(CoreState.Ready(0,0),{}) } }; compose.onNodeWithText("Nenhum acerto registrado.").assertIsDisplayed() }
    @Test fun loadingState() { compose.setContent { MaterialTheme { CoreScreen(CoreState.Loading,{}) } }; compose.onNodeWithText("Abrindo banco de dados local…").assertIsDisplayed() }
    @Test fun retryError() { var retried=false; compose.setContent { MaterialTheme { CoreScreen(CoreState.Error,{retried=true}) } }; compose.onNodeWithTag("retry").assertHasClickAction().performClick(); compose.runOnIdle { assertTrue(retried) } }
    @Test fun dollarSummary() { compose.setContent { MaterialTheme { CoreScreen(CoreState.Ready(1,7000),{}) } }; compose.onNodeWithText("Total devido à Printium: $70.00").assertIsDisplayed() }
    @Test fun headingSemantics() { compose.setContent { MaterialTheme { CoreScreen(CoreState.Ready(0,0),{}) } }; compose.onNodeWithText("PRINTIUM 3D CONSIGN").assert(SemanticsMatcher.expectValue(SemanticsProperties.Heading, Unit)); compose.onNodeWithText("Banco de dados local").assert(SemanticsMatcher.expectValue(SemanticsProperties.Heading, Unit)) }
    @Test fun fontScaleTwo() { compose.setContent { val current=LocalDensity.current; CompositionLocalProvider(LocalDensity provides Density(current.density,2f)) { MaterialTheme { CoreScreen(CoreState.Error,{}) } } }; compose.onNodeWithTag("retry").performScrollTo().assertIsDisplayed() }
}
