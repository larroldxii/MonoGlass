package com.l4rxi.monoglass

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

@Composable internal fun CompareFrame(source:Preset,mode:String,frame:android.graphics.Bitmap){
    val old=liveCanvasImage(source.copy(smart=SmartRule()),mode)
    var split by rememberSaveable{mutableFloatStateOf(.5f)}
    Box(Modifier.fillMaxSize().padding(horizontal=10.dp).padding(bottom=36.dp)){
        Image(frame.asImageBitmap(),"After styling",Modifier.fillMaxSize())
        Image(old.asImageBitmap(),"Before styling",Modifier.fillMaxSize().drawWithContent{
            val x=size.width*split
            clipRect(right=x){this@drawWithContent.drawContent()}
            drawLine(Color.White,androidx.compose.ui.geometry.Offset(x,0f),
                androidx.compose.ui.geometry.Offset(x,size.height),2.dp.toPx())
        })
    }
    Box(Modifier.fillMaxSize(),contentAlignment=Alignment.BottomCenter){
        Slider(split,{split=it},Modifier.testTag("comparison_slider").padding(horizontal=4.dp))
    }
}

@Composable private fun TuneValue(name:String,value:Int,initial:Int,range:IntRange,update:(Int)->Unit){
    Row(verticalAlignment=Alignment.CenterVertically){
        Column(Modifier.weight(1f)){QuickSlider(name,value,range,update)}
        TextButton({update(initial)},enabled=value!=initial,modifier=Modifier.testTag("reset_"+name)){Text("Reset")}
    }
}

@Composable internal fun SurfaceTuning(p:Preset,source:Preset,change:(Preset)->Unit){
    val c=LocalContext.current
    val base=if(p.glassStyle=="Clear")p.copy(glassStyle="Glass") else p
    val gray=remember{wallpaperTone(c)}
    FilledTonalButton({gray?.let{change(SmartRules.wallpaper(p,it))}},Modifier.fillMaxWidth().testTag("tone_match"),enabled=gray!=null){
        Text(if(gray==null)"Wallpaper tone unavailable" else "Match wallpaper · "+if(gray>=148)"Frost" else "Smoke")
    }
    Text("Uses the current home wallpaper brightness once. Smart rules can override this finish.",style=MaterialTheme.typography.bodySmall)
    TuneValue("Opacity",if(p.glassStyle=="Clear")0 else p.opacity,if(source.glassStyle=="Clear")0 else source.opacity,0..100){
        change(if(it==0 && source.glassStyle=="Clear")p.copy(glassStyle="Clear",opacity=source.opacity) else base.copy(opacity=it))}
    TuneValue("Reflection",p.highlight,source.highlight,0..100){change(base.copy(highlight=it))}
    TuneValue("Edge light",p.edgeGlow,source.edgeGlow,0..100){change(p.copy(edgeGlow=it))}
    TuneValue("Inner shadow",p.innerShade,source.innerShade,0..100){change(base.copy(innerShade=it))}
    TuneValue("Frost grain",p.frost,source.frost,0..100){change(base.copy(frost=it))}
    TuneValue("Gradient angle",p.gradientAngle,source.gradientAngle,0..360){change(base.copy(gradientAngle=it))}
}

internal fun Preset.withFrame(wide:Boolean,next:LayoutStyle)=if(wide)copy(wideLayout=next) else copy(layout=next,wideLayout=if(wideAt>0)wideLayout?:layout else wideLayout)

@Composable internal fun TypeTuning(p:Preset,source:Preset,wide:Boolean,change:(Preset)->Unit){
    val f=if(wide)p.wideLayout?:p.layout else p.layout
    val original=if(wide)source.wideLayout?:source.layout else source.layout
    fun set(v:LayoutStyle)=change(p.withFrame(wide,v))
    Text("Headings use size 20 and up or track titles. Smaller text and artists use captions. Native clocks and dates keep their own fonts.",style=MaterialTheme.typography.bodySmall)
    if(p.layers.none{it.kind in LayoutStyle.textKinds})Text("No compatible text in this design. You can still save this pairing as a style.")
    val fonts=listOf("Original")+LayoutStyle.families
    Text("Heading")
    Options(fonts,f.heading.ifBlank{"Original"}){set(f.copy(heading=it.takeUnless{it=="Original"}.orEmpty()))}
    Text("Caption")
    Options(fonts,f.caption.ifBlank{"Original"}){set(f.copy(caption=it.takeUnless{it=="Original"}.orEmpty()))}
    Text("Weight")
    Options(listOf("Original","300","400","500","600","700","900"),if(f.weight==0)"Original" else f.weight.toString()){
        set(f.copy(weight=it.toIntOrNull()?:0))}
    TuneValue("Letter spacing",f.tracking,original.tracking,-6..30){set(f.copy(tracking=it))}
    Text("−6 keeps each layer’s original spacing.",style=MaterialTheme.typography.bodySmall)
    TextButton({set(f.copy(heading=original.heading,caption=original.caption,weight=original.weight,tracking=original.tracking))}){Text("Reset typography")}
}

