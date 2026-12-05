package com.printium.consign

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.printium.consign.ui.*
import com.printium.consign.data.CoreRepository

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState);enableEdgeToEdge()
        val app=application as ConsignApplication
        val factory=object:ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T:ViewModel> create(modelClass:Class<T>):T=when(modelClass){
                CoreViewModel::class.java->CoreViewModel(app.repository) as T
                CatalogViewModel::class.java->CatalogViewModel(app.repository,app.catalog,app.photos) as T
                else->error("Unknown ViewModel")
            }
        }
        setContent {
            MaterialTheme {
                val core:CoreViewModel=viewModel(factory=factory)
                val model:CatalogViewModel=viewModel(factory=factory)
                val state by model.state.collectAsStateWithLifecycle()
                var route by rememberSaveable{mutableStateOf("home")}
                var tab by rememberSaveable{mutableStateOf("catalog")}
                var selected by rememberSaveable{mutableStateOf<String?>(null)}
                LaunchedEffect(selected){if(selected!=null && state.selectedId!=selected)model.select(requireNotNull(selected))}
                fun back(){if(!state.busy){model.clearMessage();route=when(route){"editor","stock"->"detail";"new","detail"->tab;else->"home"}}}
                BackHandler(route!="home"&&!state.busy){back()}
                Column(Modifier.fillMaxSize().safeDrawingPadding()){
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){
                        TextButton({route="home"},enabled=!state.busy){Text("Início")}
                        TextButton({tab="catalog";route=tab},enabled=!state.busy){Text("Catálogo")}
                        TextButton({tab="inventory";route=tab},enabled=!state.busy){Text("Estoque")}
                    }
                    Box(Modifier.weight(1f)){
                        when(route){
                            "home"->CoreScreen(core.state.collectAsStateWithLifecycle().value,core::retry)
                            "catalog","inventory"->CatalogScreen(state,model::filter,{id->selected=id;model.select(id);route="detail"},{model.clearMessage();route="new"},route=="inventory")
                            "new"->ProductEditorScreen(null,state.busy,state.message,{input,uri,remove->model.save(null,input,uri,remove){route=tab}},{back()})
                            "editor"->state.product?.let{p->
                                // Freeze the expected revision throughout the editor lifetime, including recreation.
                                val revision=rememberSaveable(p.id){p.catalogRevision}
                                val baseline=remember(p.id){p.copy(catalogRevision=revision)}
                                ProductEditorScreen(baseline,state.busy,state.message,{input,uri,remove->model.save(baseline,input,uri,remove){route="detail"}},{back()})
                            }?:CircularProgressIndicator()
                            "detail"->ProductDetailScreen(state,model.photos,{model.clearMessage();route="editor"},{back()},model::activate,{f->selected?.let{model.select(it,f)}},{model.clearMessage();route="stock"})
                            "stock"->state.product?.let{p->InventoryScreen(p,state.balances.firstOrNull{it.locationId==CoreRepository.CENTRAL}?.qty?:0,state.busy,state.message,{model.produce(p,it)},{a,b,c->model.reconcile(p,a,b,c)},{back()})}?:CircularProgressIndicator()
                        }
                    }
                }
            }
        }
    }
}
