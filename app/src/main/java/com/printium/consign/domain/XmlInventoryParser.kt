package com.printium.consign.domain

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.StringReader
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import javax.xml.parsers.SAXParserFactory
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import org.xml.sax.helpers.DefaultHandler

object XmlInventoryParser {
    fun read(input:InputStream):XmlInventoryDocument {
        val bytes=ByteArrayOutputStream()
        val buffer=ByteArray(8192)
        while(true){
            val n=input.read(buffer)
            if(n<0)break
            require(n>0 && bytes.size()+n<=XmlImportRules.MAX_BYTES)
            bytes.write(buffer,0,n)
        }
        return parse(bytes.toByteArray())
    }
    fun parse(bytes:ByteArray):XmlInventoryDocument {
        require(bytes.size in 1..XmlImportRules.MAX_BYTES)
        val source=Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString().removePrefix("\uFEFF")
        // Lexical deny-list is applied before parsing any markup. No DTD, comments, CDATA or custom PI.
        val declaration=Regex("^<\\?xml version=\"1\\.0\" encoding=\"UTF-8\"\\?>")
        val body=source.replaceFirst(declaration,"")
        require(!body.contains("<!") && !body.contains("<?"))
        val f=SAXParserFactory.newInstance()
        f.isNamespaceAware=true
        f.isValidating=false
        f.setFeature("http://xml.org/sax/features/external-general-entities",false)
        f.setFeature("http://xml.org/sax/features/external-parameter-entities",false)
        val reader=f.newSAXParser().xmlReader
        require(!reader.getFeature("http://xml.org/sax/features/external-general-entities"))
        require(!reader.getFeature("http://xml.org/sax/features/external-parameter-entities"))
        var depth=0
        var root:Map<String,String>?=null
        var mode:XmlInventoryMode?=null
        val rows=mutableListOf<XmlInventoryItem>()
        val handler=object:DefaultHandler(){
            override fun startPrefixMapping(prefix:String,uri:String){throw SAXException("Namespace not allowed")}
            override fun resolveEntity(publicId:String?,systemId:String?):InputSource {throw SAXException("External entity not allowed")}
            override fun skippedEntity(name:String){throw SAXException("Entity not allowed")}
            override fun processingInstruction(target:String,data:String){throw SAXException("Processing instruction not allowed")}
            override fun startElement(uri:String,localName:String,qName:String,attributes:Attributes){
                require(uri.isEmpty() && (qName.isEmpty() || qName==localName))
                depth++
                require(depth<=2 && attributes.length<=12)
                val a=linkedMapOf<String,String>()
                for(i in 0 until attributes.length){
                    require(attributes.getURI(i).isEmpty() && (attributes.getQName(i).isEmpty() || attributes.getQName(i)==attributes.getLocalName(i)))
                    require(a.put(attributes.getLocalName(i),attributes.getValue(i))==null)
                }
                if(depth==1){
                    require(root==null && localName=="consigniumInventory")
                    require(a.keys.all{it in setOf("schemaVersion","currency","mode","importId","standCode","capturedAt")})
                    require(a["schemaVersion"]=="1" && a["currency"]=="USD")
                    root=a
                    mode=XmlInventoryMode.valueOf(requireNotNull(a["mode"]))
                }else{
                    require(localName=="item" && rows.size<XmlImportRules.MAX_ROWS)
                    rows.add(XmlImportRules.item(requireNotNull(mode),a))
                }
            }
            override fun endElement(uri:String,localName:String,qName:String){depth--}
            override fun characters(ch:CharArray,start:Int,length:Int){
                require((start until start+length).all{ch[it] in " \t\r\n"})
            }
            override fun error(e:org.xml.sax.SAXParseException){throw e}
            override fun fatalError(e:org.xml.sax.SAXParseException){throw e}
        }
        reader.contentHandler=handler
        reader.entityResolver=handler
        reader.errorHandler=handler
        try{reader.parse(InputSource(StringReader(body)))}catch(e:SAXException){throw IllegalArgumentException("XML inválido",e)}
        require(depth==0)
        val a=requireNotNull(root)
        return XmlImportRules.document(requireNotNull(mode),requireNotNull(a["importId"]),requireNotNull(a["standCode"]),a["capturedAt"],rows)
    }
}
