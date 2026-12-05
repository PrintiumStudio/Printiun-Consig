package com.printium.consign.domain
object RecoveryRules{
    fun state(marker:RestoreMarker,actual:String,photosValid:Boolean):String{
        if(!photosValid||listOf(marker.before,marker.after,actual).any{!FinalAcceptanceRules.hash(it)})return "BLOCKED"
        return when{actual==marker.before&&actual==marker.after->"EQUIVALENT";actual==marker.before->"BEFORE";actual==marker.after->"AFTER";else->"BLOCKED"}
    }
    fun distinct(source:String?,target:String?)=source!=null&&target!=null&&source.isNotBlank()&&target.isNotBlank()&&source!=target
    fun safety(current:String,review:String,safety:String,verified:Boolean)=verified&&FinalAcceptanceRules.hash(current)&&current==review&&current==safety
    fun repairAllowed(authorized:Boolean,preserved:Boolean,verified:Boolean,phrase:String)=authorized&&preserved&&verified&&phrase=="RECUPERAR"
}
