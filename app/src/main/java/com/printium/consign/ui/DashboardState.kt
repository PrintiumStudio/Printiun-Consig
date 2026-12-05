package com.printium.consign.ui
import com.printium.consign.domain.*
data class DashboardState(val filter:ReportFilter?=null,val dashboard:DashboardSnapshot?=null,val report:ReportSnapshot?=null,val loading:Boolean=false,val busy:Boolean=false,val message:String?=null)
