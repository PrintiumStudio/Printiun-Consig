package com.printium.consign.ui

import com.printium.consign.domain.*
import com.printium.consign.data.*

data class CatalogState(val items:List<CatalogItem> = emptyList(), val filter:CatalogFilter=CatalogFilter(),
    val loading:Boolean=true, val error:String?=null, val busy:Boolean=false, val message:String?=null,
    val product:Product?=null,val balances:List<LocationQuantity> = emptyList(),
    val ledger:List<StockMovement> = emptyList(),val ledgerFilter:LedgerFilter=LedgerFilter(),val photo:Photo?=null,
    val selectedId:String?=null,val detailLoading:Boolean=false,val detailError:String?=null)
data class EditorInput(val sku:String="",val name:String="",val category:String="",val variant:String="",
    val price:String="",val cost:String="",val threshold:String="",val active:Boolean=true) {
    fun draft(old:Product?=null)=CatalogDraft(
        sku,name,category,variant,
        if(old!=null && price==decimal(old.priceCents)) old.priceCents else CatalogRules.parseUsd(price),
        if(cost.isBlank()) null else if(old?.costCents!=null && cost==decimal(old.costCents)) old.costCents else CatalogRules.parseUsd(cost),
        if(threshold.isBlank()) null else threshold.trim().toLong(),active)
    companion object {
        fun decimal(value:Long)=java.math.BigDecimal.valueOf(value,2).toPlainString()
        fun from(p:Product?)=if(p==null) EditorInput() else EditorInput(p.skuNormalized,p.name,p.category,p.variant,
            decimal(p.priceCents),p.costCents?.let(::decimal).orEmpty(),p.reorderPointQty?.toString().orEmpty(),p.active)
    }
}
fun failureMessage(f:Failure)=when(f) {
    Failure.STALE_REVISION->"Dados alterados. Atualize e confirme novamente."
    Failure.DUPLICATE_CONFLICT->"SKU ou operação já existente."
    Failure.OPEN_VISIT->"Produto em visita aberta: finalize a visita antes de alterar nome, preço ou custo."
    Failure.INSUFFICIENT_STOCK->"Estoque insuficiente."
    Failure.INVALID_MEDIA->"Imagem inválida ou indisponível localmente."
    Failure.NOT_FOUND->"Produto não encontrado."
    Failure.STORAGE_FAILURE->"Falha no armazenamento local. Tente novamente."
    else->"Operação inválida. Confira os dados."
}
