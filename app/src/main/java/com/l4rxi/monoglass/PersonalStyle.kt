package com.l4rxi.monoglass

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription

import android.graphics.RectF
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import org.json.JSONObject
import kotlin.math.roundToInt

data class LayoutStyle(val alpha:Int=100,val icons:Int=100,val horizontal:Int=0,val vertical:Int=0,
    val weight:Int=0,val tracking:Int=-6,val fit:Boolean=false,val adaptive:Boolean=false,
    val edge:Boolean=false,val readable:Boolean=false,
    val heading:String="",val caption:String=""){
    fun json()=JSONObject().put("alpha",alpha).put("icons",icons).put("horizontal",horizontal)
        .put("vertical",vertical).put("weight",weight).put("tracking",tracking).put("fit",fit).put("adaptive",adaptive)
        .put("edge",edge).put("readable",readable).put("heading",heading).put("caption",caption)
    fun box(l:CanvasLayer,w:Float,h:Float):RectF{
        val x=w*horizontal/100f
        val y=h*vertical/100f
        val cw=w-2*x
        val ch=h-2*y
        return RectF(x+l.x*cw,y+l.y*ch,x+(l.x+l.width)*cw,y+(l.y+l.height)*ch)
    }
    fun typography(l:CanvasLayer):CanvasLayer{
        if(l.kind !in textKinds)return l
        val family=if(l.kind=="Track title" || (l.kind!="Artist" && l.size>=20))heading else caption
        if(weight==0 && tracking== -6 && family.isEmpty())return l
        return l.copy(font=family.ifEmpty{l.font},fontFile=if(family.isEmpty())l.fontFile else "",weight=if(weight==0)l.weight else weight,tracking=if(tracking== -6)l.tracking else tracking)
    }
    companion object{
        val families=listOf("Sans","Serif","Mono","Condensed")
        val textKinds=setOf("Text","Button","Battery","Weather","Track title","Artist","System info","Network","Screen time","Countdown","Settings shortcut")
        fun parse(j:JSONObject?)=if(j==null)LayoutStyle() else LayoutStyle(
            j.optInt("alpha",100).coerceIn(0,100),j.optInt("icons",100).coerceIn(40,100),
            j.optInt("horizontal").coerceIn(0,20),j.optInt("vertical").coerceIn(0,20),
            j.optInt("weight").takeIf{it in 100..900}?:0,j.optInt("tracking",-6).coerceIn(-6,30),j.optBoolean("fit"),j.optBoolean("adaptive"),j.optBoolean("edge"),j.optBoolean("readable"),
            j.optString("heading").takeIf{it in families}.orEmpty(),j.optString("caption").takeIf{it in families}.orEmpty())
    }
}

// Only appearance fields are persisted. No layer data, media, actions, IDs or locations.
internal object PersonalStyle {
    fun copy(from:Preset,to:Preset)=to.copy(
        radius=from.radius,border=from.border,borderWidth=from.borderWidth,opacity=from.opacity,
        glassStyle=from.glassStyle,gradientAngle=from.gradientAngle,highlight=from.highlight,
        frost=from.frost,innerShade=from.innerShade,edgeGlow=from.edgeGlow,glowColor=BlackStyle.tone(from.glowColor),
        finish=from.finish.copy(zoom=to.finish.zoom,x=to.finish.x,y=to.finish.y),
        padding=from.padding,font=from.font,color=BlackStyle.tone(from.color),layout=from.layout,wideLayout=from.wideLayout)
    fun encode(p:Preset)=copy(p,Preset(id="",name="")).json().toString()
    fun apply(raw:String,to:Preset)=copy(Preset.parse(JSONObject(raw)),to)
}

// Expand controls only into free space. Shared gaps are divided between adjacent actions.
internal fun hitBounds(p:Preset,l:CanvasLayer,w:Float,h:Float,density:Float):RectF{
    val b=p.layout.box(l,w,h)
    // Native views use their bounds for drawing. Checklist rows share one exact grid.
    if(l.kind in listOf("Clock","Date","World clock","Analog clock","Checklist") ||
        (l.action=="None" && l.kind!="Switch"))return b
    val dx=((48*density-b.width())/2).coerceAtLeast(0f)
    val dy=((48*density-b.height())/2).coerceAtLeast(0f)
    val width=minOf(w,b.width()+2*dx)
    val height=minOf(h,b.height()+2*dy)
    val left=(b.left-dx).coerceIn(0f,w-width)
    val top=(b.top-dy).coerceIn(0f,h-height)
    val out=RectF(left,top,left+width,top+height)
    for(other in p.layers){
        if(other.hidden || other.id==l.id || (other.action=="None" && other.kind !in listOf("Switch","Checklist")))continue
        val o=p.layout.box(other,w,h)
        // A diagonal neighbor should only constrain the axis with more free space.
        val gapX=maxOf(o.left-b.right,b.left-o.right)
        val gapY=maxOf(o.top-b.bottom,b.top-o.bottom)
        when{
            gapY>gapX && o.top>=b.bottom-.01f->out.bottom=minOf(out.bottom,(o.top+b.bottom)/2)
            gapY>gapX && o.bottom<=b.top+.01f->out.top=maxOf(out.top,(o.bottom+b.top)/2)
            o.left>=b.right-.01f->out.right=minOf(out.right,(o.left+b.right)/2)
            o.right<=b.left+.01f->out.left=maxOf(out.left,(o.right+b.left)/2)
            o.top>=b.bottom-.01f->out.bottom=minOf(out.bottom,(o.top+b.bottom)/2)
            o.bottom<=b.top+.01f->out.top=maxOf(out.top,(o.bottom+b.top)/2)
            else->return b
        }
    }
    return out
}

