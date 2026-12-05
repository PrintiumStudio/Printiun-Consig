package com.printium.consign.domain
import java.text.Normalizer

object CsvRules{
    const val MAX_BYTES=20L*1024*1024
    fun safeText(s:String):String{
        val normalized=Normalizer.normalize(s,Normalizer.Form.NFKC)
        val trimmed=normalized.dropWhile{it.isWhitespace()||it.isISOControl()||Character.getType(it)==Character.FORMAT.toInt()}
        return if(normalized.firstOrNull() in listOf('\t','\r','\n')||trimmed.firstOrNull() in listOf('=','+','-','@')||normalized.takeWhile{it.isWhitespace()||it.isISOControl()}.any{it in listOf('\t','\r','\n')})"'"+s else s
    }
    fun cell(c:ReportCell):String{
        val v=c.text?:return ""
        val s=if(c.numeric){require(v.matches(Regex("-?[0-9]+(?:\\.[0-9]{2})?")));v}else safeText(v)
        return "\""+s.replace("\"","\"\"")+"\""
    }
    fun row(cells:List<ReportCell>)=cells.joinToString(","){cell(it)}+"\r\n"
    fun filename(r:ReportSnapshot,extension:String):String{require(r.kind in ReportRules.kinds&&extension in setOf("csv","pdf"));return "PRINTIUM-"+r.kind+"-"+r.capturedAt+"."+extension}
}
