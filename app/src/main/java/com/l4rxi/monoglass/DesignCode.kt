package com.l4rxi.monoglass

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.zxing.*
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.*
import java.io.*
import java.util.Base64
import java.util.zip.*
import org.json.JSONObject
import kotlinx.coroutines.*

internal object DesignCode {
    private const val prefix="MG4:"
    private fun clean(p:Preset):Preset {
        val safe=StudioArchive.shareCopy(p)
        require(safe.photo.isBlank() && safe.layers.none {
            it.photos.isNotEmpty() || it.photo.isNotEmpty() || it.fontFile.isNotEmpty() ||
                it.iconFile.isNotEmpty() || it.gifFile.isNotEmpty() || it.kind=="HA control"
        })
        return safe
    }
    fun encode(p:Preset):String {
        val raw=clean(p).json().apply {
            remove("id")
            optJSONArray("layers")?.let { layers ->
                repeat(layers.length()){layers.getJSONObject(it).remove("id")}
            }
        }.toString().toByteArray()
        require(raw.size<=98304)
        val bytes=ByteArrayOutputStream()
        DeflaterOutputStream(bytes).use{it.write(raw)}
        return (prefix+Base64.getEncoder().encodeToString(bytes.toByteArray())).also{require(it.length<=2850)}
    }
    fun decode(code:String):Preset {
        require(code.startsWith(prefix)&&code.length<=2850)
        val raw=ByteArrayOutputStream()
        InflaterInputStream(Base64.getDecoder().decode(code.drop(prefix.length)).inputStream()).use { input ->
            val buf=ByteArray(4096)
            while(true){
                val n=input.read(buf)
                if(n<0)break
                require(raw.size()+n<=98304)
                raw.write(buf,0,n)
            }
        }
        val json=JSONObject(raw.toString("UTF-8"))
        require(json.has("type")&&json.has("name"))
        val safe=clean(Preset.parse(json))
        return safe.copy(id=java.util.UUID.randomUUID().toString(),layers=StudioParts.copies(safe.layers))
    }
    fun render(code:String):Bitmap {
        val matrix=QRCodeWriter().encode(code,BarcodeFormat.QR_CODE,1080,1080)
        val pixels=IntArray(1080*1080){if(matrix[it%1080,it/1080])0xff000000.toInt() else -1}
        return Bitmap.createBitmap(pixels,1080,1080,Bitmap.Config.RGB_565)
    }
    fun scan(image:Bitmap):Preset {
        val w=image.width
        val h=image.height
        val pixels=IntArray(w*h)
        image.getPixels(pixels,0,w,0,0,w,h)
        val binary=BinaryBitmap(HybridBinarizer(RGBLuminanceSource(w,h,pixels)))
        val result=runCatching{QRCodeReader().decode(binary,mapOf(DecodeHintType.PURE_BARCODE to true))}
            .getOrElse{QRCodeReader().decode(binary)}
        return decode(result.text)
    }
}

@Composable internal fun CodeTools(items:List<Preset>,imported:(Preset)->Unit){
    val c=LocalContext.current
    val scope=rememberCoroutineScope()
    var open by remember{mutableStateOf(false)}
    var image by remember{mutableStateOf<Bitmap?>(null)}
    var message by remember{mutableStateOf("")}
    var pending by remember{mutableStateOf<Preset?>(null)}
    var busy by remember{mutableStateOf(false)}
    val pick=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){uri->
        if(uri!=null)scope.launch {
            busy=true
            runCatching{withContext(Dispatchers.IO){
                val opts=BitmapFactory.Options().apply{inJustDecodeBounds=true}
                c.contentResolver.openInputStream(uri)?.use{BitmapFactory.decodeStream(it,null,opts)}
                require(opts.outWidth>0 && opts.outHeight>0)
                while(maxOf(opts.outWidth,opts.outHeight)/opts.inSampleSize.coerceAtLeast(1)>1800)
                    opts.inSampleSize=opts.inSampleSize.coerceAtLeast(1)*2
                opts.inJustDecodeBounds=false
                val bitmap=requireNotNull(c.contentResolver.openInputStream(uri)?.use{BitmapFactory.decodeStream(it,null,opts)})
                DesignCode.scan(bitmap)
            }}.onSuccess{pending=it;message=""}.onFailure{message="Could not read a MonoGlass design code."}
            busy=false
        }
    }
    val save=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")){uri->
        val bitmap=image
        if(uri!=null && bitmap!=null)scope.launch{
            busy=true
            message=if(runCatching{withContext(Dispatchers.IO){
                c.contentResolver.openOutputStream(uri)?.use{bitmap.compress(Bitmap.CompressFormat.PNG,100,it)}
            }}.getOrNull()==true)"QR image saved" else "Could not save image"
            busy=false
        }
    }
    OutlinedButton({open=true},Modifier.fillMaxWidth()){Text("Design QR codes")}
    if(!open)return
    fun close(){open=false;pending=null;image=null;message=""}
    AlertDialog(onDismissRequest={if(!busy)close()},title={Text("Design QR codes")},text={
        Column(Modifier.verticalScroll(rememberScrollState())){
            if(message.isNotEmpty())Text(message)
            if(busy)LinearProgressIndicator()
            val code=image
            val design=pending
            when{
                design!=null->{
                    Text(design.name.ifBlank{"Untitled"}+" · "+design.type)
                    Text("Save a new copy in Library? Review actions before placing a shared widget.")
                    Button({imported(design);close()}){Text("Save copy")}
                }
                code!=null->{
                    Image(code.asImageBitmap(),"Design QR",Modifier.fillMaxWidth().aspectRatio(1f))
                    Button({save.launch("MonoGlass-QR.png")},enabled=!busy){Text("Save QR image")}
                }
                else->{
                    Button({pick.launch("image/*")},enabled=!busy){Text("Read QR image")}
                    Text("Select a design to create a code. Text and app choices are included. Use ZIP for assets or complex designs.")
                    items.forEach { p->TextButton(enabled=!busy,onClick={
                        scope.launch{
                            busy=true
                            runCatching{withContext(Dispatchers.Default){DesignCode.render(DesignCode.encode(p))}}
                                .onSuccess{image=it;message=""}.onFailure{message="Use ZIP for this design."}
                            busy=false
                        }
                    }){Text(p.name.ifBlank{"Untitled"})} }
                }
            }
        }
    },confirmButton={TextButton({close()},enabled=!busy){Text("Close")}})
}
