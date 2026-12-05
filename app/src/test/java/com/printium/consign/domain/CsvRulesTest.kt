package com.printium.consign.domain
import org.junit.Test
import org.junit.Assert.*
import java.time.*
import java.io.*
import javax.crypto.Cipher
class CsvRulesTest{
    private fun t(s:String?)=ReportRules.text(s)
    @Test fun PC06U21Comma(){assertEquals("\"a,b\"",CsvRules.cell(t("a,b")))}
    @Test fun PC06U22Quote(){assertEquals("\"a\"\"b\"",CsvRules.cell(t("a\"b")))}
    @Test fun PC06U23Newline(){assertEquals("\"a\r\nb\"\r\n",CsvRules.row(listOf(t("a\r\nb"))))}
    @Test fun PC06U24Unicode(){val s="São João";assertEquals("\"$s\"",String(CsvRules.cell(t(s)).toByteArray(Charsets.UTF_8),Charsets.UTF_8))}
    @Test fun PC06U25Formula(){listOf("=1+1","+1","-1","@SUM(1)").forEach{assertEquals("'"+it,CsvRules.safeText(it))}}
    @Test fun PC06U26Prefix(){listOf(" =1","\tfoo","\rfoo","\nfoo","＝1","\u200B=1").forEach{assertTrue(CsvRules.safeText(it).startsWith("'"))}}
    @Test fun PC06U27Negative(){assertEquals("\"-12.50\"",CsvRules.cell(ReportRules.cents(-1250)))}
    @Test fun PC06U28Decimal(){assertEquals("\"0.01\"",CsvRules.cell(ReportRules.cents(1)));assertThrows(IllegalArgumentException::class.java){CsvRules.cell(ReportCell("1e3",true))}}
    @Test fun PC06U29Null(){assertEquals("",CsvRules.cell(ReportRules.cents(null)));assertEquals("\"0.00\"",CsvRules.cell(ReportRules.cents(0)))}
    @Test fun PC06U30Filename(){val r=ReportRules.snapshot("SALES",ReportFilter(PlanningWindow("2026-01-01","2026-01-01")),123,false,listOf("x"),emptyList(),emptyList());assertEquals("PRINTIUM-SALES-123.csv",CsvRules.filename(r,"csv"));assertThrows(IllegalArgumentException::class.java){CsvRules.filename(r,"../bad")}}
}
