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
    val photo:String="", val app:String="", val action:String="None", val url:String="", val group:String="", val fontFile:String="", val iconFile:String="", val option:String="", val accent:Boolean=false, val photos:List<String> = emptyList(), val interval:Int=15, val latitude:String="", val longitude:String="", val stroke:Int=6, val showValue:Boolean=true, val rotation:Int=0, val shadow:Int=0, val progressStyle:String="Rounded"
) {
    fun fitted():CanvasLayer { val w=width.coerceIn(.06f,1f);val h=height.coerceIn(.06f,1f);return copy(width=w,height=h,x=x.coerceIn(0f,1f-w),y=y.coerceIn(0f,1f-h)) }
    fun json()=JSONObject().apply {
        put("id",id);put("kind",kind);put("label",label);put("x",x.toDouble());put("y",y.toDouble());put("width",width.toDouble());put("height",height.toDouble());put("value",value);put("color",color);put("opacity",opacity);put("size",size);put("radius",radius);put("align",align);put("font",font);put("bold",bold);put("locked",locked);put("hidden",hidden);put("photo",photo);put("app",app);put("action",action);put("url",url);put("group",group);put("fontFile",fontFile);put("iconFile",iconFile);put("option",option);put("accent",accent);put("photos",org.json.JSONArray(photos));put("interval",interval);put("latitude",latitude);put("longitude",longitude);put("stroke",stroke);put("showValue",showValue);put("rotation",rotation);put("shadow",shadow);put("progressStyle",progressStyle)
    }
    companion object {
        val kinds=listOf("Text","Shape","Photo","Clock","Date","Battery","Track title","Artist","Album art","Progress","Previous","Play / pause","Next","App shortcut","Icon","Analog clock","Calendar","Countdown","Ring","System info","Weather","Slideshow","HA control")
        val actions=listOf("None","Edit widget","Open app","Open URL","Previous","Play / pause","Next","Refresh","Home Assistant")
        fun create(kind:String)=CanvasLayer(kind=kind,label=kind,value=when(kind){"Text"->"Your text";"Countdown"->java.time.LocalDate.now().plusDays(7).toString();"HA control"->"light.example";else->""},width=if(kind in listOf("Previous","Next","Play / pause","Album art","App shortcut","Icon","Analog clock","Ring")) .35f else .8f,height=when(kind){"Calendar"->.8f;"Photo","Shape","Album art","App shortcut","Icon","Analog clock","Ring","Slideshow"->.45f;else->.20f},color=if(kind=="Shape")"#353539" else "#FFFFFF",action=when(kind){"Previous","Next","Play / pause"->kind;"App shortcut"->"Open app";"HA control"->"Home Assistant";"Weather","Slideshow"->"Refresh";else->"None"},option=when(kind){"Ring"->"Battery";"System info"->"RAM used";"Weather"->"Temperature";"HA control"->"Toggle light";else->""})
        fun parse(j:JSONObject):CanvasLayer {
            fun f(key:String,default:Double)=j.optDouble(key,default).let{if(it.isFinite())it.toFloat()else default.toFloat()}
            return CanvasLayer(id=j.optString("id",UUID.randomUUID().toString()),kind=j.optString("kind").takeIf{it in kinds}?:"Text",label=j.optString("label","Layer").take(80),x=f("x",.1),y=f("y",.1),width=f("width",.55),height=f("height",.2),value=j.optString("value","").take(250),color=j.optString("color","#FFFFFF").takeIf{it.matches(Regex("#[0-9a-fA-F]{6}"))}?:"#FFFFFF",opacity=j.optInt("opacity",100).coerceIn(0,100),size=j.optInt("size",24).coerceIn(8,100),radius=j.optInt("radius",10).coerceIn(0,50),align=j.optString("align","Center").takeIf{it in listOf("Left","Center","Right")}?:"Center",font=j.optString("font","Sans").takeIf{it in listOf("Sans","Serif","Mono","Condensed")}?:"Sans",bold=j.optBoolean("bold"),locked=j.optBoolean("locked"),hidden=j.optBoolean("hidden"),photo=j.optString("photo").takeIf{it.matches(Regex("[a-f0-9-]+\\.jpg"))}?:"",app=j.optString("app").take(200),action=j.optString("action").takeIf{it in actions}?:"None",url=j.optString("url").take(1000),group=j.optString("group").take(80),fontFile=j.optString("fontFile").takeIf{it.matches(Regex("[a-f0-9-]+\\.font"))}?:"",iconFile=j.optString("iconFile").takeIf{it.matches(Regex("[a-f0-9-]+\\.png"))}?:"",option=j.optString("option").take(80),accent=j.optBoolean("accent"),photos=j.optJSONArray("photos")?.let{a->(0 until minOf(a.length(),20)).map{a.optString(it)}.filter{it.matches(Regex("[a-f0-9-]+\\.jpg"))}}?:emptyList(),interval=j.optInt("interval",15).coerceIn(15,120),latitude=j.optString("latitude").take(24),longitude=j.optString("longitude").take(24),stroke=j.optInt("stroke",6).coerceIn(1,30),showValue=j.optBoolean("showValue",true),rotation=j.optInt("rotation",0).coerceIn(-180,180),shadow=j.optInt("shadow",0).coerceIn(0,24),progressStyle=j.optString("progressStyle","Rounded").takeIf{it in listOf("Rounded","Square","Segments","Dot")}?:"Rounded").fitted()
        }
    }
}

