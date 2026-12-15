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
    fun icon(context:Context,uri:Uri):String {
        val temp=File.createTempFile("icon-",null,context.cacheDir)
        try{
            copyLimited(context,uri,temp,15L*1024*1024)
            val opts=BitmapFactory.Options().apply{inJustDecodeBounds=true};BitmapFactory.decodeFile(temp.path,opts)
            require(opts.outWidth>0&&opts.outHeight>0){"Unsupported image"}
            var sample=1;while(maxOf(opts.outWidth,opts.outHeight)/sample>768)sample*=2
            val bitmap=BitmapFactory.decodeFile(temp.path,BitmapFactory.Options().apply{inSampleSize=sample})?:error("Invalid icon")
            val name=UUID.randomUUID().toString()+".png";val file=File(context.filesDir,name)
            file.outputStream().use{require(bitmap.compress(Bitmap.CompressFormat.PNG,100,it))};return name
        }finally{temp.delete()}
    }
}
