package com.printium.consign.ui
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import android.content.Context
import com.printium.consign.data.*
import com.printium.consign.domain.*
import org.junit.*
import org.junit.Assert.*

class XmlImportUiTest {
    @get:Rule val compose=createComposeRule()
    private lateinit var db:ConsignDatabase
    private lateinit var vm:XmlImportViewModel
    @Before fun setup(){db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(),ConsignDatabase::class.java).build();vm=XmlImportViewModel(CoreRepository(db),XmlImportReadRepository(db))}
    @After fun cleanup(){db.close()}
    @Test fun SPI01I14CatalogEntry(){
        var selected=false
        compose.setContent{MaterialTheme{CatalogScreen(CatalogState(loading=false),{},{},{},false,{selected=true})}}
        compose.onNodeWithTag("catalog-import-xml").assertExists().performClick()
        compose.runOnIdle{assertTrue(selected)}
    }
    @Test fun SPI01I15NoAutoWrite(){
        var confirmed=false
        vm.begin(XmlInventoryMode.COUNT_REVIEW,"s","v")
        compose.setContent{MaterialTheme{XmlImportScreen(vm.state.value,vm,{},{confirmed=true},{confirmed=true},{_,_->confirmed=true})}}
        compose.onNodeWithText("Contagem / baixa revisada").assertExists()
        compose.onNodeWithTag("xml-import-list").performScrollToIndex(1)
        compose.onNodeWithTag("xml-confirm").assertIsNotEnabled()
        compose.runOnIdle{assertFalse(confirmed)}
    }
    @Test fun SPI01I16FontAndBack(){
        var back=false
        compose.setContent{val d=LocalDensity.current;CompositionLocalProvider(LocalDensity provides Density(d.density,2f)){MaterialTheme{XmlImportScreen(XmlImportState(),vm,{back=true},{},{},{_,_->})}}}
        compose.onNodeWithTag("xml-pick").assertExists()
        compose.onNodeWithTag("xml-import-list").performScrollToIndex(1)
        compose.onNodeWithText("Voltar").performScrollTo().performClick()
        compose.runOnIdle{assertTrue(back)}
    }
}
