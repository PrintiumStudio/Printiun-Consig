package com.printium.consign.data
import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.net.Uri
import com.printium.consign.domain.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.*

class ReportPdfWriter(private val context:Context){
    fun render(r:ReportSnapshot,file:File){
        ReportRules.bounded(r.rows.size)
        val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{textSize=10f;typeface=Typeface.MONOSPACE}
        fun wrap(s:String)=ReportPdfRules.wrap(s){paint.measureText(it)<=540f}
        val content=r.notes.map(::wrap)+r.rows.map{row->wrap(r.headers.zip(row).joinToString(" | "){(h,c)->h+": "+(c.text?:"—")})}
        val pages=ReportPdfRules.pages(content,40)
        val pdf=PdfDocument()
        try{
            pages.forEachIndexed{index,lines->
                val page=pdf.startPage(PdfDocument.PageInfo.Builder(612,792,index+1).create())
                try{val c=page.canvas;c.drawText("PRINTIUM 3D CONSIGN | "+r.kind,36f,36f,paint);c.drawText("Registros / Records: "+r.rows.size+" | USD",36f,54f,paint);lines.forEachIndexed{i,line->c.drawText(line,36f,78f+i*15f,paint)};c.drawText("Página / Page "+(index+1)+"/"+pages.size+" | "+r.digest.take(16),36f,760f,paint)}finally{pdf.finishPage(page)}
            }
            FileOutputStream(file).use{pdf.writeTo(it);it.fd.sync()}
        }finally{pdf.close()}
        require(file.length() in 1..ReportPdfRules.MAX_BYTES)
        val fd=ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_ONLY)
        PdfRenderer(fd).use{renderer->require(renderer.pageCount==pages.size);renderer.openPage(0).use{require(it.width==612&&it.height==792)}}
    }
    suspend fun export(r:ReportSnapshot,uri:Uri)=withContext(Dispatchers.IO){
        require(uri.scheme=="content");val f=File.createTempFile("report-",".pdf",context.cacheDir)
        try{render(r,f);require(BackupStorage(context).upload(f,uri)){"Copy not verified; inspect partial file"}}finally{f.delete()}
    }
}