internal fun positionLayers(p:Preset,wide:Boolean,ids:Set<String>,axis:Boolean,operation:String):Preset?{
    val base=if(p.wideAt>0)StudioParts.freezePositions(p) else p
    val view=if(wide)StudioParts.swap(base) else base
    val selected=view.layers.filter{it.id in ids && !it.hidden && !it.locked}
    if(selected.isEmpty())return null
    val changed=if(operation=="Space")CanvasGeometry.distribute(selected,axis)?:return null
    else selected.associate{l->
        val span=if(axis)l.width else l.height
        val start=if(axis)l.x else l.y
        val pos=when(operation){
            "Start"->0f
            "End"->1f-span
            "Center"->(1f-span)/2
            else->start+CanvasGeometry.moveAxis(0f,start,start+span,10,
                view.layers.filter{it.id !in ids && !it.hidden && (p.wideAt==0 || it.displayOn=="Both" || it.displayOn==if(wide)"Unfolded" else "Cover")},axis,.025f)
        }
        l.id to (if(axis)l.copy(x=pos) else l.copy(y=pos)).fitted()
    }
    val result=view.copy(layers=view.layers.map{changed[it.id]?:it})
    return if(wide)StudioParts.swap(result) else result
}

@Composable internal fun AlignmentTuning(p:Preset,wide:Boolean,selected:List<String>,select:(List<String>)->Unit,change:(Preset)->Unit){
    val layers=StudioParts.visible(p,wide,false).layers.filterNot{it.hidden || it.locked}
    var horizontal by rememberSaveable{mutableStateOf(true)}
    var info by remember{mutableStateOf("")}
    Text("Select unlocked layers. Snap uses nearby edges, centers and a 10% grid. Space keeps the outer edges fixed.",style=MaterialTheme.typography.bodySmall)
    layers.forEachIndexed{i,l->
        FilterChip(l.id in selected,{select(if(l.id in selected)selected-l.id else selected+l.id);info=""},{Text("${i+1} · "+l.label)})
    }
    Options(listOf("Horizontal","Vertical"),if(horizontal)"Horizontal" else "Vertical"){horizontal=it=="Horizontal"}
    Row(Modifier.horizontalScroll(rememberScrollState())){
        listOf("Start","Center","End","Snap","Space").forEach{op->
            TextButton({
                val next=positionLayers(p,wide,selected.toSet(),horizontal,op)
                info=if(next==null)"Choose three or more layers with room between them." else if(next==p)"Already aligned or outside snap range." else ""
                if(next!=null)change(next)
            },enabled=selected.isNotEmpty()){Text(op)}
        }
    }
    if(info.isNotEmpty())Text(info)
}

@Composable internal fun ScreenTuning(p:Preset,source:Preset,wide:Boolean,change:(Preset)->Unit){
    Text("The launcher’s widget width selects the layout. Set independent margins and typography, then position layers in Align.")
    FilterChip(p.wideAt>0,{
        change(if(p.wideAt==0)StudioParts.freezePositions(p.copy(wideAt=360,wideLayout=p.wideLayout?:p.layout))
            else p.copy(wideAt=0))
    },{Text(if(p.wideAt>0)"Separate layouts on" else "Enable separate layouts")},Modifier.testTag("separate_layouts"))
    if(p.wideAt==0)return
    QuickSlider("Unfolded from (dp)",p.wideAt,160..640){change(p.copy(wideAt=it))}
    if(wide){
        Text("Unfolded finish")
        Options(listOf("Shared")+QuickStyles.presets,p.kit.home.wideStyle.ifBlank{"Shared"}){
            change(p.copy(kit=p.kit.copy(home=p.kit.home.copy(wideStyle=if(it=="Shared")"" else it))))
        }
    }else Text("Choose the main finish in Glass.")
    val f=if(wide)p.wideLayout?:p.layout else p.layout
    val original=if(wide)source.wideLayout?:source.layout else source.layout
    fun set(v:LayoutStyle)=change(p.withFrame(wide,v))
    TuneValue("Side inset (%)",f.horizontal,original.horizontal,0..20){set(f.copy(horizontal=it))}
    TuneValue("Vertical inset (%)",f.vertical,original.vertical,0..20){set(f.copy(vertical=it))}
}

@Composable internal fun GuideOverlay(p:Preset,mode:String,selected:List<String>){
    val placed=LocalHomeSize.current
    val (model,w,h)=remember(p,mode,placed){previewFrame(p,mode,placed)}
    Canvas(Modifier.fillMaxSize().padding(10.dp)){
        val scale=minOf(size.width/w,size.height/h)
        val width=w*scale
        val height=h*scale
        val left=(size.width-width)/2
        val top=(size.height-height)/2
        fun point(x:Float,y:Float)=androidx.compose.ui.geometry.Offset(left+x,top+y)
        val bounds=model.layout.box(CanvasLayer(x=0f,y=0f,width=1f,height=1f),width,height)
        for(i in 0..10){
            val tint=Color.White.copy(alpha=if(i==5).65f else .24f)
            val x=bounds.left+bounds.width()*i/10
            val y=bounds.top+bounds.height()*i/10
            drawLine(tint,point(x,bounds.top),point(x,bounds.bottom))
            drawLine(tint,point(bounds.left,y),point(bounds.right,y))
        }
        model.layers.filter{it.id in selected}.forEach{
            val r=model.layout.box(it,width,height)
            val start=point(r.left,r.top)
            val span=androidx.compose.ui.geometry.Size(r.width(),r.height())
            drawRect(Color.Black,start,span,style=androidx.compose.ui.graphics.drawscope.Stroke(3.dp.toPx()))
            drawRect(Color.White,start,span,style=androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
        }
    }
}