@Composable internal fun StylePanel(p:Preset,unfolded:Boolean=false,onLayout:(Boolean)->Unit={},change:(Preset)->Unit){
    val c=LocalContext.current

    var open by rememberSaveable(p.id){mutableStateOf(false)}
    OutlinedButton(onClick={open=!open},modifier=Modifier.fillMaxWidth().testTag("personal_styles")){
        Text(if(open)"Close personal styles" else "Personal styles")
    }
    if(!open)return
    val live by rememberUpdatedState(p)
    val edit by rememberUpdatedState(change)
    val transfer=remember{c.getSharedPreferences("appearance_clipboard",0)}
    var copied by remember{mutableStateOf(transfer.getString("look",null))}
    var feedback by remember{mutableStateOf("")}
    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
        OutlinedButton(onClick={
            copied=PersonalStyle.encode(live)
            val layers=live.layers.map{
                it.copy(value=if(it.kind=="Shape" && it.shapeStyle=="Custom")it.value else "",photo="",photos=emptyList(),iconFile="",app="",url="",gifFile="",latitude="",longitude="",condition="",meter="",label="",action="None")
            }
            transfer.edit().putString("layerStyles",Preset(type="Custom",layers=layers).json().toString()).apply()
            transfer.edit().putString("look",copied).apply()
            feedback="Style copied on this device"
        },modifier=Modifier.testTag("copy_look")){Text("Copy style")}
        OutlinedButton(enabled=copied!=null && transfer.contains("layerStyles"),onClick={
            val source=Preset.parse(JSONObject(transfer.getString("layerStyles","{}")!!)).layers.groupBy{it.kind}
            val index=mutableMapOf<String,Int>()
            val base=PersonalStyle.apply(copied.orEmpty(),live)
            edit(base.copy(layers=base.layers.map{target->
                val n=index.getOrDefault(target.kind,0)
                index[target.kind]=n+1
                val style=source[target.kind]?.getOrNull(n)
                if(style==null)target else CanvasGeometry.pasteStyle(target,style).copy(
                    value=if(target.kind=="Shape" && style.shapeStyle=="Custom")style.value else target.value,
                    glowInk=style.glowInk,shadowX=style.shadowX,
                    option=if(target.kind=="Text")style.option else target.option)
            }))
            feedback="Widget and matching layer styles applied"
        }){Text("Paste with layers")}
        OutlinedButton(enabled=copied!=null,onClick={
            val styled=runCatching{PersonalStyle.apply(copied.orEmpty(),live)}.getOrNull()
            if(styled!=null){edit(styled);feedback="Applied style to both layouts"}else feedback="Copy a style again"
        },modifier=Modifier.testTag("paste_look")){Text("Paste style")}
    }
    if(feedback.isNotBlank())Text(feedback)
    Text("Black finish · both layouts")
    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
        listOf("OLED","Matte","Rim","Frost").forEach{finish->
            TextButton(onClick={edit(BlackSeries.finish(live,finish))}){Text(finish)}
        }
    }
    val custom=p.type=="Custom"
    val separate=custom && p.wideAt>0
    val wide=separate && unfolded
    if(separate){
        Text("Choose which layout to style. Glass settings are shared.")
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
            FilterChip(!wide,{onLayout(false)},{Text("Cover")})
            FilterChip(wide,{onLayout(true)},{Text("Unfolded")})
        }
        if(wide)TextButton(onClick={edit(live.copy(wideLayout=if(live.wideLayout==null)live.layout else null))}){
            Text(if(p.wideLayout==null)"Customize unfolded separately" else "Use cover settings")
        }
    }
    val a=if(wide)p.wideLayout else p.layout
    if(a!=null){
        fun set(next:LayoutStyle)=edit(if(wide)live.copy(wideLayout=next) else live.copy(layout=next))
        @Composable fun adjust(title:String,v:Int,min:Int,max:Int,update:(Int)->Unit){
            Text(title+" · "+v+"%")
            Slider(v.toFloat(),{update(it.roundToInt())},valueRange=min.toFloat()..max.toFloat())
        }
        adjust("Content opacity",a.alpha,0,100){set(a.copy(alpha=it))}
        if(custom){
            Text("Spacing · "+if(wide)"Unfolded" else if(separate)"Cover" else "All sizes")
            Row(Modifier.horizontalScroll(rememberScrollState())){
                FrameStyle.densities.toList().forEach{(name,gap)->
                    TextButton(onClick={set(a.copy(horizontal=gap,vertical=gap,edge=false))}){Text(name)}
                }
            }
            adjust("Icon size",a.icons,40,100){set(a.copy(icons=it))}
            adjust("Side margins",a.horizontal,0,20){set(a.copy(horizontal=it,edge=false))}
            adjust("Top and bottom padding",a.vertical,0,20){set(a.copy(vertical=it,edge=false))}
            FilterChip(a.fit,{set(a.copy(fit=!a.fit))},{Text("Fit whole photo or album cover")})
            Text("Text weight · native clocks keep their own typeface")
            Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                listOf(0,200,300,400,500,600,700,800,900).forEach{v->
                    FilterChip(a.weight==v,{set(a.copy(weight=v))},{Text(if(v==0)"Layer" else v.toString())})
                }
            }
            Text("Letter spacing · "+if(a.tracking== -6)"Layer" else a.tracking.toString()+"%")
            Slider(a.tracking.toFloat(),{set(a.copy(tracking=it.roundToInt()))},valueRange=-6f..30f)
        }
        TextButton(onClick={set(LayoutStyle())}){Text("Reset content style")}
    }
    SavedLooks(p,change)
}

