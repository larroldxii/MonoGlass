package com.l4rxi.monoglass

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Typeface
import android.net.Uri
import java.io.File
import java.util.UUID

object ImportedAssets {
    private fun copyLimited(context:Context,uri:Uri,file:File,limit:Long) {
        try {
            val input=context.contentResolver.openInputStream(uri)?:error("Cannot open file")
            input.use{source->file.outputStream().use{out->val buffer=ByteArray(8192);var total=0L;while(true){val n=source.read(buffer);if(n<0)break;total+=n;require(total<=limit){"File too large"};out.write(buffer,0,n)}}}
        }catch(e:Exception){file.delete();throw e}
    }
    fun font(context:Context,uri:Uri):String {
        val name=UUID.randomUUID().toString()+".font";val file=File(context.filesDir,name)
        copyLimited(context,uri,file,12L*1024*1024)
        try{Typeface.createFromFile(file)}catch(e:Exception){file.delete();throw e};return name
    }
    private fun svg(file:File):Bitmap {
        require(file.length()<=512*1024){"SVG exceeds 512 KB"}
        val xml=file.readText(Charsets.UTF_8)
        require(!xml.contains("<!",true)&&!xml.contains("<?",true)||xml.trimStart().startsWith("<?xml")&&!xml.contains("<!",true)&&xml.indexOf("<?",xml.indexOf("?>")+2)<0){"Unsupported XML declaration"}
        val parser=android.util.Xml.newPullParser();parser.setFeature(org.xmlpull.v1.XmlPullParser.FEATURE_PROCESS_NAMESPACES,true)
        parser.setInput(java.io.StringReader(xml))
        val allowed=setOf("svg","g","path","rect","circle","ellipse","line","polyline","polygon","defs","linearGradient","radialGradient","stop","clipPath","mask","use","symbol","title","desc")
        var count=0;var root=false
        while(parser.eventType!=org.xmlpull.v1.XmlPullParser.END_DOCUMENT){
            if(parser.eventType==org.xmlpull.v1.XmlPullParser.START_TAG){
                count++;require(count<=2000&&parser.depth<=40&&parser.name in allowed){"Unsupported SVG structure"}
                if(!root){require(parser.name=="svg");root=true}
                for(i in 0 until parser.attributeCount){
                    val name=parser.getAttributeName(i);val value=parser.getAttributeValue(i)
                    require(!name.startsWith("on",true))
                    if(name=="href")require(value.matches(Regex("#[A-Za-z0-9_.:-]+")))
                    require(!value.contains("javascript:",true)&&!value.contains("@import",true))
                    val urls=Regex("url\\s*\\(([^)]*)\\)",RegexOption.IGNORE_CASE).findAll(value).toList()
                    if(value.contains("url",true))require(urls.isNotEmpty()&&urls.all{it.groupValues[1].trim().matches(Regex("#[A-Za-z0-9_.:-]+"))})
                }
                // Nested SVG use references can recurse. Require ordinary self-contained paths instead.
                require(parser.name!="use")
            }
            parser.next()
        }
        require(root)
        val svg=com.caverock.androidsvg.SVG.getFromString(xml)
        val picture=svg.renderToPicture(512,512)
        return Bitmap.createBitmap(512,512,Bitmap.Config.ARGB_8888).also{android.graphics.Canvas(it).drawPicture(picture)}
    }
    fun icon(context:Context,uri:Uri):String {
        val temp=File.createTempFile("icon-",null,context.cacheDir)
        try{
            copyLimited(context,uri,temp,15L*1024*1024)
            val opts=BitmapFactory.Options().apply{inJustDecodeBounds=true};BitmapFactory.decodeFile(temp.path,opts)
            val bitmap=if(opts.outWidth>0&&opts.outHeight>0){var sample=1;while(maxOf(opts.outWidth,opts.outHeight)/sample>768)sample*=2;BitmapFactory.decodeFile(temp.path,BitmapFactory.Options().apply{inSampleSize=sample})?:error("Invalid icon")}else svg(temp)
            val name=UUID.randomUUID().toString()+".png";val file=File(context.filesDir,name)
            file.outputStream().use{require(bitmap.compress(Bitmap.CompressFormat.PNG,100,it))};return name
        }finally{temp.delete()}
    }
}
