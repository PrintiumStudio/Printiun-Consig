package com.printium.consign.ui
import com.printium.consign.domain.*
import com.printium.consign.data.PlanningIntent

data class PlanningState(val filter:RankingFilter?=null,val ranks:List<SalesRank> = emptyList(),val stands:List<PlanningStandOption> = emptyList(),val standPage:Int=0,val snapshot:PlanningStandSnapshot?=null,val horizon:Int=7,val buffer:Int=20,val targets:Map<String,Long> = emptyMap(),val replenishment:List<ReplenishmentLine> = emptyList(),val candidates:List<RotationCandidate> = emptyList(),val production:ProductionPlan?=null,val products:List<PlanningProduct> = emptyList(),val preview:PlanPreview?=null,val history:List<PlanHistory> = emptyList(),val historyPage:Int=0,val movements:List<PlanMovement> = emptyList(),val pending:PlanningIntent?=null,val loading:Boolean=false,val busy:Boolean=false,val message:String?=null)
