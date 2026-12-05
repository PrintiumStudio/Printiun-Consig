package com.printium.consign.domain

object ReportPdfRules{
    const val MAX_BYTES=10L*1024*1024
    const val WIDTH=612
    const val HEIGHT=792
    fun pages(rows:List<List<String>>,maxLines:Int=43):List<List<String>>{
        require(maxLines>0)
        val out=mutableListOf<List<String>>();var page=mutableListOf<String>()
        for(r in rows){require(r.size in 1..maxLines);if(page.size+r.size>maxLines){out.add(page);page=mutableListOf()};page.addAll(r)}
        if(page.isNotEmpty())out.add(page)
        if(out.isEmpty())out.add(listOf("Sem registros / No rows"))
        require(out.size<=100);return out
    }
    fun wrap(s:String,fits:(String)->Boolean):List<String>{
        val out=mutableListOf<String>()
        for(line in s.split('\n')){
            if(line.isEmpty()){out.add("");continue}
            var current=""
            for(cp in line.codePoints().toArray()){
                val ch=String(Character.toChars(cp));require(fits(ch))
                if(!fits(current+ch)){out.add(current);current=""}
                current+=ch
            }
            if(current.isNotEmpty())out.add(current)
        }
        return out
    }
}
