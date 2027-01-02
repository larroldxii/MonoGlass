package com.l4rxi.monoglass

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.media.MediaMetadata
import android.media.session.PlaybackState
import android.net.Uri
import android.os.BatteryManager
import android.view.Gravity
import android.widget.RemoteViews
import android.util.TypedValue
import org.json.JSONObject
import java.io.File
import java.util.UUID
import kotlin.math.min
import kotlin.math.max
import kotlin.math.roundToInt

data class CanvasLayer(
    val id:String=UUID.randomUUID().toString(), val kind:String="Text", val label:String="Text",
    val x:Float=.1f, val y:Float=.1f, val width:Float=.55f, val height:Float=.2f,
    val value:String="Your text", val color:String="#FFFFFF", val opacity:Int=100,
    val size:Int=24, val radius:Int=10, val align:String="Center", val font:String="Sans",
    val bold:Boolean=false, val locked:Boolean=false, val hidden:Boolean=false,
    val photo:String="", val app:String="", val action:String="None", val url:String="", val group:String="", val fontFile:String="", val iconFile:String="", val option:String="", val accent:Boolean=false, val photos:List<String> = emptyList(), val interval:Int=15, val latitude:String="", val longitude:String="", val stroke:Int=6, val showValue:Boolean=true, val rotation:Int=0, val shadow:Int=0, val progressStyle:String="Rounded", val shapeStyle:String="Rounded", val mask:String="Rounded", val cropZoom:Int=100, val cropX:Int=0, val cropY:Int=0, val fillEnd:String="", val outline:Int=0, val outlineColor:String="#FFFFFF", val glow:Int=0, val glyph:String="", val iconTint:Boolean=false, val iconBackground:Boolean=false, val gifFile:String="", val spin:Boolean=false, val weight:Int=0, val fillAngle:Int=-1, val shadowY:Int=2, val wideBox:LayerBox?=null, val blur:Int=0, val condition:String="",val meter:String="",val linked:Boolean=false,
    val displayOn:String="Both", val showWhen:String="Always",val tracking:Int=0,val shadowX:Int=0,val glowInk:String="",val habitDay:String="", val componentId:String="", val componentLayer:String="", val lineHeight:Int=110, val countdownStart:String=""
) {
    fun withTarget(input:String)=copy(value=input.take(10),countdownStart=
        if((option=="Deadline" || option==CountdownArt.PLAIN) && input!=value)java.time.LocalDate.now().toString() else countdownStart)
    fun daily()=kind=="Checklist" && option=="Daily habit"
    fun today(day:String=java.time.LocalDate.now().toString()):CanvasLayer{
        if(!daily() || habitDay==day)return this
        return copy(habitDay=day,value=value.lines().joinToString("\n"){row->
            if(UtilityElements.checked(row))"[ ] "+UtilityElements.taskLabel(row.trimStart()) else row
        })
    }
    fun fitted():CanvasLayer { val w=width.coerceIn(.06f,1f);val h=height.coerceIn(.06f,1f);return copy(width=w,height=h,x=x.coerceIn(0f,1f-w),y=y.coerceIn(0f,1f-h)) }
    fun json()=JSONObject().apply {
        put("id",id);put("kind",kind);put("label",label);put("x",x.toDouble());put("y",y.toDouble());put("width",width.toDouble());put("height",height.toDouble());put("value",value);put("color",color);put("opacity",opacity);put("size",size);put("radius",radius);put("align",align);put("font",font);put("bold",bold);put("locked",locked);put("hidden",hidden);put("photo",photo);put("app",app);put("action",action);put("url",url);put("group",group);put("fontFile",fontFile);put("iconFile",iconFile);put("option",option);put("accent",accent);put("photos",org.json.JSONArray(photos));put("interval",interval);put("latitude",latitude);put("longitude",longitude);put("stroke",stroke);put("showValue",showValue);put("rotation",rotation);put("shadow",shadow);put("progressStyle",progressStyle);put("shapeStyle",shapeStyle);put("mask",mask);put("cropZoom",cropZoom);put("cropX",cropX);put("cropY",cropY);put("fillEnd",fillEnd);put("outline",outline);put("outlineColor",outlineColor);put("glow",glow);put("glyph",glyph);put("iconTint",iconTint);put("iconBackground",iconBackground);put("gifFile",gifFile);put("spin",spin);put("weight",weight);put("fillAngle",fillAngle);put("shadowY",shadowY);put("blur",blur);put("condition",condition);put("meter",meter);put("linked",linked);put("displayOn",displayOn);put("showWhen",showWhen);put("tracking",tracking);put("shadowX",shadowX);put("glowInk",glowInk);put("habitDay",habitDay)
        put("lineHeight",lineHeight)
        if (componentId.isNotEmpty()) put("componentId",componentId).put("componentLayer",componentLayer)
        if(countdownStart.isNotEmpty())put("countdownStart",countdownStart)
        wideBox?.let{put("wideBox",it.json())}
    }
    companion object {
        val kinds=listOf("Text","Button","Switch","Shape","Photo","Clock","Date","Battery","Track title","Artist","Album art","Progress","Previous","Play / pause","Next","App shortcut","Icon","Analog clock","Calendar","Countdown","Ring","System info","Weather","Slideshow","HA control","GIF","Music bars","World clock","Agenda","Checklist","Screen time","Network","Settings shortcut","Photo collage")
        val actions=listOf("None","Edit widget","Open app","Open URL","Previous","Play / pause","Next","Back 10s","Forward 10s","Refresh","Home Assistant","Open settings","Toggle details")+PlayerTools.modes+PlayerTools.timers.keys
        fun create(kind:String)=CanvasLayer(kind=kind,label=kind,value=when(kind){"Text"->"Your text";"Button"->"Refresh";"Switch"->"Off";"Countdown"->java.time.LocalDate.now().plusDays(7).toString();"HA control"->"light.example";"Checklist"->"[ ] First task\n[ ] Second task";else->""},width=if(kind in listOf("Previous","Next","Play / pause","Album art","App shortcut","Icon","Analog clock","Ring")) .35f else .8f,height=when(kind){"Calendar","Agenda","Checklist","Photo collage"->.8f;"Photo","Shape","Album art","App shortcut","Icon","Analog clock","Ring","Slideshow","GIF","Music bars"->.45f;else->.20f},color=if(kind=="Shape")"#353539" else "#FFFFFF",action=when(kind){"Button"->"Refresh";"Previous","Next","Play / pause"->kind;"App shortcut"->"Open app";"HA control"->"Home Assistant";"Settings shortcut"->"Open settings";"Agenda"->"Open settings";"Weather","Slideshow"->"Refresh";else->"None"},option=when(kind){"Ring"->"Battery";"System info"->"RAM used";"Weather"->"Temperature";"HA control"->"Toggle light";"World clock"->"UTC";"Settings shortcut"->"Wi-Fi";"Agenda"->"Calendar";else->""})
        fun parse(j:JSONObject):CanvasLayer {
            fun f(key:String,default:Double)=j.optDouble(key,default).let{if(it.isFinite())it.toFloat()else default.toFloat()}
            return CanvasLayer(id=j.optString("id",UUID.randomUUID().toString()),kind=j.optString("kind").takeIf{it in kinds}?:"Text",label=j.optString("label","Layer").take(80),x=f("x",.1),y=f("y",.1),width=f("width",.55),height=f("height",.2),value=j.optString("value","").take(if(j.optString("kind")=="Checklist")282 else 250),color=j.optString("color","#FFFFFF").takeIf{it.matches(Regex("#[0-9a-fA-F]{6}"))}?:"#FFFFFF",opacity=j.optInt("opacity",100).coerceIn(0,100),size=j.optInt("size",24).coerceIn(8,100),radius=j.optInt("radius",10).coerceIn(0,50),align=j.optString("align","Center").takeIf{it in listOf("Left","Center","Right")}?:"Center",font=j.optString("font","Sans").takeIf{it in WidgetFonts.families}?:"Sans",bold=j.optBoolean("bold"),locked=j.optBoolean("locked"),hidden=j.optBoolean("hidden"),photo=j.optString("photo").takeIf{it.matches(Regex("[a-f0-9-]+\\.jpg"))}?:"",app=j.optString("app").take(200),action=j.optString("action").takeIf{it in actions}?:"None",url=j.optString("url").take(1000),group=j.optString("group").take(80),fontFile=j.optString("fontFile").takeIf{it.matches(Regex("[a-f0-9-]+\\.font"))}?:"",iconFile=j.optString("iconFile").takeIf{it.matches(Regex("[a-f0-9-]+\\.png"))}?:"",option=j.optString("option").take(80),accent=j.optBoolean("accent"),photos=j.optJSONArray("photos")?.let{a->(0 until minOf(a.length(),20)).map{a.optString(it)}.filter{it.matches(Regex("[a-f0-9-]+\\.jpg"))}}?:emptyList(),interval=j.optInt("interval",15).coerceIn(15,120),latitude=j.optString("latitude").take(24),longitude=j.optString("longitude").take(24),stroke=j.optInt("stroke",6).coerceIn(1,30),showValue=j.optBoolean("showValue",true),rotation=if(j.optString("kind") in listOf("Switch","Checklist"))0 else j.optInt("rotation",0).coerceIn(-180,180),shadow=j.optInt("shadow",0).coerceIn(0,24),progressStyle=j.optString("progressStyle","Rounded").takeIf{it in listOf("Rounded","Square","Segments","Dot")}?:"Rounded",shapeStyle=j.optString("shapeStyle","Rounded").takeIf{(it in listOf("Room tile","Row") && j.optString("kind")=="HA control") || it in listOf("Rounded","Rectangle","Circle","Oval","Diamond","Triangle","Custom")}?:"Rounded",mask=j.optString("mask","Rounded").takeIf{it in listOf("Rounded","Rectangle","Circle","Oval","Diamond","Triangle","Custom")}?:"Rounded",cropZoom=j.optInt("cropZoom",100).coerceIn(100,250),cropX=j.optInt("cropX",0).coerceIn(-100,100),cropY=j.optInt("cropY",0).coerceIn(-100,100),fillEnd=j.optString("fillEnd").takeIf{it.matches(Regex("#[0-9a-fA-F]{6}"))}?:"",outline=j.optInt("outline",0).coerceIn(0,12),outlineColor=j.optString("outlineColor","#FFFFFF").takeIf{it.matches(Regex("#[0-9a-fA-F]{6}"))}?:"#FFFFFF",glow=j.optInt("glow",0).coerceIn(0,24),glyph=j.optString("glyph").take(30),iconTint=j.optBoolean("iconTint"),iconBackground=j.optBoolean("iconBackground"),gifFile=j.optString("gifFile").takeIf{it.matches(Regex("[a-f0-9-]+\\.gif"))}?:"",spin=j.optBoolean("spin"),weight=j.optInt("weight").takeIf{it in 100..900}?:0,fillAngle=j.optInt("fillAngle",-1).coerceIn(-1,360),shadowY=j.optInt("shadowY",2).coerceIn(-24,24),wideBox=LayerBox.parse(j.optJSONObject("wideBox")),blur=j.optInt("blur").coerceIn(0,24),condition=j.optString("condition").take(120),meter=j.optString("meter").take(120),linked=j.optBoolean("linked"),
                displayOn=j.optString("displayOn").takeIf{it in listOf("Cover","Unfolded",SizeForms.EXTRA)}?:"Both",
                showWhen=j.optString("showWhen").takeIf{it in listOf("Collapsed","Expanded")}?:"Always",
                tracking=j.optInt("tracking").coerceIn(-5,30),shadowX=j.optInt("shadowX").coerceIn(-24,24),
                countdownStart=j.optString("countdownStart").take(10), lineHeight=j.optInt("lineHeight",110).coerceIn(80,180), componentId=j.optString("componentId").take(80), componentLayer=j.optString("componentLayer").take(80), habitDay=j.optString("habitDay").take(10),glowInk=j.optString("glowInk").takeIf{it.matches(Regex("#[0-9a-fA-F]{6}"))}?:"").fitted()
        }
    }
}