@Composable internal fun SavedLooks(p:Preset,change:(Preset)->Unit){
    val c=LocalContext.current
    val live by rememberUpdatedState(p)
    val edit by rememberUpdatedState(change)
    val prefs=remember{c.getSharedPreferences("personal_styles_v1",0)}
    var name by rememberSaveable(p.id){mutableStateOf("")}
    var names by remember{mutableStateOf(prefs.all.keys.sorted())}
    var message by remember{mutableStateOf("")}
    OutlinedTextField(name,{name=it.take(40)},singleLine=true,label={Text("Style name")},modifier=Modifier.fillMaxWidth().testTag("style_name"))
    val key=name.trim()
    Button(enabled=key.isNotEmpty() && key !in names,onClick={
        prefs.edit().putString(key,PersonalStyle.encode(live)).apply()
        Vault.changed(c)
        names=prefs.all.keys.sorted()
        name=""
        message="Saved "+key
    }){Text("Save personal style")}
    if(key in names)Text("Choose another name.")
    val stars=remember{c.getSharedPreferences("style_favorites",0)}
    var favorites by remember{mutableStateOf(stars.getStringSet("names",emptySet()).orEmpty().toSet())}
    if(names.isNotEmpty())Text("Star a style to keep it at the top.",style=MaterialTheme.typography.bodySmall)
    names.sortedByDescending{it in favorites}.forEach{k->
        Row(Modifier.fillMaxWidth(),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){
            val sample=remember(k,prefs.getString(k,null)){runCatching{
                val style=PersonalStyle.apply(prefs.getString(k,"").orEmpty(),Preset())
                GlassArt.background(112,72,1f,style).asImageBitmap()
            }.getOrNull()}
            IconToggleButton(k in favorites,{checked->
                favorites=if(checked)favorites+k else favorites-k
                stars.edit().putStringSet("names",favorites).apply()
            },Modifier.semantics{contentDescription="Favorite $k"}){
                Text(if(k in favorites)"★" else "☆",style=MaterialTheme.typography.titleLarge)
            }
            if(sample!=null)Image(sample,null,Modifier.size(56.dp,36.dp).background(androidx.compose.ui.graphics.Color.Gray))
            TextButton(onClick={
                val next=runCatching{PersonalStyle.apply(prefs.getString(k,"").orEmpty(),live)}.getOrNull()
                if(next!=null){edit(next);message="Applied "+k}else message="Unable to load "+k
            },modifier=Modifier.weight(1f)){Text("Apply · "+k)}
            TextButton(onClick={favorites=favorites-k;stars.edit().putStringSet("names",favorites).apply();prefs.edit().remove(k).apply();Vault.changed(c);names=prefs.all.keys.sorted();message="Removed "+k}){Text("Remove")}
        }
    }
    val saved=remember(p.id){Store(c).presets().filter{it.id!=p.id}}
    if(saved.isNotEmpty()){
        Text("Copy appearance from a saved widget")
        Row(Modifier.horizontalScroll(rememberScrollState())){
            saved.forEach{other->TextButton(onClick={edit(PersonalStyle.copy(other,live));message="Copied style from "+other.name}){Text(other.name)}}
        }
    }
    if(message.isNotEmpty())Text(message)
}
