package com.printium.consign.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.printium.consign.domain.*
import com.printium.consign.data.Product
import org.junit.*
import org.junit.Assert.*

class CatalogUiTest {
    @get:Rule val compose=createComposeRule()
    private val item=CatalogItem("p","SKU","Fictício","Cat","Blue",500,100,true,3,0,2)
    private val product=Product("p","SKU","Fictício","Cat","Blue",null,500,100)
    @Test fun I25SearchFilterEmpty(){
        compose.setContent{MaterialTheme{var state by remember{mutableStateOf(CatalogState(items=listOf(item),loading=false))};CatalogScreen(state,{f->state=state.copy(filter=f,items=if(f.query=="none")emptyList() else listOf(item))},{},{})}}
        compose.onNodeWithText("Fictício").assertIsDisplayed();compose.onNodeWithTag("catalog-search").performTextInput("none");compose.onNodeWithText("Nenhum produto encontrado.").assertIsDisplayed()
        compose.onNodeWithTag("catalog-filter").performClick();compose.onNodeWithText("Ativos").assertIsDisplayed()
    }
    @Test fun I26InvalidEditor(){
        var saved=false
        compose.setContent{MaterialTheme{ProductEditorScreen(null,false,null,{_,_,_->saved=true},{})}}
        compose.onNodeWithTag("editor-save").performScrollTo().performClick();compose.onNodeWithText("Confira SKU, nome, preço e quantidades.").performScrollTo().assertIsDisplayed()
        compose.runOnIdle{assertFalse(saved)}
    }
    @Test fun I27CreateEditor(){
        var input:EditorInput?=null
        compose.setContent{MaterialTheme{ProductEditorScreen(null,false,null,{v,_,_->input=v},{})}}
        compose.onNodeWithTag("editor-sku").performTextInput("NEW");compose.onNodeWithTag("editor-name").performTextInput("Modelo")
        compose.onNodeWithTag("editor-price").performScrollTo().performTextInput("5.25");compose.onNodeWithTag("editor-save").performScrollTo().performClick()
        compose.runOnIdle{assertEquals(525L,input!!.draft().priceCents)}
    }
    @Test fun I28Inactive(){
        compose.setContent{MaterialTheme{CatalogScreen(CatalogState(items=listOf(item.copy(active=false)),loading=false),{},{},{})}}
        compose.onNodeWithText("Inativo").assertIsDisplayed()
    }
    @Test fun I29AdjustConfirm(){
        var confirmed:Triple<Long,Long,String>?=null
        compose.setContent{MaterialTheme{InventoryScreen(product,5,false,null,{}, {a,b,c->confirmed=Triple(a,b,c)},{})}}
        compose.onNodeWithTag("count-qty").performScrollTo().performTextInput("3")
        compose.onNodeWithTag("adjust-reason").performScrollTo().performTextInput("Contagem")
        compose.onNodeWithTag("adjust-preview").performScrollTo().performClick()
        compose.onNodeWithText("Confirmar ajuste?").assertIsDisplayed();compose.onNodeWithText("Confirmar").performClick()
        compose.runOnIdle{assertEquals(Triple(5L,3L,"Contagem"),confirmed)}
    }
    @Test fun I30FontScale(){
        compose.setContent{val density=LocalDensity.current;CompositionLocalProvider(LocalDensity provides Density(density.density,2f)){MaterialTheme{ProductEditorScreen(product,false,"Dados alterados.",{_,_,_->},{})}}}
        compose.onNodeWithTag("editor-save").performScrollTo().assertIsDisplayed();compose.onNodeWithText("Dados alterados.").performScrollTo().assertIsDisplayed()
    }
}
