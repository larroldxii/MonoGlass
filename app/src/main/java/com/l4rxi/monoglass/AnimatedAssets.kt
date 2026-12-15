package com.l4rxi.monoglass

import android.content.Context
import android.graphics.*
import android.net.Uri
import java.io.File
import java.util.UUID

object AnimatedAssets {
    private val cache=object:android.util.LruCache<String,Movie>(2){}
    private fun movie(file:File):Movie? {
        if(!file.isFile||file.length()>8L*1024*1024)return null
        // Reject oversized frames before decoding an animation.
        val opts=BitmapFactory.Options().apply{inJustDecodeBounds=true}
        BitmapFactory.decodeFile(file.path,opts)
        if(opts.outWidth !in 1..512||opts.outHeight !in 1..512)return null
        val m=Movie.decodeFile(file.path)?:return null
        return m.takeIf{it.width() in 1..512&&it.height() in 1..512&&it.duration() in 1..120000}
    }
    fun importGif(ctx:Context,uri:Uri):String {
        val name=UUID.randomUUID().toString()+".gif";val file=File(ctx.filesDir,name)
        try{
            val input=ctx.contentResolver.openInputStream(uri)?:error("Cannot open GIF")
            input.use{source->file.outputStream().use{out->val buf=ByteArray(8192);var nTotal=0L;while(true){val n=source.read(buf);if(n<0)break;nTotal+=n;require(nTotal<=8L*1024*1024);out.write(buf,0,n)}}}
            require(valid(file)){"Use an animated GIF up to 512×512, 8 MB and 120 seconds"}
            return name
        }catch(e:Exception){file.delete();throw e}
    }
    fun valid(file:File):Boolean=runCatching{file.inputStream().use{val b=ByteArray(6);it.read(b)==6&&String(b,Charsets.US_ASCII) in listOf("GIF87a","GIF89a")}&&movie(file)!=null}.getOrDefault(false)
    @Synchronized fun frame(ctx:Context,name:String,ms:Long):Bitmap? {
        if(!name.matches(Regex("[a-f0-9-]+\\.gif")))return null
        val f=File(ctx.filesDir,name);val key=f.path
        val m=cache.get(key)?:movie(f)?.also{cache.put(key,it)}?:return null
        val b=Bitmap.createBitmap(m.width(),m.height(),Bitmap.Config.ARGB_8888)
        m.setTime((ms.coerceAtLeast(0)%m.duration()).toInt());m.draw(Canvas(b),0f,0f)
        return b
    }
}
