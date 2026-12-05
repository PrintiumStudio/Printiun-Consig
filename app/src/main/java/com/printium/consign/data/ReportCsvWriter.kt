package com.printium.consign.data
import android.content.Context
import android.net.Uri
import com.printium.consign.domain.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.*

class ReportCsvWriter(private val context:Context){
    fun render(r:ReportSnapshot,file:File){
        ReportRules.bounded(r.rows.size)
        FileOutputStream(file).use{raw->
            raw.write(byteArrayOf(0xEF.toByte(),0xBB.toByte(),0xBF.toByte()))
            val writer=BufferedWriter(OutputStreamWriter(raw,Charsets.UTF_8))
            writer.write(CsvRules.row(r.headers.map{ReportRules.text(it)}))
            r.rows.forEach{writer.write(CsvRules.row(it));writer.flush();require(file.length()<=CsvRules.MAX_BYTES)}
            writer.flush();raw.fd.sync()
        }
        require(file.length() in 1..CsvRules.MAX_BYTES)
    }
    suspend fun export(r:ReportSnapshot,uri:Uri)=withContext(Dispatchers.IO){
        require(uri.scheme=="content");val f=File.createTempFile("report-",".csv",context.cacheDir)
        try{render(r,f);requireNotNull(context.contentResolver.openOutputStream(uri,"w")).use{out->f.inputStream().use{it.copyTo(out)};out.flush()}}finally{f.delete()}
    }
}
