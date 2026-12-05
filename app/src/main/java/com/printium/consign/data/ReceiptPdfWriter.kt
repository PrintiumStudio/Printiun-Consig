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
import java.io.File
import java.io.OutputStream

class ReceiptPdfWriter(private val context:Context){
    companion object {const val MAX_BYTES=10L*1024*1024}
    fun render(receipt:ReceiptSnapshot,file:File){
        val pages=ReceiptRules.pages(ReceiptRules.lines(receipt))
        val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{textSize=10f;typeface=Typeface.MONOSPACE}
        val pdf=PdfDocument()
        try{
            pages.forEachIndexed{index,lines->
                val page=pdf.startPage(PdfDocument.PageInfo.Builder(612,792,index+1).create())
                try{
                val c=page.canvas
                c.drawText("PRINTIUM 3D CONSIGN | ACERTO / SETTLEMENT",36f,36f,paint)
                lines.forEachIndexed{i,line->require(paint.measureText(line)<=540f);c.drawText(line,36f,64f+i*15f,paint)}
                c.drawText("Página / Page "+(index+1)+"/"+pages.size+" | "+receipt.id.take(60),36f,760f,paint)
                }finally{pdf.finishPage(page)}
            }
            file.outputStream().use{out->pdf.writeTo(out);out.fd.sync()}
        }finally{pdf.close()}
        require(file.length() in 1..MAX_BYTES)
        ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_ONLY).use{descriptor->
            PdfRenderer(descriptor).use{renderer->require(renderer.pageCount==pages.size)}
        }
    }
    internal fun copy(file:File,output:OutputStream){require(file.length() in 1..MAX_BYTES);output.use{out->file.inputStream().use{it.copyTo(out)};out.flush()}}
    suspend fun export(receipt:ReceiptSnapshot,uri:Uri)=withContext(Dispatchers.IO){
        require(uri.scheme=="content")
        val dir=File(context.cacheDir,"receipts").apply{mkdirs()}
        require(dir.canonicalFile.parentFile==context.cacheDir.canonicalFile)
        val file=File.createTempFile("receipt-",".pdf",dir)
        try{
            render(receipt,file)
            val out=requireNotNull(context.contentResolver.openOutputStream(uri,"w"))
            copy(file,out)
        }finally{file.delete()}
    }
}
