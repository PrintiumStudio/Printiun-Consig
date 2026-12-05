package com.printium.consign.ui
import com.printium.consign.domain.*
import com.printium.consign.data.FinanceIntent

data class FinanceState(val filter:FinanceFilter=FinanceFilter(),val visits:List<VisitSummary> = emptyList(),val draft:VisitDraft?=null,val preview:SettlementPreview?=null,val detail:FinanceDetail?=null,val receipt:ReceiptSnapshot?=null,val pending:FinanceIntent?=null,val loading:Boolean=false,val busy:Boolean=false,val message:String?=null)
