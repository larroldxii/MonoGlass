package com.l4rxi.monoglass

import android.graphics.Bitmap
import java.util.UUID
import org.json.JSONObject
import kotlin.math.roundToInt

data class LayerBox(val x:Float,val y:Float,val width:Float,val height:Float){
    fun json()=JSONObject().put("x",x.toDouble()).put("y",y.toDouble()).put("w",width.toDouble()).put("h",height.toDouble())
    companion object{
        fun parse(j:JSONObject?):LayerBox? {
            if(j==null)return null
            val v=listOf("x","y","w","h").map{j.optDouble(it).toFloat()}
            if(v.any{!it.isFinite()})return null
            val w=v[2].coerceIn(.06f,1f);val h=v[3].coerceIn(.06f,1f)
            return LayerBox(v[0].coerceIn(0f,1f-w),v[1].coerceIn(0f,1f-h),w,h)
        }
    }
}

internal object StudioParts {
    fun swap(p:Preset)=p.copy(layers=p.layers.map{layer->
        val box=LayerBox(layer.x,layer.y,layer.width,layer.height)
        val other=layer.wideBox?:box
        layer.copy(x=other.x,y=other.y,width=other.width,height=other.height,wideBox=box)
    })
    // Resolve the same layers for painting, native clocks and launcher tap targets.
    fun visible(oriented:Preset,wide:Boolean,expanded:Boolean):Preset {
        val screen=if(wide)"Unfolded" else "Cover"
        val state=if(expanded)"Expanded" else "Collapsed"
        val styled=if(wide && oriented.kit.home.wideStyle.isNotBlank())QuickStyles.apply(oriented,oriented.kit.home.wideStyle) else oriented
        return styled.copy(layout=if(wide)oriented.wideLayout?:oriented.layout else oriented.layout,layers=oriented.layers.filter {
            (oriented.wideAt==0 || it.displayOn=="Both" || it.displayOn==screen) &&
                (it.showWhen=="Always" || it.showWhen==state)
        }.map { layer ->
            if(expanded && oriented.kit.flipCover && layer.kind=="Album art" && layer.action=="Toggle details" && layer.showWhen=="Always")
                layer.copy(option="Track details")
            else if (layer.kind=="Calendar" && layer.option=="Agenda switch")
                layer.copy(option=if(expanded)"Week agenda" else "Sunday grid")
            else if (layer.kind=="Weather" && layer.option=="Forecast switch")
                layer.copy(option=if (expanded) "Seven days" else "Hourly")
            else layer
        }).let(FrameStyle::resolveEdges)
    }
    fun forSize(p:Preset,width:Int,height:Int,expanded:Boolean=false):Preset {
        SizeForms.arrange(p,width,height,expanded)?.let{return FrameStyle.resolveEdges(it)}
        val landscape=p.kit.home.landscape && p.wideAt>0 && width>=240 && width>=height*1.85f
        val view=if(landscape)visible(swap(p),true,expanded) else forWidth(p,width,expanded)
        if(p.kit.home.strip && Strip.fits(width,height)){
            val source=if(p.wideAt>0)visible(swap(p),true,expanded) else view
            Strip.arrange(source,width,height)?.let{return it}
        }
        val spacing=view.layout
        val sized=if(!landscape)view else view.copy(layout=spacing.copy(
            vertical=spacing.vertical.coerceAtMost(4),horizontal=spacing.horizontal.coerceAtMost(8)))
        // Preserve manual insets. Adaptive frames trade spare padding for readable labels.
        val fitted=if(sized.layout.adaptive && !sized.layout.edge && width>0 && height>0)
            sized.copy(layout=sized.layout.copy(
                horizontal=minOf(sized.layout.horizontal,(width/30).coerceAtLeast(1)),
                vertical=minOf(sized.layout.vertical,(height/23).coerceAtLeast(1))))
        else sized
        val resolved=FrameStyle.readable(fitted,width,height)
        // Recover up to 16% more height on shallow hosts. Transform the whole group
        // together, preserving alignment and leaving full-bleed artwork in place.
        if(spacing.edge || !spacing.adaptive || height>=200 || height<=0 || width<height*1.6f)return resolved
        val group=resolved.layers.filterNot{it.hidden}
        val top=group.minOfOrNull{it.y}?:return resolved
        val bottom=group.maxOf{it.y+it.height}
        val margin=minOf(top,1f-bottom)
        if(margin<=.05f)return resolved
        val gain=minOf((200-height)/500f,.16f,(margin-.05f)/(.5f-margin).coerceAtLeast(.01f))
        return resolved.copy(layers=resolved.layers.map{
            if(it.hidden)it else it.copy(y=it.y+(it.y-.5f)*gain,height=it.height*(1f+gain))
        })
    }
    fun forWidth(p:Preset,width:Int,expanded:Boolean=false):Preset {
        val wide=p.wideAt>0 && width>=p.wideAt
        return visible(if(wide)swap(p) else p,wide,expanded)
    }
    fun freezePositions(p:Preset)=p.copy(layers=p.layers.map{
        if(it.wideBox!=null)it else it.copy(wideBox=LayerBox(it.x,it.y,it.width,it.height))
    })
    fun separate(p:Preset):Preset {
        val shared=p.layers.filter { it.displayOn=="Both" }
        require(p.wideAt>0 && shared.size+p.layers.size<=24)
        val wide=copies(shared).iterator()
        return p.copy(layers=p.layers.flatMap {
            if(it.displayOn!="Both") listOf(it)
            else listOf(it.copy(displayOn="Cover"),wide.next().copy(displayOn="Unfolded",componentId="",componentLayer=""))
        })
    }
    fun copies(layers:List<CanvasLayer>):List<CanvasLayer>{
        val groups=mutableMapOf<String,String>()
        return layers.map{it.copy(id=UUID.randomUUID().toString(),
            group=if(it.group.isBlank())"" else groups.getOrPut(it.group){UUID.randomUUID().toString()})}
    }
    fun duplicate(p:Preset)=p.copy(id=UUID.randomUUID().toString(),name=p.name.take(70)+" copy",layers=copies(p.layers))
    fun component(p:Preset,ids:Set<String>,name:String):Preset{
        val layers=p.layers.filter{it.id in ids}
        val group=if(layers.size>1)UUID.randomUUID().toString() else ""
        return Preset(type="Custom",name=name.trim().take(70),folder="Components",
            layers=copies(layers).map{it.copy(group=group,locked=false,componentId="",componentLayer="")},wideAt=p.wideAt)
    }
    fun syncStyles(target: Preset, component: Preset): Preset {
        if (target.id == component.id || target.layers.none { it.componentId == component.id }) return target
        return target.copy(layers = target.layers.map { layer ->
            val style = component.layers.find { it.id == layer.componentLayer && it.kind == layer.kind }
            if (layer.componentId != component.id || style == null) layer
            else CanvasGeometry.pasteStyle(layer, style).copy(tracking = style.tracking,
                glowInk = style.glowInk, shadowX = style.shadowX)
        })
    }

