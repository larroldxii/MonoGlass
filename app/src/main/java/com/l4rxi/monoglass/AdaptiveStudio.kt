package com.l4rxi.monoglass

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.withPermit
import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner

object StudioLayout {
    fun split(width:Int,height:Int)=width>=600&&height>=320
    fun columns(width:Int)=when{width>=1000->4;width>=600->3;else->2}
    fun galleryHeight(width:Int)=when{width>=1000->210;width>=600->180;else->120}
}

@Composable fun foregroundPreview():Boolean{
    val owner=LocalContext.current as? LifecycleOwner
    var active by remember(owner){mutableStateOf(owner?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.RESUMED)?:true)}
    DisposableEffect(owner){
        val observer=LifecycleEventObserver{_,_->active=owner?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.RESUMED)?:true}
        owner?.lifecycle?.addObserver(observer)
        onDispose{owner?.lifecycle?.removeObserver(observer)}
    }
    return active
}

@Composable fun AdaptiveEditorBody(modifier:Modifier=Modifier,preview:@Composable ()->Unit,controls:@Composable ()->Unit){
    // A layout breakpoint must move existing content, not dispose and recreate it.
    val currentPreview by rememberUpdatedState(preview)
    val currentControls by rememberUpdatedState(controls)
    val previewContent=remember{movableContentOf{currentPreview()}}
    val controlContent=remember{movableContentOf{currentControls()}}
    val compactScroll=rememberScrollState()
    val previewScroll=rememberScrollState()
    val controlScroll=rememberScrollState()
    BoxWithConstraints(modifier.testTag("adaptive_editor")){
        if(StudioLayout.split(maxWidth.value.toInt(),maxHeight.value.toInt())){
            Row(Modifier.fillMaxSize().testTag("editor_split"),horizontalArrangement=Arrangement.spacedBy(16.dp)){
                Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(previewScroll),verticalArrangement=Arrangement.spacedBy(10.dp)){previewContent()}
                Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(controlScroll),verticalArrangement=Arrangement.spacedBy(10.dp)){controlContent()}
            }
        }else{
            Column(Modifier.fillMaxSize().testTag("editor_compact").verticalScroll(compactScroll),verticalArrangement=Arrangement.spacedBy(12.dp)){previewContent();controlContent()}
        }
    }
}

// Gallery thumbnails are bounded and reused across page changes and display resizing.
// They are snapshots, not live background rendering loops.
object StudioThumbnails{
    fun sampleKey(p:Preset,wide:Boolean,style:String,contrast:Boolean)=
        p.name+"|"+wide+(if(style=="Original" && !contrast)"" else "|"+style+"|"+contrast)+
            (if(Runtime.getRuntime().maxMemory()<256L*1024*1024)"|compact" else "")
    private val rendering=kotlinx.coroutines.sync.Semaphore(2)
    @Composable internal fun warmNext(context:Context,items:List<StudioLibrary.Design>,format:String){
        val foreground=foregroundPreview()
        val appearance=LocalAppearance.current
        val style=appearance.style
        val contrast=appearance.contrast
        LaunchedEffect(items,format,foreground,style,contrast){
            if(!foreground || items.isEmpty() || savingPower(context))return@LaunchedEffect
            kotlinx.coroutines.delay(800)
            withContext(Dispatchers.Default){
                for(item in items.take(3)){
                    rendering.withPermit {
                        runCatching{
                            val raw=item.build()
                            val styled=QuickStyles.apply(raw,style)
                            val p=if(contrast)styled.copy(finish=styled.finish.copy(contrast=true)) else styled
                            val sizes=when{
                                p.wideAt<=0->listOf(item.wide)
                                format=="Both"->listOf(false,true)
                                else->listOf(format=="Unfolded" || format=="Auto" && item.wide)
                            }
                            for(wide in sizes){
                                val key=sampleKey(p,wide,style,contrast)
                                if(cache.get(key)==null)get(context.applicationContext,key,StudioParts.forSize(p,if(wide)440 else 240,if(wide)200 else 220),wide)
                            }
                        }
                    }
                    kotlinx.coroutines.yield()
                }
            }
        }
    }
    // Device frames live only in the active composition, never in the sample cache.
    @Composable internal fun device(context:Context,model:Preset,wide:Boolean)=
        frames(context,model,480,if(wide)218 else 440,if(wide)480f/440 else 2f)
    /** Like [device], for a widget of any size in dp. */
    @Composable internal fun sized(context:Context,model:Preset,width:Int,height:Int):Bitmap?{
        val scale=480f/maxOf(width,height).coerceAtLeast(1)
        return frames(context,model,(width*scale).toInt().coerceAtLeast(1),(height*scale).toInt().coerceAtLeast(1),scale)
    }
    @Composable private fun frames(context:Context,model:Preset,width:Int,height:Int,scale:Float):Bitmap?{
        val active=foregroundPreview()
        val image=remember(model,width,height,active){mutableStateOf<Bitmap?>(null)}
        LaunchedEffect(model,width,height,active){
            if(!active)return@LaunchedEffect
            do{
                image.value=withContext(Dispatchers.Default){
                    rendering.withPermit{
                        try{
                            CanvasArt.render(context.applicationContext,model,width,height,scale)
                        }catch(e:RuntimeException){
                            StudioDiagnostics.record(context,"Device preview failed",e)
                            null
                        }
                    }
                }
                kotlinx.coroutines.delay(if(savingPower(context))60000L else 15000L)
            }while(WidgetHealth.periodic(model) || model.layers.any{it.kind in listOf("Clock","World clock","Date","Analog clock")})
        }
        return image.value
    }

    @Composable internal fun preview(context:Context,key:String,p:Preset,wide:Boolean):Bitmap?{
        val image=remember(key){mutableStateOf(cache.get(key))}
        LaunchedEffect(key){
            if(image.value==null)image.value=withContext(Dispatchers.Default){
                rendering.withPermit{
                    try{get(context.applicationContext,key,p,wide)}
                    catch(e:RuntimeException){
                        StudioDiagnostics.record(context,"Gallery preview failed",e)
                        null
                    }
                }
            }
        }
        return image.value
    }
    private val cache=object:LruCache<String,Bitmap>(if(Runtime.getRuntime().maxMemory()<256L*1024*1024)5*1024*1024 else 10*1024*1024){
        override fun sizeOf(key:String,value:Bitmap)=value.allocationByteCount
    }
    fun clearCache()=cache.evictAll()
    fun get(context:Context,key:String,p:Preset,wide:Boolean):Bitmap{
        cache.get(key)?.let{return it}
        val width=if(Runtime.getRuntime().maxMemory()<256L*1024*1024 && key.endsWith("|compact"))360 else 480
        val image=CanvasArt.render(context,p,width,if(wide)width*218/480 else width*440/480,
            width/(if(wide)440f else 240f),sample=true)
        cache.put(key,image)
        return image
    }
}
