package com.printium.consign.ui
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.printium.consign.domain.*
import org.junit.*
import org.junit.Assert.*

class DashboardBackupUiTest{
    @get:Rule val compose=createComposeRule()
    private val f=ReportFilter(PlanningWindow("2026-12-01","2026-12-31"))
    private val review=RestoreReview("backup",0,"a".repeat(64),"b".repeat(64),mapOf("products" to 2),mapOf("products" to 1),1,2)
    private val report=ReportRules.snapshot("SALES",f,0,false,listOf("SKU"),listOf(listOf(ReportRules.text("Example"))),emptyList())
    @Test fun PC06I51Filter(){
        var selected:ReportFilter?=null
        compose.setContent{MaterialTheme{DashboardScreen(DashboardState(filter=f),{selected=it},{_,_->},{},{})}}
        compose.onNodeWithTag("dashboard-apply").performScrollTo().performClick()
        compose.runOnIdle{assertEquals(f,selected)}
    }
    @Test fun PC06I52Merchant(){
        var result:Triple<String,ReportFilter,Boolean>?=null
        compose.setContent{MaterialTheme{ReportsScreen(DashboardState(filter=f),{k,filter,p->result=Triple(k,filter,p)},{})}}
        // Select via radio button semantics (last option).
        compose.onAllNodes(hasClickAction() and isSelectable())[7].performScrollTo().performClick()
        compose.onNodeWithTag("report-preview").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("report-merchant").performScrollTo().performTextInput("m")
        compose.onNodeWithTag("report-preview").performScrollTo().performClick()
        compose.runOnIdle{assertEquals("MERCHANT",result!!.first);assertEquals("m",result!!.second.merchantId);assertTrue(result!!.third)}
    }
    @Test fun PC06I53Preview(){
        var writes=0;var back=0
        compose.setContent{MaterialTheme{ReportPreviewScreen(report,false,null,{_,_->writes++},{back++})}}
        compose.onNodeWithText("Voltar").performClick()
        compose.runOnIdle{assertEquals(0,writes);assertEquals(1,back)}
    }
    @Test fun PC06I54PasswordConfirm(){
        compose.setContent{MaterialTheme{BackupScreen(BackupState(),{_,_->},{_,_->},{_,_->},{})}}
        compose.onNodeWithTag("backup-password").performScrollTo().performTextInput("long-password-123")
        compose.onNodeWithTag("backup-confirm-password").performScrollTo().performTextInput("different-password")
        compose.onNodeWithTag("backup-go").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("backup-confirm-password").performScrollTo().performTextReplacement("long-password-123")
        compose.onNodeWithTag("backup-go").performScrollTo().assertIsEnabled()
    }
    @Test fun PC06I55PasswordSession(){
        var session by mutableStateOf(0)
        compose.setContent{MaterialTheme{key(session){BackupScreen(BackupState(),{_,_->},{_,_->},{_,_->},{})}}}
        compose.onNodeWithTag("backup-password").performScrollTo().performTextInput("long-password-123")
        compose.runOnIdle{session++}
        compose.onNodeWithTag("backup-go").performScrollTo().assertIsNotEnabled()
    }
    @Test fun PC06I56Failure(){
        compose.setContent{MaterialTheme{BackupScreen(BackupState(message="Arquivo ou senha inválida"),{_,_->},{_,_->},{_,_->},{})}}
        compose.onNodeWithText("Arquivo ou senha inválida").assertExists()
        compose.onNodeWithTag("backup-go").performScrollTo().assertIsNotEnabled()
    }
    @Test fun PC06I57Review(){
        compose.setContent{MaterialTheme{RestoreReviewScreen(BackupState(review=review),{_,_->},{},{})}}
        compose.onNodeWithText("products: 2 → 1").performScrollTo().assertExists()
        compose.onNodeWithText("Fotos: 1 → 2").performScrollTo().assertExists()
    }
    @Test fun PC06I58Safety(){
        compose.setContent{MaterialTheme{RestoreReviewScreen(BackupState(review=review),{_,_->},{},{})}}
        compose.onNodeWithTag("restore-phrase").performScrollTo().performTextInput("RESTAURAR")
        compose.onNodeWithTag("restore-confirm").performScrollTo().assertIsNotEnabled()
    }
    @Test fun PC06I59Confirm(){
        var calls=0
        compose.setContent{MaterialTheme{RestoreReviewScreen(BackupState(review=review,safetyVerified=true),{_,_->},{calls++},{})}}
        compose.onNodeWithTag("restore-phrase").performScrollTo().performTextInput("RESTAURAR")
        compose.onNodeWithTag("restore-confirm").performScrollTo().performClick()
        compose.onNodeWithText("Voltar").performClick();compose.runOnIdle{assertEquals(0,calls)}
        compose.onNodeWithTag("restore-confirm").performScrollTo().performClick()
        compose.onNodeWithText("Confirmar restauração").performClick()
        compose.runOnIdle{assertEquals(1,calls)}
    }
    @Test fun PC06I60Accessibility(){
        compose.setContent{val d=LocalDensity.current;CompositionLocalProvider(LocalDensity provides Density(d.density,2f)){MaterialTheme{BackupScreen(BackupState(recoveryRequired=true),{_,_->},{_,_->},{_,_->},{})}}}
        compose.onNodeWithText("Recuperação necessária. Feche e reabra para conferir a transação; não apague dados.").performScrollTo().assertExists()
        compose.onNodeWithTag("backup-go").performScrollTo().assertIsNotEnabled()
    }
}
