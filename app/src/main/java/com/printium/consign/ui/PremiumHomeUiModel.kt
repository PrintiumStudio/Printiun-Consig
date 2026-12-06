package com.printium.consign.ui
import com.printium.consign.domain.*
import java.time.Clock
data class PremiumHomeUiModel(val period:PlanningWindow,val values:List<String>?,val loading:Boolean,val error:String?)
fun premiumHomeModel(state:DashboardState,clock:Clock=Clock.systemUTC()):PremiumHomeUiModel{
    val window=DashboardRules.window(7,clock,false)
    val expected=ReportFilter(window)
    val snapshot=state.dashboard?.takeIf{it.filter==expected&&state.filter==expected}
    val valid=snapshot?.takeIf{!state.loading&&state.message==null}
    return PremiumHomeUiModel(window,valid?.let{
        listOf(it.activeProducts.toString(),it.stands.toString(),ReceiptRules.money(it.totals.net),it.stock.low.toString())
    },state.loading||(snapshot==null&&state.message==null),state.message)
}
