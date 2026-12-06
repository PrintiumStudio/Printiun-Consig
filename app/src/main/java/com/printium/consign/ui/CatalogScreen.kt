package com.printium.consign.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.printium.consign.domain.*
import java.text.NumberFormat
import java.util.Locale

internal fun usd(cents:Long)=NumberFormat.getCurrencyInstance(Locale.US).format(java.math.BigDecimal.valueOf(cents,2))
@Composable
fun CatalogScreen(state:CatalogState,filter:(CatalogFilter)->Unit,select:(String)->Unit,create:()->Unit,inventory:Boolean=false,importXml:(()->Unit)?=null) {
    Column(Modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
        PremiumSectionTitle(if(inventory)"Estoque central" else "Catálogo")
        OutlinedTextField(state.filter.query,{filter(state.filter.copy(query=it.take(200),page=0))},label={Text("Buscar produto ou SKU")},
            singleLine=true,modifier=Modifier.fillMaxWidth().testTag("catalog-search"))
        OutlinedTextField(state.filter.category,{filter(state.filter.copy(category=it.take(200),page=0))},label={Text("Categoria (exata)")},singleLine=true,modifier=Modifier.fillMaxWidth())
        Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
            OutlinedButton({filter(state.filter.copy(status=CatalogStatus.entries[(state.filter.status.ordinal+1)%CatalogStatus.entries.size],page=0))},
                modifier=Modifier.weight(1f).heightIn(min=48.dp).testTag("catalog-filter")){
                Text(when(state.filter.status){CatalogStatus.ALL->"Todos";CatalogStatus.ACTIVE->"Ativos";CatalogStatus.INACTIVE->"Inativos";CatalogStatus.LOW->"Estoque baixo";CatalogStatus.ZERO->"Zerados"})
            }
            OutlinedButton({filter(state.filter.copy(sort=CatalogSort.entries[(state.filter.sort.ordinal+1)%CatalogSort.entries.size],page=0))},
                modifier=Modifier.weight(1f).heightIn(min=48.dp)){Text(when(state.filter.sort){CatalogSort.NAME->"Nome";CatalogSort.SKU->"SKU";CatalogSort.STOCK->"Quantidade"})}
        }
        if(!inventory)Button(create,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp).testTag("new-product")){Text("Novo produto")}
        if(!inventory&&importXml!=null)OutlinedButton(importXml,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp).testTag("catalog-import-xml"),enabled=!state.busy){Text(androidx.compose.ui.res.stringResource(com.printium.consign.R.string.spi_import_xml))}
        when {
            state.loading->CircularProgressIndicator()
            state.error!=null->{Text(state.error);Button({filter(state.filter)}){Text("Tentar novamente")}}
            state.items.isEmpty()->Text("Nenhum produto encontrado.")
            else->LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(12.dp)){
                items(state.items,key={it.id}){p->
                    Card(onClick={select(p.id)},modifier=Modifier.fillMaxWidth().heightIn(min=72.dp).testTag("product-"+p.id)){
                        Column(Modifier.padding(12.dp)){
                            Text(p.name,style=MaterialTheme.typography.titleMedium)
                            Text(p.skuNormalized+" · "+p.variant)
                            Text("Central: "+p.centralQty+" un. · "+usd(p.priceCents))
                            if(!p.active)Text("Inativo") else if(InventoryRules.low(p.active,p.centralQty,p.reorderPointQty))Text(if(p.centralQty==0L)"Estoque zerado" else "Estoque baixo",color=MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
            OutlinedButton({filter(state.filter.copy(page=state.filter.page-1))},enabled=state.filter.page>0){Text("Anterior")}
            Text("Página "+(state.filter.page+1),modifier=Modifier.weight(1f).padding(8.dp))
            OutlinedButton({filter(state.filter.copy(page=state.filter.page+1))},enabled=state.items.size==state.filter.pageSize){Text("Próxima")}
        }
    }
}