    fun reorder(p:Preset,layerId:String,steps:Int):Preset{
        val list=p.layers.toMutableList()
        val from=list.indexOfFirst{it.id==layerId}
        if(from<0 || list[from].locked)return p
        val to=(from-steps).coerceIn(0,list.lastIndex)
        list.add(to,list.removeAt(from))
        return p.copy(layers=list)
    }
}

// Bound both the pixel work and the retained buffer. Imported files remain untouched.
internal object PhotoSoftener {
    private val results=object:android.util.LruCache<String,Bitmap>(2*1024*1024){
        override fun sizeOf(key:String,value:Bitmap)=value.allocationByteCount
    }
    fun clearCache()=results.evictAll()
    fun apply(src:Bitmap,amount:Int):Bitmap {
        if(amount<=0)return src
        val key="${src.generationId}/${src.width}/${src.height}/$amount"
        results.get(key)?.let{return it}
        val factor=minOf(1f,320f/maxOf(src.width,src.height))
        val w=(src.width*factor).roundToInt().coerceAtLeast(1)
        val h=(src.height*factor).roundToInt().coerceAtLeast(1)
        val small=Bitmap.createScaledBitmap(src,w,h,true)
        val a=IntArray(w*h);val b=IntArray(a.size)
        small.getPixels(a,0,w,0,0,w,h)
        val radius=amount.coerceIn(1,24)
        fun pass(input:IntArray,out:IntArray,cols:Int,rows:Int){
            for(y in 0 until rows){
                var red=0;var green=0;var blue=0;var alpha=0
                fun add(x:Int,sign:Int){
                    val v=input[y*cols+x.coerceIn(0,cols-1)]
                    alpha+=(v ushr 24)*sign
                    red+=((v ushr 16) and 255)*sign
                    green+=((v ushr 8) and 255)*sign
                    blue+=(v and 255)*sign
                }
                for(x in -radius..radius)add(x,1)
                val n=radius*2+1
                for(x in 0 until cols){
                    out[x*rows+y]=android.graphics.Color.argb(alpha/n,red/n,green/n,blue/n)
                    add(x-radius,-1);add(x+radius+1,1)
                }
            }
        }
        repeat(2){pass(a,b,w,h);pass(b,a,h,w)}
        return Bitmap.createBitmap(a,w,h,Bitmap.Config.ARGB_8888).also{results.put(key,it)}
    }
}