object CanvasArt {
    private val images=object:android.util.LruCache<String,Bitmap>(12*1024*1024){override fun sizeOf(key:String,value:Bitmap)=value.allocationByteCount}
    private val faces=android.util.LruCache<String,Typeface>(16)
    fun clearCache(){images.evictAll();faces.evictAll()}
    fun localImage(ctx:Context,name:String):Bitmap? {
        if(name.isBlank())return null
        val f=File(ctx.filesDir,name)
        val key=f.path+":"+f.lastModified()+":"+f.length()
        images.get(key)?.let{return it}
        val options=BitmapFactory.Options().apply{inJustDecodeBounds=true}
        BitmapFactory.decodeFile(f.path,options)
        val longest=max(options.outWidth,options.outHeight)
        if(longest<=0)return null
        options.inJustDecodeBounds=false
        while(longest/options.inSampleSize.coerceAtLeast(1)>1536){
            options.inSampleSize=options.inSampleSize.coerceAtLeast(1)*2
        }
        return BitmapFactory.decodeFile(f.path,options)?.also{images.put(key,it)}
    }
    private fun native(l:CanvasLayer)=l.kind in listOf("Clock","Date","Analog clock","World clock")
    fun rect(l:CanvasLayer,w:Float,h:Float)=RectF(l.x*w,l.y*h,(l.x+l.width)*w,(l.y+l.height)*h)
    private fun tint(l:CanvasLayer):Int {val c=Color.parseColor(l.color);return Color.argb(l.opacity*255/100,Color.red(c),Color.green(c),Color.blue(c))}
    private fun shortcutIcon(c:Canvas,r:RectF,name:String,paint:Paint,scale:Float){
        ControlArt.icon(c,r.centerX(),r.centerY(),minOf(32*scale,r.width()*.78f,r.height()*.86f),name,paint.color)
    }
    internal fun face(ctx:Context,l:CanvasLayer):Typeface {
        if(l.kind=="Clock")when(l.option){
            "Matrix"->return ctx.resources.getFont(R.font.mg_matrix)
            "Segments"->return ctx.resources.getFont(R.font.mg_segments)
        }
        if(WidgetFonts.launcherClock(l))return WidgetFonts.clockFace(l)
        if(WidgetFonts.uses(l))return WidgetFonts.dm(ctx,if(l.weight==0)(if(l.bold)700 else 400) else l.weight)
        val imported=if(l.fontFile.isNotEmpty())runCatching{faces.get(l.fontFile)?:Typeface.createFromFile(File(ctx.filesDir,l.fontFile)).also{faces.put(l.fontFile,it)}}.getOrNull()else null; val base=imported?:Typeface.create(when(l.font){"Serif"->"serif";"Mono"->"monospace";"Condensed"->"sans-serif-condensed";else->"sans-serif"},Typeface.NORMAL)
        val weight=if(l.weight==0) (if(l.bold)700 else 400) else l.weight
        return if(android.os.Build.VERSION.SDK_INT>=28)Typeface.create(base,weight,false)
            else Typeface.create(base,if(weight>=600)Typeface.BOLD else Typeface.NORMAL)
    }
    /** The size [text] settles on for the widest time, so the launcher's clock matches the preview. */
    private fun clockSize(ctx:Context,l:CanvasLayer,r:RectF,density:Float,half:WorldArt.Half?=null):Float {
        val paint=Paint().apply{typeface=face(ctx,l);textSize=l.size*density}
        if(l.option in listOf("Matrix","Segments"))paint.textSize=minOf(paint.textSize,((r.width()-5*density)/2.7f).coerceAtLeast(1f))
        val metrics=paint.fontMetrics
        paint.textSize=minOf(paint.textSize,r.height()*(paint.textSize/(metrics.descent-metrics.ascent).coerceAtLeast(1f)).coerceIn(.76f,.86f))
        val need=if(half!=null)WorldArt.widest(half,HourStyle.is24(ctx),paint) else paint.measureText(WidgetFonts.widest(l,HourStyle.is24(ctx)))
        val available=(r.width()-4*density).coerceAtLeast(1f)
        return if(need>available)paint.textSize*available/need else paint.textSize
    }
    private fun text(ctx:Context,c:Canvas,r:RectF,l:CanvasLayer,scale:Float,s:String,overflow:((String)->Unit)?=null) {
        if ('\n' in s) {
            val lines = s.lines().take(12)
            if(s.count{it=='\n'}>=12)overflow?.invoke(l.id)
            val spacing = l.lineHeight / 100f
            val height = minOf(l.size * scale * 1.32f, r.height() / (1 + spacing * (lines.size - 1)))
            val first = r.centerY() - height * (1 + spacing * (lines.size - 1)) / 2
            lines.forEachIndexed { i,line ->
                val top = first + i * height * spacing
                text(ctx,c,RectF(r.left,top,r.right,top+height),l,scale,line,overflow)
            }
            return
        }
        val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=tint(l);typeface=face(ctx,l);textSize=l.size*scale;textAlign=when(l.align){"Left"->Paint.Align.LEFT;"Right"->Paint.Align.RIGHT;else->Paint.Align.CENTER}}
        if(l.kind=="Clock" && l.option in listOf("Matrix","Segments"))
            paint.textSize=minOf(paint.textSize,((r.width()-5*scale)/2.7f).coerceAtLeast(1f))
        if(l.fontFile.isEmpty() && s.any{it.isDigit()})paint.fontFeatureSettings="'tnum'"
        // Launchers ignore letter spacing on live clocks.
        paint.letterSpacing=if(WidgetFonts.launcherClock(l))0f else l.tracking/100f
        // Allow compact rows to use their actual font metrics without clipping descenders.
        val metrics=paint.fontMetrics
        val ratio=(paint.textSize/(metrics.descent-metrics.ascent).coerceAtLeast(1f)).coerceIn(.76f,.86f)
        paint.textSize=minOf(paint.textSize,r.height()*ratio)
        val x=when(l.align){"Left"->r.left+2*scale;"Right"->r.right-2*scale;else->r.centerX()}
        if(s.isNotBlank()){
            val available=(r.width()-4*scale).coerceAtLeast(1f)
            val need=paint.measureText(if(WidgetFonts.launcherClock(l))WidgetFonts.widest(l,HourStyle.is24(ctx)) else s)
            if(need>available){
                val floor=if(l.kind in listOf("Clock","World clock","Date")) 5*scale else if(l.kind=="Text" && l.option=="Fit") 6*scale else if(l.kind in listOf("Text","Track title","Artist"))max(11*scale,paint.textSize*.72f) else 10*scale
                paint.textSize=max(min(floor,paint.textSize),paint.textSize*available/need)
            }
        }
        val fm=paint.fontMetrics;val baseline=r.centerY()-(fm.ascent+fm.descent)/2
        val text=android.text.TextUtils.ellipsize(s,android.text.TextPaint(paint),(r.width()-4*scale).coerceAtLeast(1f),android.text.TextUtils.TruncateAt.END).toString()
        if(text!=s)overflow?.invoke(l.id)
        if(l.shadow>0){
            paint.setShadowLayer(l.shadow*scale,scale*l.shadowX,scale*l.shadowY,Color.BLACK)
            if(l.glow>0)c.drawText(text,x,baseline,paint)
        }
        if(l.glow>0)paint.setShadowLayer(l.glow*scale,0f,0f,tint(l.copy(color=l.glowInk.ifEmpty{l.color})))
        if(l.outline>0){val edge=Paint(paint).apply{style=Paint.Style.STROKE;strokeWidth=l.outline*scale;color=Color.parseColor(l.outlineColor);alpha=l.opacity*255/100};c.drawText(text,x,baseline,edge)}
        val soft=if(text==s)TwoTone.split(l,s) else -1
        if(soft<0)c.drawText(text,x,baseline,paint)
        else{
            val left=when(paint.textAlign){Paint.Align.LEFT->x;Paint.Align.RIGHT->x-paint.measureText(s);else->x-paint.measureText(s)/2}
            paint.textAlign=Paint.Align.LEFT
            c.drawText(s,0,soft,left,baseline,paint)
            paint.color=TwoTone.soften(paint.color,l)
            c.drawText(s,soft,s.length,left+paint.measureText(s,0,soft),baseline,paint)
        }
        if(l.option=="Next alarm" && l.glyph=="Alarm" && l.align=="Right"){
            val side=paint.textSize*1.15f
            val right=x-paint.measureText(text)-paint.textSize*.45f
            if(right-side>=r.left)FlatArt.glyph(c,RectF(right-side,r.centerY()-side/2,right,r.centerY()+side/2),"Alarm",tint(l))
        }
    }
    private fun sampleAgenda(ctx:Context,gap:String)=listOf("09:30" to "Team sync","11:00" to "Review","14:00" to "Studio")
        .map{(time,title)->HourStyle.show(time,HourStyle.is24(ctx))+gap+title}
    private fun image(c:Canvas,r:RectF,l:CanvasLayer,scale:Float,b:Bitmap,tinted:Boolean=false,angle:Float=0f,fit:Boolean=false) {
        val p=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply{alpha=l.opacity*255/100;if(tinted)colorFilter=PorterDuffColorFilter(Color.parseColor(l.color),PorterDuff.Mode.SRC_IN) else if(l.kind=="Icon"||l.kind=="App shortcut")colorFilter=ColorMatrixColorFilter(ColorMatrix().apply{setSaturation(0f)})}
        if(l.kind=="Photo" && l.option=="Texture"){
            p.shader=android.graphics.BitmapShader(b,android.graphics.Shader.TileMode.REPEAT,android.graphics.Shader.TileMode.REPEAT).apply {
                val factor=96f*scale*l.cropZoom/100f/max(b.width,b.height)
                setLocalMatrix(android.graphics.Matrix().apply { setScale(factor,factor) })
            }
            c.drawRect(r,p)
            return
        }
        val z=if(fit)min(r.width()/b.width,r.height()/b.height) else max(r.width()/b.width,r.height()/b.height)*l.cropZoom/100f;val dw=b.width*z;val dh=b.height*z
        val x=if(fit)r.centerX() else r.centerX()+(dw-r.width())*l.cropX/200f;val y=if(fit)r.centerY() else r.centerY()+(dh-r.height())*l.cropY/200f
        val path=GlassEffects.shape(r,l.mask,l.radius*scale)
        c.save();c.clipPath(path);if(angle!=0f)c.rotate(angle,r.centerX(),r.centerY());c.drawBitmap(b,null,RectF(x-dw/2,y-dh/2,x+dw/2,y+dh/2),p);c.restore()
        if(l.outline>0)c.drawPath(path,Paint(Paint.ANTI_ALIAS_FLAG).apply{style=Paint.Style.STROKE;strokeWidth=l.outline*scale;color=Color.parseColor(l.outlineColor);alpha=l.opacity*255/100})
    }
    fun render(ctx:Context,p:Preset,w:Int,h:Int,scale:Float,nativeClock:Boolean=false, animationMs:Long=0,spectrum:FloatArray?=null,sample:Boolean=false,playback:PlaybackFrame?=null,sky:String?=null,moving:Boolean=false,overflow:((String)->Unit)?=null):Bitmap {
        val p=if(nativeClock)p else BlackStyle.display(Expressions.resolve(ctx,if(sample)GallerySamples.project(p,HourStyle.is24(ctx)) else p,playback),ctx)
        val bitmap=WidgetImages.background(w,h,scale,p).copy(Bitmap.Config.ARGB_8888,true)
        val c=Canvas(bitmap)
        val ctrl=if(!sample && playback==null && (p.kit.albumGlow || p.layers.any(WidgetHealth::mediaLayer)))Music.controller(ctx,p.kit.player) else null
        val state=playback?.state?:ctrl?.playbackState
        val playing=sample || state?.state==PlaybackState.STATE_PLAYING
        val meta=playback?.metadata?:ctrl?.metadata
        val duration=if(sample)240000L else meta?.getLong(MediaMetadata.METADATA_KEY_DURATION)?:0L
        val position=if(sample)102000L+animationMs%48000L else Music.positionAt(state,duration)
        val now=if(sample)java.util.Calendar.getInstance().apply{
            set(java.util.Calendar.HOUR_OF_DAY,10);set(java.util.Calendar.MINUTE,8)
        }.time else java.util.Date()
        val art=if(!p.kit.albumGlow && p.layers.none{!it.hidden && it.kind=="Album art"})null else if(sample)GallerySamples.sleeve(p.name) else playback?.art?:Music.art(ctrl)
        val backdrop=p.glassStyle!="Clear" && p.glassStyle!="Pure OLED"
        if(backdrop && p.kit.albumGlow && art!=null)PlaybackStyle.glow(c,art)
        if(p.layout.alpha<100)c.saveLayerAlpha(0f,0f,w.toFloat(),h.toFloat(),p.layout.alpha*255/100)
        val station=p.layers.firstOrNull{!it.hidden && it.kind=="Weather" && it.value=="Daylight"}
        val sunlight=station?.let{Weather.daylight(ctx,it,sample)}
        if(sunlight!=null){
            c.save()
            val bounds=RectF(0f,0f,w.toFloat(),h.toFloat())
            // Nocturne glass stays black behind the sun path.
            if(backdrop && p.glassStyle!=NocturneArt.surface)SignatureArt.scene(c,bounds,p,scale,49,weather=true)
            val chart=if(station.height>.4f)RectF(w*.47f,h*.38f,w*.94f,h*.91f)
                else RectF(w*.08f,h*.57f,w*.92f,h*.94f)
            EditionArt.daylight(c,chart,sunlight,tint(station),HourStyle.is24(ctx),WidgetFonts.detail(ctx,station))
            c.restore()
        }
        if(!nativeClock && animationMs>0 && sky!=null)Atmosphere.draw(c,p,w,h,scale,sky,animationMs)
        var locationAsked=false
        // The roomiest weather layer carries the note about an old reading.
        val readings=p.layers.filter{!it.hidden && it.kind=="Weather" && it.option!="Live capsule"}
        val ageLayer=(readings.firstOrNull{it.value==WeatherCharts.BARE}
            ?:readings.maxByOrNull{p.layout.box(it,w.toFloat(),h.toFloat()).height()})?.id
        val musicFraction=if(duration>0)(position.toFloat()/duration).coerceIn(0f,1f)else null
        val flipped=p.layers.filter{!it.hidden && (it.kind=="Album art" && it.spin && it.option=="Track details" || it.action==HomePanels.art && !it.spin)}
        p.layers.filterNot{it.hidden}.forEach{layer->
            if(flipped.any{PlaybackStyle.spindle(it,layer)})return@forEach
            val l=p.layout.typography(layer)
            val r=p.layout.box(l,w.toFloat(),h.toFloat())
            if(l.kind in listOf("Icon","App shortcut","Previous","Next","Play / pause","Settings shortcut") && p.layout.icons!=100){
                val factor=p.layout.icons/100f
                r.inset(r.width()*(1f-factor)/2,r.height()*(1f-factor)/2)
            }
            val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=tint(l)}
            c.save()
            if(!native(l)&&l.rotation!=0)c.rotate(l.rotation.toFloat(),r.centerX(),r.centerY())
            if(l.kind=="Shape"&&l.shadow>0){val shadow=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=Color.argb(l.opacity*130/100,0,0,0);maskFilter=BlurMaskFilter((l.shadow*scale).coerceAtLeast(.5f),BlurMaskFilter.Blur.NORMAL)};val bounds=RectF(r).apply{offset(l.shadowX*scale,l.shadowY*scale)};c.drawPath(Contour.path(l,bounds,scale),shadow)}
            if(l.kind=="Shape"&&l.glow>0)c.drawPath(Contour.path(l,r,scale),Paint(paint).apply{maskFilter=BlurMaskFilter((l.glow*scale).coerceAtLeast(.5f),BlurMaskFilter.Blur.OUTER)})
            c.clipRect(r)
            when(l.kind) {
                "Shape"->if(WorldArt.supports(l.option))WorldArt.draw(ctx,c,r,l.option,p,now.toInstant())
                else if(l.option==PlayerParts.SCRIM)PlayerParts.scrim(c,r,p.radius*scale,l.opacity)
                else if(l.option=="Zone label")EditionArt.zoneLabel(c,r,l,p,tint(l.copy(color=p.color)),now.toInstant(),WidgetFonts.detail(ctx,l))
                else if(l.option=="Moonrise"){if(backdrop)SignatureArt.scene(c,r,p,scale,l.opacity)}
                else if(l.option=="Steel bezel" || l.option=="Black bezel")BlackDetails.bezel(c,r,l) else {val path=Contour.path(l,r,scale)
                    if(l.fillEnd.isNotEmpty()){
                        val rad=Math.toRadians(l.fillAngle.toDouble())
                        val x=kotlin.math.cos(rad).toFloat();val y=kotlin.math.sin(rad).toFloat()
                        val extent=(r.width()*kotlin.math.abs(x)+r.height()*kotlin.math.abs(y))/2
                        val dx=if(l.fillAngle<0)r.width()/2 else x*extent
                        val dy=if(l.fillAngle<0)r.height()/2 else y*extent
                        paint.shader=LinearGradient(r.centerX()-dx,r.centerY()-dy,r.centerX()+dx,r.centerY()+dy,intArrayOf(tint(l),tint(l.copy(color=l.fillEnd))),null,Shader.TileMode.CLAMP)
                    }
                    c.drawPath(path,paint);paint.shader=null
                    if(l.option=="Flap")BlackDetails.flap(c,r,l,path)
                    if(l.outline>0)c.drawPath(path,Paint(Paint.ANTI_ALIAS_FLAG).apply{style=Paint.Style.STROKE;strokeWidth=l.outline*scale;color=Color.parseColor(l.outlineColor);alpha=l.opacity*255/100})
                }
                "Photo"->{val b=if(sample)GallerySamples.art(p.name.hashCode()+p.layers.indexOf(layer)) else if(l.photo.isNotEmpty())localImage(ctx,l.photo)else null;if(PhotoArt.supports(l.option)){
                    val words=p.layers.firstOrNull{it.kind=="Text"}
                    PhotoArt.draw(c,r,l.option,words?.value.orEmpty(),words?.let(::tint)?:Color.WHITE,p.radius*scale,WidgetFonts.detail(ctx,words?:l),WidgetFonts.detail(ctx,words?:l,600),WidgetFonts.detail(ctx,words?:l,700),
                        photo=b?.let{picture->{box,corner->image(c,box,l.copy(mask="Rounded",radius=corner.roundToInt()),1f,PhotoSoftener.apply(picture,l.blur),fit=p.layout.fit)}})
                }else if(b!=null && l.option=="Print")EditionArt.print(c,r,l,PhotoSoftener.apply(b,l.blur))
                    else if(b!=null)image(c,if(l.option=="Floating")LumenArt.mount(c,r,l,scale) else r,l,scale,PhotoSoftener.apply(b,l.blur),fit=p.layout.fit)else text(ctx,c,r,l,scale,"Choose photo")}
                "Album art"->{
                    val angle=if(l.spin&&!nativeClock && playing)(animationMs%12000)*.03f else 0f
                    if(l.option in PlayerParts.records)PlayerParts.record(c,r,l.option,p.radius*scale,l.opacity,art,
                        if(playing && !nativeClock && animationMs>0)(animationMs%PlayerParts.period)*360f/PlayerParts.period else 0f,scale)
                    else if(l.option==PlayerParts.ART && art==null)PlayerParts.empty(c,r,l.radius*scale,tint(l))
                    else if(l.option=="Bleed"){
                        if(art!=null)NocturneArt.bleed(c,r,RectF(1f,1f,w-1f,h-1f),p.radius*scale,scale,p,PhotoSoftener.apply(art,l.blur),l.opacity)
                    }else if(l.option=="Track details"){
                        val width=r.width()
                        val height=r.height()
                        val fraction=musicFraction?:0f
                        val time=if(duration>0)Music.format(position)+" / "+Music.format(duration) else if(playing)"Live" else "–:––"
                        text(ctx,c,RectF(r.left,r.top+height*.56f,r.right,r.top+height*.84f),
                            l.copy(align="Center",font="Mono",size=13),scale,time)
                        PlaybackStyle.waveform(c,RectF(r.left,r.top+height*.08f,r.right,r.top+height*.42f),
                            paint,"Mirror",if(playing)(animationMs%1508000L)/240f else 0f,spectrum)
                        if(p.layers.none{!it.hidden && it.kind=="Progress" && it.meter.isBlank()}){
                            paint.alpha=l.opacity*70/100
                            c.drawRoundRect(r.left,r.top+height*.86f,r.right,r.top+height*.91f,scale,scale,paint)
                            paint.color=tint(l)
                            c.drawRoundRect(r.left,r.top+height*.86f,r.left+width*fraction,r.top+height*.91f,scale,scale,paint)
                        }
                    }else if(l.option=="CD"){
                        Contour.disc(c,r,l.opacity)
                        val d=min(r.width(),r.height())*.40f
                        if(art!=null)image(c,RectF(r.centerX()-d,r.centerY()-d,r.centerX()+d,r.centerY()+d),l.copy(mask="Circle",opacity=l.opacity/2),scale,art,angle=angle)
                    }else if(l.spin && l.mask=="Circle"){
                        val radius=min(r.width(),r.height())*.5f
                        val vinyl=Paint(Paint.ANTI_ALIAS_FLAG)
                        val groove=l.option=="Groove" || l.option=="Tonearm"
                        vinyl.shader=if(groove)SweepGradient(r.centerX(),r.centerY(),
                            intArrayOf(0xff080808.toInt(),0xff777777.toInt(),0xff1a1a1a.toInt(),0xff090909.toInt(),
                                0xff626262.toInt(),0xff101010.toInt(),0xff080808.toInt()),null)
                        else SweepGradient(r.centerX(),r.centerY(),intArrayOf(0xff111111.toInt(),0xff444444.toInt(),0xff131313.toInt(),0xff393939.toInt(),0xff111111.toInt()),null)
                        vinyl.alpha=l.opacity*255/100
                        c.drawCircle(r.centerX(),r.centerY(),radius,vinyl)
                        vinyl.shader=null;vinyl.style=Paint.Style.STROKE;vinyl.strokeWidth=.7f
                        vinyl.color=Color.argb(l.opacity*36/100,255,255,255)
                        if(groove){
                            vinyl.color=Color.argb(l.opacity*95/100,0,0,0)
                            vinyl.strokeWidth=(radius/85f).coerceAtLeast(.6f)
                            for(i in 1..26)c.drawCircle(r.centerX(),r.centerY(),radius*(.345f+i*.024f),vinyl)
                        }else for(i in 1..8)c.drawCircle(r.centerX(),r.centerY(),radius*(.60f+i*.045f),vinyl)
                        if(groove && angle!=0f){
                            c.save()
                            c.rotate(angle,r.centerX(),r.centerY())
                            vinyl.strokeCap=Paint.Cap.ROUND
                            for(i in 0..2){
                                val ring=radius*(.62f+i*.11f)
                                vinyl.color=Color.argb(l.opacity*(48-i*9)/100,255,255,255)
                                c.drawArc(r.centerX()-ring,r.centerY()-ring,r.centerX()+ring,r.centerY()+ring,
                                    i*94f,38f+i*8f,false,vinyl)
                            }
                            c.restore()
                        }
                        val d=radius*(if(groove).345f else .6f)
                        val label=RectF(r.centerX()-d,r.centerY()-d,r.centerX()+d,r.centerY()+d)
                        if(art!=null)image(c,label,l,scale,art,angle=angle)
                        else {
                            c.save();c.rotate(angle,r.centerX(),r.centerY())
                            text(ctx,c,label,l,scale,"♫");c.restore()
                        }
                        if(groove)c.drawCircle(r.centerX(),r.centerY(),radius*.048f,Paint(Paint.ANTI_ALIAS_FLAG).apply{color=Color.BLACK;alpha=l.opacity*255/100})
                        if(l.option=="Deck" || l.option=="Tonearm")BlackDetails.deck(c,r,l)
                    }else if(art!=null)image(c,r,if(l.option=="Sleeve")l.copy(radius=p.radius) else l,scale,PhotoSoftener.apply(art,l.blur),angle=angle,fit=p.layout.fit)
                    else if(l.option!="Sleeve")text(ctx,c,r,l,scale,"♫")
                }
                "Icon","App shortcut"->if(AppPicks.sized(l))AppPicks.draw(ctx,c,r,l,tint(l),l.size*scale,scale,WidgetFonts.detail(ctx,l,if(l.weight>=600)l.weight else 500),WidgetFonts.detail(ctx,l,if(l.weight>=600)l.weight else 600))
                else if(AppPicks.drawn(l))AppPicks.draw(ctx,c,r,l,tint(l),scale){box,name->text(ctx,c,box,l.copy(align="Left"),scale,name)}
                else if(l.option=="Tile" && l.glyph.isNotBlank() && l.iconFile.isBlank()){
                    FlatArt.tile(c,r,tint(l)){box,ink->FlatArt.glyph(c,box,l.glyph,ink)}
                }else{
                    if(l.iconBackground)c.drawPath(GlassEffects.shape(r,l.mask,l.radius*scale),Paint(Paint.ANTI_ALIAS_FLAG).apply{color=Color.argb(l.opacity*45/100,255,255,255)})
                    val iconRect=RectF(r).apply{if(l.iconBackground)inset(width()*.15f,height()*.15f)}
                    val b=if(l.iconFile.isNotBlank())localImage(ctx,l.iconFile)else if(l.glyph.isNotBlank())StudioIcons.bitmap(
                        // Small battery layouts have no room for a status line, so the icon says it.
                        if(l.glyph=="Battery" && (p.kit.home.sizes in SizeForms.batteries || p.kit.home.sizes in SizeForms.monitors) && !sample && BatteryParts.charging(ctx))"Bolt" else l.glyph)else if(l.kind=="App shortcut")runCatching{GlassArt.icon(ctx.packageManager.getApplicationIcon(l.app),p.monochrome)}.getOrNull()else null
                    if(b!=null){val side=min(iconRect.width(),iconRect.height());image(c,RectF(iconRect.centerX()-side/2,iconRect.centerY()-side/2,iconRect.centerX()+side/2,iconRect.centerY()+side/2),l,scale,b,l.iconTint||l.glyph.isNotBlank())}else text(ctx,c,r,l,scale,if(l.kind=="Icon")"Icon" else "App")
                }
                "GIF"->{val frame=AnimatedAssets.frame(ctx,l.gifFile,if(nativeClock)0 else animationMs);if(frame!=null)image(c,r,l,scale,frame)else text(ctx,c,r,l,scale,"Choose GIF")}
                "Music bars"->if(l.option==PlayerParts.WAVE){
                    // The home screen loop draws the bars itself while they move.
                    if(!moving)PlayerParts.wave(c,r,tint(l),scale,if(sample)"Still Water" else PlayerParts.song(meta),if(!sample && meta==null)0f else musicFraction,
                        if(playing && !nativeClock && animationMs>0)(animationMs%PlayerParts.period).toFloat()/PlayerParts.period else null,spectrum)
                }else if(l.option=="Ribbon" || l.option=="Mirror"){
                    val phase=if(playing&&!nativeClock)(animationMs%1508000L)/240f else 0f
                    if(l.value=="Position" && musicFraction!=null){
                        val dim=Paint(paint).apply{alpha=paint.alpha/3}
                        PlaybackStyle.waveform(c,r,dim,l.option,phase,spectrum)
                        c.clipRect(r.left,r.top,r.left+r.width()*musicFraction,r.bottom)
                    }
                    PlaybackStyle.waveform(c,r,paint,l.option,phase,spectrum)
                }else{val bars=if (l.option=="Wave") 32 else 16;val step=r.width()/bars
                    for(i in 0 until bars){val phase=if(playing&&!nativeClock)animationMs/180.0 else 0.0;val h=r.height()*(.12f+.80f*(spectrum?.get(i*32/bars)?:kotlin.math.abs(kotlin.math.sin(i*(if(l.option=="Wave") .23 else 1.71)+phase)).toFloat()));val bar=RectF(r.left+i*step+step*.14f,r.centerY()-h/2,r.left+(i+1)*step-step*.14f,r.centerY()+h/2);when(l.option) {
                            "Dots" -> c.drawCircle(bar.centerX(),bar.top,step*.28f,paint)
                            "Steps" -> {
                                val unit = r.height()/10
                                repeat((h/unit).toInt().coerceIn(1,10)) { n ->
                                    val bottom=r.bottom-n*unit
                                    c.drawRect(bar.left,bottom-unit*.72f,bar.right,bottom,paint)
                                }
                            }
                            else -> c.drawRoundRect(bar,step*.3f,step*.3f,paint)
                        }}
                }
                "Progress"->{val part=l.meter.toFloatOrNull()?:musicFraction?:0f
                    if(l.option=="Fill")NocturneArt.level(c,RectF(r).apply{inset(1f,1f)},p.radius*scale,scale,p,tint(l),part)
                    else if(l.option=="Tape")BlackDetails.tape(c,r,l,part,if(nativeClock||!playing)0f else (animationMs%3600L)/10f)
                    else if(l.option=="Dots")BlackDetails.dots(c,r,l,part,tint(l))
                    else {
                    val half=min(r.height()/2,l.stroke*scale/2).coerceAtLeast(.5f);val bar=RectF(r.left,r.centerY()-half,r.right,r.centerY()+half)
                    val corner=if(l.progressStyle=="Square")0f else half
                    if(l.progressStyle=="Segments"){val gap=bar.width()*.018f;val step=bar.width()/12;for(i in 0..11){paint.alpha=if(part*12>i)l.opacity*255/100 else l.opacity*60/100;val a=bar.left+i*step;val segment=RectF(a,bar.top,a+step-gap,bar.bottom);c.drawRoundRect(segment,half*.4f,half*.4f,paint)}}
                    else {paint.alpha=l.opacity*60/100;c.drawRoundRect(bar,corner,corner,paint);paint.alpha=l.opacity*255/100;if(part>0)c.drawRoundRect(RectF(bar.left,bar.top,bar.left+bar.width()*part,bar.bottom),corner,corner,paint);if(l.progressStyle=="Dot"&&(musicFraction!=null||l.meter.isNotBlank()))c.drawCircle((bar.left+bar.width()*part).coerceIn(bar.left+half, max(bar.left+half,bar.right-half)),bar.centerY(),half*1.4f,paint)}
                }
                }
                "Analog clock"->if(l.option==WorldArt.FACE){
                    val zone=WorldArt.zone(p,l);val day=WorldArt.daytime(now.toInstant(),zone)
                    WorldArt.face(c,r,tint(l),day)
                    if(!nativeClock)ClockFaces.hands(c,r,l.option,WorldArt.hands(tint(l),day),now.toInstant().atZone(zone).toLocalTime())
                }else if(l.option in ClockFaces.faces){
                    ClockFaces.draw(c,r,l.option,tint(l),if(sample)GallerySamples.levels["Battery"] else AdvancedElements.fraction(ctx,"Battery",null),
                        WidgetFonts.detail(ctx,l,500),WidgetFonts.detail(ctx,l,700))
                    if(!nativeClock)ClockFaces.hands(c,r,l.option,tint(l),if(sample)java.time.LocalTime.of(10,8) else java.time.LocalTime.now())
                }else if(!nativeClock){
                    val time=if(sample)java.time.LocalTime.of(10,8) else java.time.LocalTime.now()
                    if(l.option=="Index")SignatureArt.index(ctx,c,r,tint(l),time)
                    else AdvancedElements.analog(c,r,tint(l),time)
                }
                "Calendar"->if(l.option in MonthArt.drawn)MonthArt.draw(c,r,l.option,tint(l),l.size*scale,l.align,WidgetFonts.detail(ctx,l),WidgetFonts.detail(ctx,l,500),WidgetFonts.detail(ctx,l,700),CalendarOptions.start(ctx))
                else if(l.option in MonthArt.lines)text(ctx,c,r,l,scale,MonthArt.line(l.option,CalendarOptions.start(ctx)))
                else if(l.option=="Dates")NocturneArt.month(c,r,tint(l),face(ctx,l),start=CalendarOptions.start(ctx))
                else if(l.option=="Week strip" || l.option=="Week dates")NocturneArt.week(c,r,tint(l),face(ctx,l),l.option=="Week strip",start=CalendarOptions.start(ctx))
                else if(l.option==NocturneArt.DATES)NocturneArt.week(c,r,tint(l),face(ctx,l),false,start=CalendarOptions.start(ctx),letters=false)
                else if(l.option==NocturneArt.EVEN)NocturneArt.week(c,r,tint(l),face(ctx,l),false,start=CalendarOptions.start(ctx),even=true)
                else if(l.option=="Week agenda")EditionArt.week(ctx,c,r,tint(l),sample,WidgetFonts.detail(ctx,l))
                else if(l.option==SignatureArt.DAYS)SignatureArt.days(c,r,tint(l),face(ctx,l),CalendarOptions.start(ctx))
                else if(l.option=="Paper" || l.option=="Sunday grid")SignatureArt.paper(c,r,tint(l),face(ctx,l),CalendarOptions.start(ctx),if(p.glassStyle==FlatArt.surface)face(ctx,l.copy(weight=700)) else null) else AdvancedElements.calendar(c,r,l,tint(l),face(ctx,l),CalendarOptions.start(ctx))
                "Countdown"->if(CountdownArt.supports(l.option)){
                    val name=p.layers.firstOrNull{it.kind=="Text"}
                    CountdownArt.draw(c,r,l.option,CountdownArt.words(l.value,l.countdownStart,name?.value.orEmpty(),sample=sample),tint(l),name?.let(::tint)?:tint(l),p.radius*scale,
                        (l.size/40f).coerceIn(.5f,1.5f),WidgetFonts.detail(ctx,l),WidgetFonts.detail(ctx,l,600),WidgetFonts.detail(ctx,l,700))
                }else if(l.option=="Deadline")EditionArt.deadline(c,r,l,tint(l),java.time.LocalDate.now(),
                    p.glassStyle==NocturneArt.surface,if(WidgetFonts.uses(l)){w->WidgetFonts.dm(ctx,w)} else null)
                    else text(ctx,c,r,l,scale,AdvancedElements.countdown(l.value))
                "Ring"->{
                    val bounds=RectF(r)
                    if(l.value=="Dial"){
                        BlackDetails.ticks(c,r,l)
                        val gap=min(r.width(),r.height())*.085f
                        bounds.inset(gap,gap)
                    }
                    if(l.value=="Precision" || l.value=="Gauge" || l.value=="Segments" || l.value=="Halo"){
                        val part=when{
                            l.option=="Habits"->p.habitProgress()
                            l.meter.toFloatOrNull()!=null->l.meter.toFloatOrNull()
                            sample && l.option in GallerySamples.levels->GallerySamples.levels.getValue(l.option)
                            else->AdvancedElements.fraction(ctx,l.option,musicFraction)
                        }
                        if(l.value=="Halo")LumenArt.halo(c,bounds,tint(l),part,face(ctx,l),l.showValue)
                        else if(l.value=="Segments")LumenArt.dial(c,bounds,tint(l),part,face(ctx,l),l.showValue)
                        else if(l.value=="Gauge")WidgetDetails.gauge(c,bounds,tint(l),part,face(ctx,l),l.showValue)
                        else SignatureArt.precision(c,bounds,tint(l),part,face(ctx,l),l.showValue)
                    }else AdvancedElements.ring(c,bounds,l,scale,tint(l),if(l.option=="Habits")p.habitProgress() else l.meter.toFloatOrNull()?:(if(sample)GallerySamples.levels[l.option] else null)?:AdvancedElements.fraction(ctx,l.option,musicFraction),face(ctx,l))
                }
                "World clock"->if(nativeClock){} else if(WorldArt.half(p,l)!=null){
                    val half=WorldArt.half(p,l)!!
                    WorldArt.time(c,r,now.toInstant(),UtilityElements.zone(l.option),half,HourStyle.is24(ctx),l.align,2*scale,
                        Paint(Paint.ANTI_ALIAS_FLAG).apply{color=tint(l);typeface=face(ctx,l);textSize=clockSize(ctx,l,r,scale,half)})
                }else text(ctx,c,r,l,scale,UtilityElements.time(l.option,now.toInstant(),HourStyle.is24(ctx)))
                "Agenda" -> if(AgendaArt.supports(l.value)){
                    val allowed=sample || TapTargets.calendarAllowed(ctx)
                    val events=if(sample)AgendaArt.sample() else UtilityElements.events(ctx)
                    AgendaArt.draw(c,r,l.value,DayPlan(events.orEmpty(),if(sample)java.time.LocalDate.now().atTime(10,6) else java.time.LocalDateTime.now(),HourStyle.is24(ctx)),
                        if(!allowed)"Your next event" to "Tap to allow calendar" else if(events==null)"Calendar unavailable" to "Tap to open it" else "Nothing coming up" to "This week is free",
                        tint(l),(l.size/14f).coerceIn(.6f,1.4f),WidgetFonts.detail(ctx,l),WidgetFonts.detail(ctx,l,600),WidgetFonts.detail(ctx,l,700))
                }else if(l.value in DashArt.pairs){
                    val allowed=sample || TapTargets.calendarAllowed(ctx)
                    val event=if(sample)DashArt.event("Coffee with Sam",java.time.LocalDate.now().atTime(10,30),false,HourStyle.is24(ctx)) else UtilityElements.next(ctx)
                    val lines=l.value==DashArt.LINES
                    DashArt.pair(c,r,l.value,if(lines)event?.title?:if(allowed)"Nothing coming up" else "Your next event" else event?.short?:if(allowed)"Free" else "Set up",
                        event?.full?:if(allowed)"This week" else "Tap to allow calendar",tint(l),l.size*scale,scale,WidgetFonts.detail(ctx,l),WidgetFonts.detail(ctx,l,600)){FlatArt.glyph(c,it,"Calendar",tint(l))}
                }else if(l.value=="Timeline" && l.option!="Next countdown"){
                    val rows=if(sample)sampleAgenda(ctx,"  ") else UtilityElements.agenda(ctx)
                    WidgetDetails.timeline(c,r,tint(l),l.size*scale,if(l.option=="Compact")rows.take(2) else rows,WidgetFonts.detail(ctx,l))
                }else if(sample){
                    if(l.option=="Next countdown")text(ctx,c,r,l,scale,"In 24m\nDesign review")
                    else UtilityElements.rows(c,r,l,scale,sampleAgenda(ctx,"   "),false,WidgetFonts.detail(ctx,l))
                }else if (l.option=="Next countdown") {
                    val event = UtilityElements.agenda(ctx,countdown=true).firstOrNull()
                    text(ctx,c,r,l,scale,event?.replaceFirst("  ","\n") ?: if (
                        ctx.checkSelfPermission(android.Manifest.permission.READ_CALENDAR)==0
                    ) "No timed events this week" else "Allow calendar access")
                } else {
                    val rows=UtilityElements.agenda(ctx)
                    UtilityElements.rows(c,r,l,scale,if(l.option=="Compact")rows.take(if(r.height()>65*scale)2 else 1) else rows,false,WidgetFonts.detail(ctx,l))
                }
                "Checklist"->if(ListArt.look(p,l)!=null)ListArt.draw(c,r,ListArt.look(p,l)!!,l.today().value,tint(l),(l.size/17f).coerceIn(.6f,1.4f),scale,
                    WidgetFonts.detail(ctx,l,if(l.weight>=500)500 else 400),WidgetFonts.detail(ctx,l,600),WidgetFonts.detail(ctx,l,700)) else UtilityElements.rows(c,r,l,scale,UtilityElements.tasks(l.today().value).ifEmpty{listOf("Add tasks")},true,face(ctx,l))
                "Photo collage"->if(MosaicArt.supports(l.option)){
                    val photos=if(sample)GallerySamples.album else l.photos.take(6).mapNotNull{localImage(ctx,it)}
                    if(photos.isEmpty())text(ctx,c,r,l.copy(align="Center"),scale,"Choose photos")
                    else MosaicArt.draw(c,r,l.option,photos.size,l.radius){i,box,corner->
                        // A tall photo keeps more of its upper part, where faces usually are.
                        image(c,box,l.copy(mask="Rounded",radius=corner.roundToInt(),cropY=if(l.cropY==0)30 else l.cropY),1f,photos[i])
                    }
                }else if(l.option=="Filmstrip"){
                    val photos=if(sample)List(3){GallerySamples.art(it)} else l.photos.take(6).mapNotNull{localImage(ctx,it)}
                    if(photos.isEmpty())text(ctx,c,r,l,scale,"Choose photos") else EditionArt.film(c,r,l,photos)
                }else if(sample){
                    repeat(4){i->
                        val x=r.left+i%2*r.width()/2
                        val y=r.top+i/2*r.height()/2
                        image(c,RectF(x+scale,y+scale,x+r.width()/2-scale,y+r.height()/2-scale),l,scale,GallerySamples.art(i))
                    }
                }else UtilityElements.collage(ctx,c,r,l,scale)
                "Screen time"->{
                    val use=if(!UsageArt.supports(l.option))null else if(sample)UsageArt.sample(java.time.LocalDate.now()) else if(UtilityElements.hasUsage(ctx))UsageArt.read(ctx) else null
                    if(use!=null)UsageArt.draw(c,r,l.option,use,p.layers.firstOrNull{it.kind=="Text"}?.value.orEmpty(),tint(l),WidgetFonts.detail(ctx,l,400),WidgetFonts.detail(ctx,l,600),WidgetFonts.detail(ctx,l,700))
                    else if(UsageArt.supports(l.option))text(ctx,c,r,l.copy(align="Center",size=18,weight=500),scale,UtilityElements.usage(ctx))
                    else text(ctx,c,r,l,scale,UtilityElements.usage(ctx))
                }
                "Network"->text(ctx,c,r,l,scale,UtilityElements.network(ctx))
                "Settings shortcut"->if(l.value in ControlArt.styles)ControlArt.draw(c,r,l.value,l.option,tint(l),l.size*scale,scale,8*scale,WidgetFonts.detail(ctx,l,if(l.weight>=600)l.weight else 500))
                else{
                    if(l.value=="Row" && r.width()>=126*scale){
                        val (tile,rest)=FlatArt.row(r,scale)
                        FlatArt.tile(c,tile,tint(l)){box,ink->shortcutIcon(c,RectF(box).apply{inset(-box.width()*.14f,-box.height()*.14f)},l.option,Paint(paint).apply{color=ink},scale)}
                        text(ctx,c,rest,l.copy(align="Left"),scale,l.option)
                    }else if(l.value in listOf("Pictogram","Row") && l.option in UtilityElements.shortcuts){
                        val iconOnly=r.height()<44*scale || r.width()<54*scale
                        val cut=if(iconOnly)r.bottom else r.top+.61f*r.height()
                        shortcutIcon(c,RectF(r.left,r.top,r.right,cut),l.option,paint,scale)
                        if(!iconOnly)text(ctx,c,RectF(r.left,cut,r.right,r.bottom),l.copy(size=min(l.size,12)),scale,l.option)
                    }else text(ctx,c,r,l,scale,l.option)
                }
                "System info"->if(l.value in DashArt.figures)DashArt.figure(c,r,l.value,l.option,DashArt.value(ctx,l.option,sample),
                    if(l.value==DashArt.FIGURE_ICON && l.option=="Battery")listOfNotNull(if(!sample && BatteryParts.charging(ctx))"Charging" else "Battery",DashArt.remaining(ctx,sample)?.replaceFirstChar{it.lowercase()}).joinToString(", ")
                    else DashArt.name(l.option),tint(l),l.size*scale,scale,WidgetFonts.detail(ctx,l),WidgetFonts.detail(ctx,l,if(l.weight<600)500 else 700))
                else if(l.value in DashArt.pairs)DashArt.pair(c,r,l.value,DashArt.value(ctx,l.option,sample),DashArt.status(ctx,sample),tint(l),l.size*scale,scale,
                    WidgetFonts.detail(ctx,l),WidgetFonts.detail(ctx,l,600)){FlatArt.glyph(c,it,if(!sample && BatteryParts.charging(ctx))"Bolt" else DashArt.glyph(l.option),tint(l))}
                else if(l.value in BatteryParts.extras || l.value in BatteryParts.gauges)BatteryParts.draw(ctx,c,r,l.value,tint(l),sample,l.align,WidgetFonts.detail(ctx,l),WidgetFonts.detail(ctx,l,500),WidgetFonts.detail(ctx,l,700),scale,l.option)
                else if(l.value==BatteryParts.PLAIN || l.value==BatteryParts.LEVEL || l.value==WeatherCharts.STAT){
                    val reading=BatteryParts.plain(ctx,l.option,sample)?:(if(sample)GallerySamples.readings[l.option] else null)?:AdvancedElements.system(ctx,l.option)
                    if(l.value==BatteryParts.PLAIN)text(ctx,c,r,l,scale,reading)
                    else if(l.value==BatteryParts.LEVEL)text(ctx,c,r,l,scale,(if(sample)"82%" else AdvancedElements.system(ctx,"Battery"))+" · "+reading)
                    else {
                        val split=r.top+r.height()*.46f
                        text(ctx,c,RectF(r.left,r.top,r.right,split),l.copy(opacity=66,weight=400),scale,BatteryParts.title(l.option))
                        text(ctx,c,RectF(r.left,split,r.right,r.bottom),l.copy(opacity=100,weight=500,size=(l.size*1.2f).toInt()),scale,reading)
                    }
                }else {
                    val bounds=if(l.value=="Metric")WidgetDetails.metric(c,r,tint(l),when(l.option){
                        "Battery temperature"->"Battery temp"
                        else->l.option
                    },WidgetFonts.detail(ctx,l))else r
                    text(ctx,c,bounds,l,scale,(if(sample)GallerySamples.readings[l.option] else null)?:AdvancedElements.system(ctx,l.option))
                }
                "Weather"->{
                    val age=if(sample || locationAsked || l.option=="Live capsule")null else Weather.age(ctx,l)
                    var noted=false
                    if(age!=null){
                        // Old readings stay visible but say so. The roomiest weather layer makes space for the note.
                        paint.alpha=paint.alpha*60/100
                        if(l.value in DashArt.pairs)noted=true
                        else if(l.id==ageLayer && l.value==WeatherCharts.BARE && l.option=="Temperature"){
                            // Sized layouts leave a gap under the large digits.
                            val y=r.centerY()+l.size*scale*.36f+8*scale
                            text(ctx,c,RectF(r.left,y-8*scale,r.right,y+8*scale),l.copy(size=11,weight=500,opacity=66),scale,age)
                            noted=true
                        }else if(l.id==ageLayer && r.height()>=34*scale){
                            val split=r.bottom-min(r.height()*.26f,15*scale)
                            text(ctx,c,RectF(r.left,split,r.right,r.bottom),l.copy(size=11,font=if(WidgetFonts.uses(l))l.font else "Sans",fontFile="",glow=0,outline=0,shadow=0),scale,age)
                            r.bottom=split
                            noted=true
                        }
                    }
                    val inline=age!=null && l.id==ageLayer && r.height()<34*scale && !noted && l.option!="Condition"
                    val l=if(age==null)l else l.copy(opacity=l.opacity*60/100)
                    val field=if(sample && sky!=null && l.option=="Condition")sky else if(sample)GallerySamples.weather(l.option,Units.current(ctx),HourStyle.is24(ctx)) else if (l.option=="Live capsule") capsuleText(ctx,p,l) else Weather.field(ctx,l)+if(inline)" · $age" else ""
                    val points=if((l.value=="Curve" || l.value=="Lumen hours" || l.value=="Nocturne hours") && l.option=="Hourly")Weather.curve(ctx,l,sample) else emptyList()
                    val setup=field=="Set location"
                    val sized=l.value in listOf(WeatherCharts.LETTERS,WeatherCharts.LINE) || l.value in WeatherCharts.charts
                    val outlook=if(sized)Weather.outlook(ctx,l,sample) else null
                    if(l.value in DashArt.pairs){
                        val sun=if(setup)null else Weather.outlook(ctx,l,sample)
                        val night=sun?.sky=="Clear" && Weather.daylight(ctx,l,sample).let{it.fraction==null && it.rise!="—"}
                        DashArt.pair(c,r,l.value,if(setup)"Set up" else sun?.let{"${it.degrees}°"}?:"—",
                            if(setup)"Weather" else age?:if(night)"Clear night" else if(sun?.sky=="Clear")"Sunny" else sun?.sky?:"Tap to refresh",
                            tint(l),l.size*scale,scale,WidgetFonts.detail(ctx,l),WidgetFonts.detail(ctx,l,600)){box->
                            LumenArt.icon(c,RectF(box).apply{inset(-box.width()*.12f,-box.height()*.12f)},tint(l),if(night)"Moon" else sun?.sky?:"Cloudy",6.2f)}
                    }else if(setup && locationAsked){
                        // One prompt per widget is enough. The other weather layers wait quietly.
                    }else if(setup && (l.value=="Lumen sky" || l.value in WeatherCharts.charts)){
                        // Pictures leave the prompt to a layer with words.
                    }else if(l.value in WeatherCharts.charts){
                        if(outlook!=null)WeatherCharts.draw(c,r,l.value,tint(l),outlook,WidgetFonts.detail(ctx,l),WidgetFonts.detail(ctx,l,500),scale)
                    }else if(l.value==WeatherCharts.STAT){
                        val split=r.top+r.height()*.46f
                        text(ctx,c,RectF(r.left,r.top,r.right,split),l.copy(opacity=if(age==null)66 else 40,weight=400),scale,l.option)
                        text(ctx,c,RectF(r.left,split,r.right,r.bottom),l.copy(opacity=if(age==null)100 else 60,weight=500,size=(l.size*1.2f).toInt()),scale,if(setup)"—" else field.removeSuffix(" RH").let{if(l.option=="Feels like")it.removeSuffix("F").removeSuffix("C") else it})
                    }else if((l.value!=WeatherCharts.BARE || l.option=="Temperature") && l.value in listOf(WeatherCharts.BARE,WeatherCharts.LETTERS,WeatherCharts.LINE))text(ctx,c,r,if(setup)l.copy(size=min(l.size,20),weight=500) else l,scale,WeatherCharts.reword(l,field,outlook))
                    else if(l.value=="Lumen sky" && l.option=="Condition"){
                        val night=field=="Clear" && Weather.daylight(ctx,l,sample).let{it.fraction==null && it.rise!="—"}
                        if(field in listOf("Clear","Cloudy","Rain","Snow","Fog","Drizzle","Thunderstorm"))LumenArt.icon(c,r,tint(l),if(night)"Moon" else field)
                        else text(ctx,c,r,l,scale,"—")
                    }else if(l.value=="Nocturne hours" && points.isNotEmpty())NocturneArt.hours(c,r,tint(l),points,face(ctx,l),scale)
                    else if(l.value=="Lumen hours" && points.isNotEmpty())LumenArt.hours(c,r,tint(l),points,face(ctx,l))
                    else if(l.value=="Sky" && l.option=="Condition"){
                        val night=sunlight?.let{it.fraction==null && it.rise!="—"}?:false
                        EditionArt.sky(c,r,field,night,tint(l),WidgetFonts.detail(ctx,l))
                    }else if(l.value=="Condition icon" && l.option=="Condition"){
                        text(ctx,c,WidgetDetails.condition(c,r,tint(l),field),l,scale,field)
                    }else if(l.value=="Metric" && l.option in listOf("Humidity","Wind")){
                        text(ctx,c,WidgetDetails.metric(c,r,tint(l),l.option,WidgetFonts.detail(ctx,l)),l,scale,field.removeSuffix(" RH"))
                    }else if(l.value=="Named" && l.option in listOf("Humidity","Wind"))
                        text(ctx,c,r,l,scale,if(field.any{it.isDigit()})l.option+" "+field.replace(" RH","") else field)
                    else if(points.size>=2)SignatureArt.curve(c,r,tint(l),points,WidgetFonts.detail(ctx,l))
                    else if(l.action==HomePanels.weather && l.option!="Temperature" && '\n' in field){
                        val lines=field.lines()
                        val columns=if(r.width()>r.height()*1.5f)2 else 1
                        val per=(lines.size+columns-1)/columns
                        lines.chunked(per).forEachIndexed{i,part->
                            val cell=RectF(r.left+i*r.width()/columns,r.top,r.left+(i+1)*r.width()/columns,r.bottom)
                            text(ctx,c,cell,l.copy(align="Center"),scale,part.joinToString("\n"))
                        }
                    }else if(l.value=="Forecast" && l.option=="Temperature"){
                        val split=r.top+r.height()*.68f
                        val ready=field!="Set location" && field!="—"
                        val headline=if(ready)l else l.copy(size=16)
                        text(ctx,c,RectF(r.left,r.top,r.right,split),headline,scale,field)
                        val sub=if(sample)sky?:"Clear" else if(ready)Weather.field(ctx,l.copy(option="Condition")) else if(field=="—")"Tap to refresh" else "In Properties"
                        text(ctx,c,RectF(r.left,split,r.right,r.bottom),l.copy(size=14,opacity=l.opacity*75/100),scale,sub)
                    }else text(ctx,c,r,l,scale,field)
                    if(setup && l.value!="Lumen sky" && l.value !in WeatherCharts.charts)locationAsked=true
                }
                "Slideshow"->{val b=if(sample)GallerySamples.art(2) else AdvancedElements.slide(ctx,l);if(b!=null)image(c,r,l,scale,b)else text(ctx,c,r,l,scale,"Add photos")}
                "Button"->{
                    c.drawRoundRect(r,l.radius*scale,l.radius*scale,Paint(paint).apply{alpha=l.opacity*40/100})
                    val label=l.value.ifBlank{l.action}
                    val disabled=nativeClock && l.action in PlayerTools.modes && !PlayerTools.available(ctrl,l.action)
                    text(ctx,c,r,if(disabled)l.copy(opacity=l.opacity/2) else l,scale,if(disabled)"$label —" else label)
                }
                "Switch"->{
                    val on=l.value=="On"
                    val height=min(r.height()*.76f,r.width()*.40f)
                    val track=RectF(r.left,r.centerY()-height/2,r.left+height*1.85f,r.centerY()+height/2)
                    c.drawRoundRect(track,height/2,height/2,Paint(paint).apply{alpha=l.opacity*(if(on)130 else 45)/100})
                    c.drawCircle(if(on)track.right-height/2 else track.left+height/2,track.centerY(),height*.36f,paint)
                    text(ctx,c,RectF(track.right+4*scale,r.top,r.right,r.bottom),l,scale,l.label)
                }
                "HA control"->{
                    val sized=l.shapeStyle in RoomArt.styles
                    val row=l.shapeStyle=="Row" && r.width()>=110*scale
                    if(l.shapeStyle!="Row" && !sized)c.drawRoundRect(r,l.radius*scale,l.radius*scale,Paint(Paint.ANTI_ALIAS_FLAG).apply{color=tint(l);alpha=l.opacity*35/100})
                    val status=if(!sample)HomeAssistant.status(ctx,l) else when(l.option){
                        "Temperature"->Units.current(ctx).degrees(21.7)
                        "Humidity"->"48%"
                        "Brightness"->if(sized || l.shapeStyle in listOf("Room tile","Row"))"On · 65%" else "65%"
                        "Activate scene"->if(sized)l.option else "Evening"
                        else->"On"
                    }
                    if(sized)RoomArt.draw(c,r,l.shapeStyle,l.label,l.option,status,tint(l),l.size*scale,scale,WidgetFonts.detail(ctx,l,400),WidgetFonts.detail(ctx,l,if(l.weight>=600)l.weight else 500),WidgetFonts.detail(ctx,l,700))
                    else if(row){
                        val (tile,rest)=FlatArt.row(r,scale)
                        FlatArt.tile(c,tile,tint(l),EditionArt.active(status)){box,ink->FlatArt.glyph(c,box,EditionArt.roomIcon(l.option),ink)}
                        val line=min(rest.height()/2,19*scale)
                        text(ctx,c,RectF(rest.left,rest.centerY()-line,rest.right,rest.centerY()+line*.08f),l.copy(align="Left"),scale,l.label)
                        text(ctx,c,RectF(rest.left,rest.centerY()+line*.02f,rest.right,rest.centerY()+line),
                            l.copy(align="Left",size=(l.size-3).coerceAtLeast(12),weight=400,opacity=l.opacity*66/100),scale,status)
                    }else if(l.shapeStyle in listOf("Room tile","Row"))EditionArt.room(c,r,l,status,tint(l),WidgetFonts.detail(ctx,l))
                    else if(r.height()<34*scale)text(ctx,c,r,l,scale,l.label+" · "+status)
                    else{
                        val mid=r.centerY()
                        text(ctx,c,RectF(r.left+3*scale,r.top,r.right-3*scale,mid),l.copy(bold=true),scale,l.label)
                        text(ctx,c,RectF(r.left+3*scale,mid,r.right-3*scale,r.bottom),l.copy(size=(l.size-2).coerceAtLeast(10)),scale,status)
                    }
                }
                "Clock"->if(!nativeClock)text(ctx,c,r,l,scale,when(l.option){
                    "Matrix","Segments"->java.text.SimpleDateFormat(if(HourStyle.is24(ctx))"HH:mm" else "h:mm",java.util.Locale.getDefault()).format(now)
                    "Hours"->java.text.SimpleDateFormat(if(HourStyle.is24(ctx))"HH" else "h",java.util.Locale.getDefault()).format(now)
                    TwoTone.CLOCK->java.text.SimpleDateFormat(TwoTone.pattern(HourStyle.is24(ctx)),java.util.Locale.getDefault()).format(now)
                    "Minutes"->java.text.SimpleDateFormat("mm",java.util.Locale.getDefault()).format(now)
                    else->android.text.format.DateFormat.format(if(android.text.format.DateFormat.is24HourFormat(ctx))"HH:mm" else "h:mm",now).toString()
                })
                "Date"->if(!nativeClock || WidgetFonts.drawnDate(l))text(ctx,c,r,l,scale,java.text.SimpleDateFormat(WidgetDetails.datePattern(l.option),java.util.Locale.getDefault()).format(now))
                "Battery"->if(l.value in BatteryParts.charts)BatteryParts.draw(ctx,c,r,l.value,tint(l),sample,l.align,WidgetFonts.detail(ctx,l),WidgetFonts.detail(ctx,l,500),WidgetFonts.detail(ctx,l,700),scale) else {
                    val manager=ctx.getSystemService(BatteryManager::class.java)
                    val n=if(sample)82 else manager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?:-1
                    val label=if(n in 0..100)"$n%" else "—"
                    if(l.option!="Charging bar")text(ctx,c,r,l,scale,label)
                    else {
                        val charging=!sample && manager?.isCharging==true
                        text(ctx,c,RectF(r.left,r.top,r.right,r.top+r.height()*.66f),l,scale,if(charging)"ϟ $label" else label)
                        val track=RectF(r.left,r.top+r.height()*.73f,r.right,r.top+r.height()*.84f)
                        val radius=track.height()/2
                        c.drawRoundRect(track,radius,radius,Paint(paint).apply{alpha=62})
                        track.right=track.left+track.width()*n.coerceIn(0,100)/100f
                        if(charging && animationMs>0)paint.alpha=(180+70*kotlin.math.sin(animationMs/260.0)).toInt()
                        c.drawRoundRect(track,radius,radius,paint)
                    }
                }
                "Track title"->{
                    val title=if(sample)"Still Water" else meta?.getString(MediaMetadata.METADATA_KEY_TITLE)?:meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)?:"Nothing playing"
                    text(ctx,c,r,l,scale,if(l.value==PlayerParts.WRAP)PlayerParts.wrap(title,face(ctx,l),l.size*scale,r.width()-4*scale) else title)
                }
                "Artist"->text(ctx,c,r,l,scale,if(sample)"North Shore" else meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)?:meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)?:meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)?:if(l.option=="Record")"—" else "Artist")
                "Previous","Play / pause","Next"->{
                    val l=if(PlaybackStyle.supports(l.kind,state?.actions?:0L))l else l.copy(opacity=l.opacity*38/100)
                    if(l.kind=="Play / pause" && l.value=="Lumen")LumenArt.play(c,r,tint(l),playing)
                    else if(l.kind=="Play / pause" && l.option==PlayerParts.BUTTON)PlayerParts.button(c,r,tint(l),playing)
                    else if(l.option=="Transport")BlackDetails.transport(c,r,l,playing,tint(l))
                    else if(l.option=="Plain"){
                        val side=min(min(r.width(),r.height())*.8f,(if(l.kind=="Play / pause")30 else 22)*scale)/2
                        FlatArt.glyph(c,RectF(r.centerX()-side,r.centerY()-side,r.centerX()+side,r.centerY()+side),
                            if(l.kind=="Play / pause" && playing)"Pause" else if(l.kind=="Play / pause")"Play" else l.kind,tint(l))
                    }
                    else text(ctx,c,r,l,scale,when(l.kind){"Previous"->"|◀";"Next"->"▶|";else->if(playing)"Ⅱ" else "▶"})
                }
                "Text"->if(TextArt.supports(l.option)){
                    val small=TextArt.under(p,l)
                    // Type stays as large as fits. Changing its size in the editor scales it from there.
                    TextArt.draw(c,r,l.option,l.value,small?.value.orEmpty(),TextArt.Style(face(ctx,l),tint(l),l.size/30f),small?.let{TextArt.Style(face(ctx,it),tint(it),it.size/15f)})
                }else if(l.option in listOf("Arc","Circle")){
                    paint.typeface=face(ctx,l);paint.textSize=l.size*scale;paint.letterSpacing=l.tracking/100f
                    Contour.lettering(c,r,l,paint)
                }else text(ctx,c,r,l,scale,l.value,overflow)
                else->text(ctx,c,r,l,scale,l.value,overflow)
            };c.restore()
        }
        if(!nativeClock && p.kit.home.live && animationMs>0){
            val charging=sample || ctx.getSystemService(BatteryManager::class.java)?.isCharging==true
            LiveMotion.draw(c,p,w,h,(animationMs%LiveMotion.period).toFloat()/LiveMotion.period,charging,playing,art,false)
        }
        if(p.layout.alpha<100)c.restore()
        return bitmap
    }
    fun views(ctx:Context,id:Int,p:Preset,wdp:Int,hdp:Int,previewOnly:Boolean=false):RemoteViews {
        val p=BlackStyle.display(Expressions.resolve(ctx,p),ctx)
        val density=ctx.resources.displayMetrics.density;val scale=min(density,480f/max(wdp,hdp));val w=(wdp*scale).roundToInt().coerceAtLeast(1);val h=(hdp*scale).roundToInt().coerceAtLeast(1)
        val music=runCatching{PlayerParts.loop(ctx,p,wdp*density,hdp*density,density)}
            .onFailure{StudioDiagnostics.record(ctx,"Music motion unavailable",it)}.getOrNull()
        val frames=if(music!=null)emptyList() else runCatching{LiveMotion.loop(ctx,p,w,h,scale)}
            .onFailure{StudioDiagnostics.record(ctx,"Motion unavailable",it)}.getOrDefault(emptyList())
        val v=RemoteViews(ctx.packageName,if(music!=null)R.layout.music_widget else if(frames.isEmpty())R.layout.custom_widget else R.layout.live_widget)
        // A still picture can be sharper than an animation, which sends many frames at once.
        val sharp=if(music!=null)min(density,640f/max(wdp,hdp)) else if(frames.isEmpty())min(density,800f/max(wdp,hdp)) else scale
        v.setImageViewBitmap(R.id.custom_bitmap,render(ctx,p,(wdp*sharp).roundToInt().coerceAtLeast(1),(hdp*sharp).roundToInt().coerceAtLeast(1),sharp,true,moving=music!=null))
        v.setContentDescription(R.id.custom_bitmap,runCatching{WidgetSpeech.describe(ctx,p)}.getOrDefault("MonoGlass widget"))
        if(music!=null)PlayerParts.show(ctx,v,music,wdp*density,hdp*density)
        if(frames.isNotEmpty()){
            v.removeAllViews(R.id.live_loop)
            frames.forEach{v.addView(R.id.live_loop,it)}
        }
        val edit=Intent(ctx,WidgetEditorActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID,id).putExtra("editing",true).setData(Uri.parse("monoglass://edit/$id"))
        val editPending=PendingIntent.getActivity(ctx,id,edit,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        v.setOnClickPendingIntent(R.id.custom_root,TapTargets.main(p)?.takeIf{!previewOnly}?.let{TapTargets.pending(ctx,id,it,p.kit.player)}?:editPending)
        v.removeAllViews(R.id.custom_layers)
        val wp=wdp*density;val hp=hdp*density
        // Buttons and other chosen actions go on top, so an automatic target never covers one.
        p.layers.filterNot{it.hidden}.sortedBy{if(TapTargets.automatic(p,it)==null)1 else 0}.forEach{l->
            val r=hitBounds(p,l,wp,hp,density);val clock=l.kind in listOf("Clock","Date","World clock") && !WidgetFonts.drawnDate(l);val analog=l.kind=="Analog clock"
            if(previewOnly && !clock && !analog)return@forEach
            val child=RemoteViews(ctx.packageName,when{
                l.kind=="Clock" && l.option=="Matrix"->R.layout.clock_matrix
                l.kind=="Clock" && l.option=="Segments"->R.layout.clock_segments
                clock->WidgetFonts.clockLayout(l);analog && l.option=="Index"->R.layout.index_analog;analog && (l.option in ClockFaces.faces || l.option==WorldArt.FACE)->ClockFaces.layout(l.option);analog->R.layout.custom_analog;else->R.layout.custom_hit})
            val bounds=when{clock->R.id.clock_bounds;analog->R.id.analog_bounds;else->R.id.layer_bounds};val target=when{clock->R.id.layer_clock;analog->R.id.layer_analog;else->R.id.layer_hit}
            // Drawn text keeps 2 dp clear of its box, so clocks need the same to line up with it.
            val gap=if(clock)2*density else 0f
            child.setViewPadding(bounds,(r.left+gap).roundToInt(),r.top.roundToInt(),(wp-r.right+gap).roundToInt().coerceAtLeast(0),(hp-r.bottom).roundToInt().coerceAtLeast(0))
            val look=ListArt.look(p,l)
            if(look!=null){
                // Each design puts its tasks where it likes, so every one brings its own target.
                ListArt.spots(look,l.today().value,r.width(),r.height(),density).forEach{spot->
                    val hit=RemoteViews(ctx.packageName,R.layout.custom_hit)
                    val b=spot.box
                    hit.setViewPadding(R.id.layer_bounds,(r.left+b.left).roundToInt().coerceAtLeast(0),(r.top+b.top).roundToInt().coerceAtLeast(0),
                        (wp-r.left-b.right).roundToInt().coerceAtLeast(0),(hp-r.top-b.bottom).roundToInt().coerceAtLeast(0))
                    hit.setContentDescription(R.id.layer_hit,(if(spot.task.done)"Completed, " else "Open, ")+spot.task.label)
                    hit.setOnClickPendingIntent(R.id.layer_hit,WidgetActions.pending(ctx,id,"task:"+l.id+":"+spot.task.index+":"+spot.task.label.hashCode()))
                    v.addView(R.id.custom_layers,hit)
                }
                return@forEach
            }
            if(l.kind=="Checklist"){
                val rows=UtilityElements.tasks(l.today().value)
                val hits=RemoteViews(ctx.packageName,R.layout.task_rows)
                hits.setViewPadding(R.id.task_bounds,r.left.roundToInt(),r.top.roundToInt(),
                    (wp-r.right).roundToInt().coerceAtLeast(0),(hp-r.bottom).roundToInt().coerceAtLeast(0))
                val targets=intArrayOf(R.id.task_0,R.id.task_1,R.id.task_2,R.id.task_3,R.id.task_4,R.id.task_5,R.id.task_6,R.id.task_7)
                targets.forEachIndexed{index,view->
                    val row=rows.getOrNull(index)
                    hits.setViewVisibility(view,if(row==null)android.view.View.GONE else android.view.View.VISIBLE)
                    if(row!=null){
                        val label=UtilityElements.taskLabel(row)
                        hits.setContentDescription(view,(if(UtilityElements.checked(row))"Completed, " else "Open, ")+label)
                        hits.setOnClickPendingIntent(view,WidgetActions.pending(ctx,id,"task:"+l.id+":"+index+":"+label.hashCode()))
                    }
                }
                if(rows.isNotEmpty())v.addView(R.id.custom_layers,hits)
                return@forEach
            }
            if(clock){
                child.setTextColor(target,tint(l.copy(opacity=l.opacity*p.layout.alpha/100)));val chars=if(l.kind=="Date")when(l.option){"Weekday"->10f;"Month"->9f;"Month day"->7f;"Day"->2f;else->12f} else if(l.option in listOf("Hours","Minutes"))2f else if(l.kind=="World clock" && !HourStyle.is24(ctx))6.6f else 5f
                if(l.kind=="Clock" && l.option in listOf("Hours","Minutes","Matrix","Segments")){
                    child.setCharSequence(target,"setFormat12Hour",when(l.option){"Hours"->"h";"Minutes"->"mm";else->"h:mm"})
                    child.setCharSequence(target,"setFormat24Hour",when(l.option){"Hours"->"HH";"Minutes"->"mm";else->"HH:mm"})
                }
                if(l.kind=="Clock" && l.option==TwoTone.CLOCK){
                    val ink=tint(l.copy(opacity=l.opacity*p.layout.alpha/100))
                    child.setCharSequence(target,"setFormat12Hour",TwoTone.format(false,ink,l))
                    child.setCharSequence(target,"setFormat24Hour",TwoTone.format(true,ink,l))
                }
                // Same units as the drawn text, so a larger system font does not make clocks outgrow the design.
                val pixels=if(l.kind=="Date")minOf(l.size*density,r.height()*.76f,r.width()/(chars*.62f)) else clockSize(ctx,l,r,density,WorldArt.half(p,l))
                child.setTextViewTextSize(target,TypedValue.COMPLEX_UNIT_PX,pixels.coerceAtLeast(1f))
                child.setInt(target,"setGravity",Gravity.CENTER_VERTICAL or when(l.align){"Left"->Gravity.LEFT;"Right"->Gravity.RIGHT;else->Gravity.CENTER_HORIZONTAL})
                if(l.kind=="World clock"){child.setString(target,"setTimeZone",UtilityElements.zone(l.option).id);child.setCharSequence(target,"setFormat12Hour",WorldArt.pattern(WorldArt.half(p,l)));child.setCharSequence(target,"setFormat24Hour","HH:mm")}
                if(l.kind=="Date"){
                    val pattern=WidgetDetails.datePattern(l.option)
                    child.setCharSequence(target,"setFormat12Hour",pattern)
                    child.setCharSequence(target,"setFormat24Hour",pattern)
                }
            }
            if(analog&&android.os.Build.VERSION.SDK_INT>=31){
                if(l.option==WorldArt.FACE)child.setString(target,"setTimeZone",WorldArt.zone(p,l).id)
                val color=android.content.res.ColorStateList.valueOf(tint(l.copy(opacity=l.opacity*p.layout.alpha/100)).let{if(l.option==WorldArt.FACE)WorldArt.hands(it,WorldArt.daytime(java.time.Instant.now(),WorldArt.zone(p,l))) else it});child.setColorStateList(target,"setDialTintList",color);child.setColorStateList(target,"setHourHandTintList",color);child.setColorStateList(target,"setMinuteHandTintList",color)}
            val automatic=if(previewOnly)null else TapTargets.automatic(p,l)
            val pending=if(previewOnly)null else if(l.kind=="Switch")WidgetActions.pending(ctx,id,"switch:"+l.id) else when(l.action){
                in PlayerTools.timers->PlayerTools.timerAction(ctx,id,l)
                in PlayerTools.modes->WidgetActions.pending(ctx,id,"mode:"+p.id+":"+l.id+":"+l.action)
                "Back 10s"->WidgetActions.pending(ctx,id,"seekBack")
                "Forward 10s"->WidgetActions.pending(ctx,id,"seekForward")
                HomePanels.stats,HomePanels.events,HomePanels.weather,HomePanels.art->WidgetActions.pending(ctx,id,"panel:"+p.id+":"+l.action)
                "Toggle details"->WidgetActions.pending(ctx,id,"details:"+p.id)
                "Refresh"->if(l.kind=="Weather" && Weather.invalidLocation(Preset(type="Custom",layers=listOf(l))))editPending else WidgetActions.pending(ctx,id,"weather")
                "Home Assistant"->HomeAssistant.pending(ctx,id,l.id)
                "Open settings"->if(TapTargets.needsCalendar(l) && !TapTargets.calendarAllowed(ctx))editPending else UtilityElements.shortcut(ctx,if(l.kind=="Agenda" && l.option !in UtilityElements.shortcuts)"Calendar" else l.option)?.let{PendingIntent.getActivity(ctx,(id.toString()+l.id).hashCode(),it,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)}
                "Edit widget"->editPending
                "Previous"->WidgetActions.pending(ctx,id,"previous")
                "Next"->WidgetActions.pending(ctx,id,"next")
                "Play / pause"->WidgetActions.pending(ctx,id,"toggle")
                "Open app"->ctx.packageManager.getLaunchIntentForPackage(l.app)?.let{PendingIntent.getActivity(ctx,(id.toString()+l.id).hashCode(),it,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)}
                "Open URL"->runCatching{val uri=Uri.parse(l.url);if(uri.scheme !in listOf("https","http"))null else PendingIntent.getActivity(ctx,(id.toString()+l.id).hashCode(),Intent(Intent.ACTION_VIEW,uri),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)}.getOrNull()
                else->null
            }?:automatic?.let{
                if(TapTargets.needsCalendar(l) && !TapTargets.calendarAllowed(ctx))editPending else TapTargets.pending(ctx,id,it,p.kit.player)?:editPending
            }
            if(pending!=null){
                child.setOnClickPendingIntent(target,pending)
                if(!clock&&!analog)child.setContentDescription(target,when(l.kind){
                    "System info"->if(l.action==HomePanels.stats)l.option+" · Show next statistic" else l.label
                    "Switch"->l.label+", "+l.value
                    "Analog clock"->(if(l.option==WorldArt.FACE)WorldArt.city(p,l)?.let(WorldCities::name) else null)?:l.label
                    "Button"->l.value.ifBlank{l.action}
                    "App shortcut"->"Open "+AppPicks.name(ctx,l)
                    else->l.label+" · "+(automatic?.let{"Open $it"}?:l.action)
                })
            }
            if(clock||analog||pending!=null)v.addView(R.id.custom_layers,child)
        }
        return v
    }
}
