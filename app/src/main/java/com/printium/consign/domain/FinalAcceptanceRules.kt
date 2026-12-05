package com.printium.consign.domain

data class GateEvidence(val gate:Int,val commit:String,val automated:Boolean,val manual:Boolean,val evidenceRef:String)
object FinalAcceptanceRules{
    fun hash(s:String)=s.matches(Regex("[0-9a-f]{64}"))
    fun approved(commit:String,items:List<GateEvidence>):Int{
        require(hash(commit));require(items.map{it.gate}.distinct().size==items.size&&items.all{it.gate in 1..10})
        return items.count{it.commit==commit&&it.automated&&it.manual&&it.evidenceRef.isNotBlank()}
    }
    fun apk(expectedHash:String,actualHash:String,expectedCert:String,actualCert:String,debuggable:Boolean,oldVersion:Int,newVersion:Int):Boolean =
        listOf(expectedHash,actualHash,expectedCert,actualCert).all(::hash)&&expectedHash==actualHash&&expectedCert==actualCert&&!debuggable&&oldVersion>=0&&newVersion>oldVersion
}
