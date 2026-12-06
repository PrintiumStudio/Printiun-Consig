package com.printium.consign.data
import android.content.ContentResolver
import android.net.Uri
import com.printium.consign.domain.XmlInventoryParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object XmlDocumentReader {
    suspend fun read(resolver:ContentResolver,uri:Uri)=withContext(Dispatchers.IO){
        require(uri.scheme=="content")
        requireNotNull(resolver.openInputStream(uri)).use{XmlInventoryParser.read(it)}
    }
}
