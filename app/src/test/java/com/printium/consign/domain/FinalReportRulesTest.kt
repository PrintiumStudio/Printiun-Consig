package com.printium.consign.domain
import org.junit.Test
import org.junit.Assert.*
import com.printium.consign.data.RestoreComparison
import java.io.*
class FinalReportRulesTest{
    private val table=BackupTable("fixture",listOf(BackupColumn("id",false,false),BackupColumn("value",false,true)),listOf("id"))
    private fun diff(a:List<Pair<String,String?>>,b:List<Pair<String,String?>>):RestoreDelta{
        val x=File.createTempFile("before",".bin");val y=File.createTempFile("after",".bin")
        fun write(f:File,rows:List<Pair<String,String?>>){DataOutputStream(f.outputStream()).use{out->out.writeLong(rows.size.toLong());rows.forEach{(id,v)->out.writeByte(2);BackupRules.text(out,id);if(v==null)out.writeByte(0)else{out.writeByte(2);BackupRules.text(out,v)}}}}
        try{write(x,a);write(y,b);return RestoreComparison.table(table,x,y)}finally{x.delete();y.delete()}
    }
    @Test fun PC07U25Same(){assertEquals(RestoreDelta(0,0,0,2),diff(listOf("a" to "x","b" to null),listOf("a" to "x","b" to null)))}
    @Test fun PC07U26AddedRemoved(){assertEquals(RestoreDelta(1,1,1,1),diff(listOf("a" to "1","b" to "2","d" to "4"),listOf("b" to "3","c" to "5","d" to "4"))))}
    @Test fun PC07U27NullDistinct(){assertEquals(RestoreDelta(0,0,1,0),diff(listOf("a" to null),listOf("a" to "")))}
    @Test fun PC07U28Photos(){val a=BackupEntry("a",1,2,"x");val b=BackupEntry("b",1,3,"y");assertEquals(RestoreDelta(1,1,0,0),RestoreComparison.photos(listOf(a),listOf(b)));assertEquals(RestoreDelta(0,0,0,1),RestoreComparison.photos(listOf(a),listOf(a)))}
    @Test fun PC07U29Privacy(){val f=ReportFilter(PlanningWindow("2026-11-01","2026-11-30"),merchantId="m");assertThrows(IllegalArgumentException::class.java){ReportRules.snapshot("MERCHANT",f,0,true,listOf("Custo"),emptyList(),emptyList())};assertTrue(ReportRules.snapshot("MERCHANT",f,0,true,listOf("Venda"),emptyList(),emptyList()).public)}
    @Test fun PC07U30History(){assertTrue(ReportRules.history(null).contains("indisponível"));assertEquals("Original",ReportRules.history("Original"))}
    @Test fun PC07U31Cents(){val t=SettlementRules.totals(listOf(SettlementRules.Line(20,500,1000,100)),3000,500);assertEquals(6300L,t.due);assertEquals(2700L,t.commission);assertEquals(500L,t.tax)}
    @Test fun PC07U32Exports(){assertEquals("' =1",CsvRules.safeText(" =1"));assertEquals("\"-1.25\"",CsvRules.cell(ReportRules.cents(-125)));assertThrows(IllegalArgumentException::class.java){ReportPdfRules.pages(List(101){listOf("row")},1)}}
}