object CanvasArt {
    private val images=object:android.util.LruCache<String,Bitmap>(12*1024*1024){override fun sizeOf(key:String,value:Bitmap)=value.byteCount}
    private val faces=android.util.LruCache<String,Typeface>(16)
    fun localImage(ctx:Context,name:String):Bitmap? {if(name.isBlank())return null;val f=File(ctx.filesDir,name);val key=f.path+":"+f.lastModified();return images.get(key)?:BitmapFactory.decodeFile(f.path)?.also{images.put(key,it)}}
    private fun native(l:CanvasLayer)=l.kind in listOf("Clock","Date","Analog clock")
    fun rect(l:CanvasLayer,w:Float,h:Float)=RectF(l.x*w,l.y*h,(l.x+l.width)*w,(l.y+l.height)*h)
    private fun tint(l:CanvasLayer):Int {val c=Color.parseColor(l.color);return Color.argb(l.opacity*255/100,Color.red(c),Color.green(c),Color.blue(c))}
    private fun face(ctx:Context,l:CanvasLayer):Typeface { val imported=if(l.fontFile.isNotEmpty())runCatching{faces.get(l.fontFile)?:Typeface.createFromFile(File(ctx.filesDir,l.fontFile)).also{faces.put(l.fontFile,it)}}.getOrNull()else null; if(imported!=null)return Typeface.create(imported,if(l.bold)Typeface.BOLD else Typeface.NORMAL);return Typeface.create(when(l.font){"Serif"->"serif";"Mono"->"monospace";"Condensed"->"sans-serif-condensed";else->"sans-serif"},if(l.bold)Typeface.BOLD else Typeface.NORMAL) }
    private fun text(ctx:Context,c:Canvas,r:RectF,l:CanvasLayer,scale:Float,s:String) {
        val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=tint(l);typeface=face(ctx,l);textSize=l.size*scale;textAlign=when(l.align){"Left"->Paint.Align.LEFT;"Right"->Paint.Align.RIGHT;else->Paint.Align.CENTER}}
        val x=when(l.align){"Left"->r.left+2*scale;"Right"->r.right-2*scale;else->r.centerX()}
        val fm=paint.fontMetrics;val baseline=r.centerY()-(fm.ascent+fm.descent)/2
        val text=android.text.TextUtils.ellipsize(s,android.text.TextPaint(paint),(r.width()-4*scale).coerceAtLeast(1f),android.text.TextUtils.TruncateAt.END).toString()
        c.drawText(text,x,baseline,paint)
    }
    private fun image(c:Canvas,r:RectF,l:CanvasLayer,scale:Float,b:Bitmap) {
        val p=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply{alpha=l.opacity*255/100}
        val z=max(r.width()/b.width,r.height()/b.height);val dw=b.width*z;val dh=b.height*z
        val path=Path().apply{addRoundRect(r,l.radius*scale,l.radius*scale,Path.Direction.CW)}
        c.save();c.clipPath(path);c.drawBitmap(b,null,RectF(r.centerX()-dw/2,r.centerY()-dh/2,r.centerX()+dw/2,r.centerY()+dh/2),p);c.restore()
    }
    fun render(ctx:Context,p:Preset,w:Int,h:Int,scale:Float,nativeClock:Boolean=false):Bitmap {
        val bitmap=GlassArt.background(w,h,scale,p);val c=Canvas(bitmap)
        val ctrl=if(p.layers.any{!it.hidden&&(it.accent||it.kind in listOf("Track title","Artist","Album art","Progress","Play / pause")||(it.kind=="Ring"&&it.option=="Music"))})Music.controller(ctx)else null
        val meta=ctrl?.metadata;val duration=meta?.getLong(MediaMetadata.METADATA_KEY_DURATION)?:0L
        val now=java.util.Date();val art=Music.art(ctrl);val accent=if(p.layers.any{it.accent})AdvancedElements.artworkColor(art)else null;val musicFraction=if(duration>0)(Music.position(ctrl,duration).toFloat()/duration).coerceIn(0f,1f)else null
        p.layers.filterNot{it.hidden}.forEach{layer->
            val l=if(layer.accent&&accent!=null)layer.copy(color=accent)else layer
            val r=rect(l,w.toFloat(),h.toFloat());val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=tint(l)}
            c.save()
            if(!native(l)&&l.rotation!=0)c.rotate(l.rotation.toFloat(),r.centerX(),r.centerY())
            if(l.kind=="Shape"&&l.shadow>0){val shadow=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=Color.argb(l.opacity*130/100,0,0,0);maskFilter=BlurMaskFilter((l.shadow*scale).coerceAtLeast(.5f),BlurMaskFilter.Blur.NORMAL)};val bounds=RectF(r).apply{offset(0f,l.shadow*scale*.3f)};c.drawRoundRect(bounds,l.radius*scale,l.radius*scale,shadow)}
            c.clipRect(r)
            when(l.kind) {
                "Shape"->c.drawRoundRect(r,l.radius*scale,l.radius*scale,paint)
                "Photo"->{val b=if(l.photo.isNotEmpty())localImage(ctx,l.photo)else null;if(b!=null)image(c,r,l,scale,b)else text(ctx,c,r,l,scale,"Photo")}
                "Album art"->{val b=art;if(b!=null)image(c,r,l,scale,b)else text(ctx,c,r,l,scale,"♫")}
                "Icon","App shortcut"->{val b=if(l.iconFile.isNotBlank())localImage(ctx,l.iconFile)else if(l.kind=="App shortcut")runCatching{GlassArt.icon(ctx.packageManager.getApplicationIcon(l.app),p.monochrome)}.getOrNull()else null;if(b!=null){val side=min(r.width(),r.height());image(c,RectF(r.centerX()-side/2,r.centerY()-side/2,r.centerX()+side/2,r.centerY()+side/2),l,scale,b)}else text(ctx,c,r,l,scale,if(l.kind=="Icon")"Icon" else "App")}
                "Progress"->{val part=musicFraction?:0f;val half=min(r.height()/2,l.stroke*scale/2).coerceAtLeast(.5f);val bar=RectF(r.left,r.centerY()-half,r.right,r.centerY()+half)
                    val corner=if(l.progressStyle=="Square")0f else half
                    if(l.progressStyle=="Segments"){val gap=bar.width()*.018f;val step=bar.width()/12;for(i in 0..11){paint.alpha=if(part*12>i)l.opacity*255/100 else l.opacity*60/100;val a=bar.left+i*step;val segment=RectF(a,bar.top,a+step-gap,bar.bottom);c.drawRoundRect(segment,half*.4f,half*.4f,paint)}}
                    else {paint.alpha=l.opacity*60/100;c.drawRoundRect(bar,corner,corner,paint);paint.alpha=l.opacity*255/100;if(part>0)c.drawRoundRect(RectF(bar.left,bar.top,bar.left+bar.width()*part,bar.bottom),corner,corner,paint);if(l.progressStyle=="Dot"&&musicFraction!=null)c.drawCircle((bar.left+bar.width()*part).coerceIn(bar.left+half, max(bar.left+half,bar.right-half)),bar.centerY(),half*1.4f,paint)}
                }
                "Analog clock"->if(!nativeClock)AdvancedElements.analog(c,r,tint(l))
                "Calendar"->AdvancedElements.calendar(c,r,l,tint(l),face(ctx,l))
                "Countdown"->text(ctx,c,r,l,scale,AdvancedElements.countdown(l.value))
                "Ring"->AdvancedElements.ring(c,r,l,scale,tint(l),AdvancedElements.fraction(ctx,l.option,musicFraction),face(ctx,l))
                "System info"->text(ctx,c,r,l,scale,AdvancedElements.system(ctx,l.option))
                "Weather"->text(ctx,c,r,l,scale,Weather.field(ctx,l))
                "Slideshow"->{val b=AdvancedElements.slide(ctx,l);if(b!=null)image(c,r,l,scale,b)else text(ctx,c,r,l,scale,"Add photos")}
                "HA control"->{c.drawRoundRect(r,l.radius*scale,l.radius*scale,Paint(Paint.ANTI_ALIAS_FLAG).apply{color=tint(l);alpha=l.opacity*35/100});text(ctx,c,r,l,scale,l.label)}
                "Clock"->if(!nativeClock)text(ctx,c,r,l,scale,android.text.format.DateFormat.getTimeFormat(ctx).format(now))
                "Date"->if(!nativeClock)text(ctx,c,r,l,scale,java.text.SimpleDateFormat("EEE, MMM d",java.util.Locale.getDefault()).format(now))
                "Battery"->{val n=ctx.getSystemService(BatteryManager::class.java)?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?:-1;text(ctx,c,r,l,scale,if(n in 0..100)"$n%" else "—")}
                "Track title"->text(ctx,c,r,l,scale,meta?.getString(MediaMetadata.METADATA_KEY_TITLE)?:"Nothing playing")
                "Artist"->text(ctx,c,r,l,scale,meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)?:"Artist")
                "Previous"->text(ctx,c,r,l,scale,"|◀")
                "Play / pause"->text(ctx,c,r,l,scale,if(ctrl?.playbackState?.state==PlaybackState.STATE_PLAYING)"Ⅱ" else "▶")
                "Next"->text(ctx,c,r,l,scale,"▶|")
                else->text(ctx,c,r,l,scale,l.value)
            };c.restore()
        };return bitmap
    }
    fun views(ctx:Context,id:Int,p:Preset,wdp:Int,hdp:Int):RemoteViews {
        val density=ctx.resources.displayMetrics.density;val scale=min(density,480f/max(wdp,hdp));val w=(wdp*scale).roundToInt().coerceAtLeast(1);val h=(hdp*scale).roundToInt().coerceAtLeast(1)
        val v=RemoteViews(ctx.packageName,R.layout.custom_widget);v.setImageViewBitmap(R.id.custom_bitmap,render(ctx,p,w,h,scale,true))
        val edit=Intent(ctx,MainActivity::class.java).putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID,id).putExtra("editing",true).setData(Uri.parse("monoglass://edit/$id"))
        val editPending=PendingIntent.getActivity(ctx,id,edit,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        v.setOnClickPendingIntent(R.id.custom_root,editPending)
        v.removeAllViews(R.id.custom_layers)
        val wp=wdp*density;val hp=hdp*density
        p.layers.filterNot{it.hidden}.forEach{l->
            val r=rect(l,wp,hp);val clock=l.kind=="Clock"||l.kind=="Date";val analog=l.kind=="Analog clock"
            val child=RemoteViews(ctx.packageName,when{clock->R.layout.custom_clock;analog->R.layout.custom_analog;else->R.layout.custom_hit})
            val bounds=when{clock->R.id.clock_bounds;analog->R.id.analog_bounds;else->R.id.layer_bounds};val target=when{clock->R.id.layer_clock;analog->R.id.layer_analog;else->R.id.layer_hit}
            child.setViewPadding(bounds,r.left.roundToInt(),r.top.roundToInt(),(wp-r.right).roundToInt().coerceAtLeast(0),(hp-r.bottom).roundToInt().coerceAtLeast(0))
            if(clock){
                child.setTextColor(target,tint(l));child.setTextViewTextSize(target,TypedValue.COMPLEX_UNIT_SP,l.size.toFloat())
                child.setInt(target,"setGravity",Gravity.CENTER_VERTICAL or when(l.align){"Left"->Gravity.LEFT;"Right"->Gravity.RIGHT;else->Gravity.CENTER_HORIZONTAL})
                if(l.kind=="Date"){child.setCharSequence(target,"setFormat12Hour","EEE, MMM d");child.setCharSequence(target,"setFormat24Hour","EEE, MMM d")}
            }
            if(analog&&android.os.Build.VERSION.SDK_INT>=31){val color=android.content.res.ColorStateList.valueOf(tint(l));child.setColorStateList(target,"setDialTintList",color);child.setColorStateList(target,"setHourHandTintList",color);child.setColorStateList(target,"setMinuteHandTintList",color)}
            val pending=when(l.action){
                "Refresh"->WidgetActions.pending(ctx,id,"weather")
                "Home Assistant"->HomeAssistant.pending(ctx,id,l.id)
                "Edit widget"->editPending
                "Previous"->WidgetActions.pending(ctx,id,"previous")
                "Next"->WidgetActions.pending(ctx,id,"next")
                "Play / pause"->WidgetActions.pending(ctx,id,"toggle")
                "Open app"->ctx.packageManager.getLaunchIntentForPackage(l.app)?.let{PendingIntent.getActivity(ctx,(id.toString()+l.id).hashCode(),it,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)}
                "Open URL"->runCatching{val uri=Uri.parse(l.url);if(uri.scheme !in listOf("https","http"))null else PendingIntent.getActivity(ctx,(id.toString()+l.id).hashCode(),Intent(Intent.ACTION_VIEW,uri),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)}.getOrNull()
                else->null
            }
            if(pending!=null)child.setOnClickPendingIntent(target,pending)
            if(clock||analog||pending!=null)v.addView(R.id.custom_layers,child)
        }
        return v
    }
}
