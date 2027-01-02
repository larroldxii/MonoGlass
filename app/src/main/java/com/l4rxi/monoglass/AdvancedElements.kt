package com.l4rxi.monoglass

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.*
import android.os.BatteryManager
import android.os.StatFs
import android.os.SystemClock
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.format.TextStyle
import java.util.Locale
import java.io.File
import kotlin.math.*

object AdvancedElements {
    val ringSources=listOf("Battery","Music","RAM used","Storage used","Habits")
    val systemSources=listOf("RAM used","Storage used","Battery","Battery temperature","Charging status","Uptime","Bluetooth battery","Moon phase","Next alarm")
    val weatherFields=listOf("Temperature","Feels like","Condition","Humidity","Wind","Today high / low","Rain chance","Hourly","Seven days","Sunrise","Sunset","Forecast switch","Live capsule")
    val haActions=listOf("Toggle light","Brightness","Light color","Temperature","Humidity","Sensor","Toggle switch","Run script","Activate scene")
    fun battery(ctx:Context):Int?=ctx.getSystemService(BatteryManager::class.java)?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.takeIf{it in 0..100}
    internal fun memory(ctx:Context):Pair<Long,Long>?=runCatching{val m=ActivityManager.MemoryInfo();requireNotNull(ctx.getSystemService(ActivityManager::class.java)).getMemoryInfo(m);(m.totalMem-m.availMem).coerceAtLeast(0) to m.totalMem}.getOrNull()
    internal fun storage(ctx:Context):Pair<Long,Long>?=runCatching{val s=StatFs(ctx.filesDir.path);(s.totalBytes-s.availableBytes).coerceAtLeast(0) to s.totalBytes}.getOrNull()
    private fun ratio(p:Pair<Long,Long>?):Float?=p?.takeIf{it.second>0}?.let{(it.first.toDouble()/it.second).toFloat().coerceIn(0f,1f)}
    fun fraction(ctx:Context,source:String,music:Float?):Float?=when(source){"Music"->music;"RAM used"->ratio(memory(ctx));"Storage used"->ratio(storage(ctx));else->battery(ctx)?.div(100f)}
    internal fun moonPhase(time: Long): String {
        // Approximate synodic cycle from the new moon on 6 January 2000 at 18:14 UTC.
        val cycles = (time - 947182440000L) / 86400000.0 / 29.530588853
        val index = ((cycles - floor(cycles)) * 8).roundToInt() % 8
        return listOf("New moon","Waxing crescent","First quarter","Waxing gibbous",
            "Full moon","Waning gibbous","Last quarter","Waning crescent")[index]
    }

    fun temperature(ctx:Context):Double?=ctx.registerReceiver(null,IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        ?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE,Int.MIN_VALUE)?.takeIf{it!=Int.MIN_VALUE}?.div(10.0)

    fun system(ctx:Context,source:String):String {
        fun gb(n:Long)=String.format(Locale.ROOT,"%.1f GiB",n/1073741824.0)
        fun used(p:Pair<Long,Long>?)=p?.let{gb(it.first)+" / "+gb(it.second)}?:"Unavailable"
        val batteryIntent by lazy{ctx.registerReceiver(null,IntentFilter(Intent.ACTION_BATTERY_CHANGED))}
        return when(source){
            "RAM used"->used(memory(ctx))
            "Storage used"->used(storage(ctx))
            "Battery temperature"->{val t=batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE,Int.MIN_VALUE);if(t==null||t==Int.MIN_VALUE)"—" else String.format(Locale.ROOT,"%.1f °C",t/10f)}
            "Charging status"->when(batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS,-1)){BatteryManager.BATTERY_STATUS_CHARGING->"Charging";BatteryManager.BATTERY_STATUS_FULL->"Full";BatteryManager.BATTERY_STATUS_DISCHARGING->"Discharging";else->"Not charging"}
            "Next alarm" -> ctx.getSystemService(android.app.AlarmManager::class.java)?.nextAlarmClock?.let{
                val pattern=if(android.text.format.DateFormat.is24HourFormat(ctx))"EEE HH:mm" else "EEE h:mm a"
                android.text.format.DateFormat.format(pattern,it.triggerTime).toString()
            }?:"No alarm"
            "Moon phase" -> moonPhase(System.currentTimeMillis())
            "Bluetooth battery" -> AccessoryBattery.label(ctx)
            "Uptime"->{val minutes=SystemClock.elapsedRealtime()/60000;"${minutes/60}h ${minutes%60}m"}
            else->battery(ctx)?.let{"$it%"}?:"—"
        }
    }
    fun countdown(target:String):String=runCatching{val days=ChronoUnit.DAYS.between(LocalDate.now(),LocalDate.parse(target.trim()));when{days>0->"$days day"+if(days==1L)"" else "s";days==0L->"Today";else->"Complete"}}.getOrDefault("Set date")
    fun calendar(c:Canvas,r:RectF,l:CanvasLayer,color:Int,face:Typeface,start:java.time.DayOfWeek=java.time.DayOfWeek.SUNDAY){
        val today=LocalDate.now();val first=today.withDayOfMonth(1);val offset=(first.dayOfWeek.value-start.value+7)%7
        val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{this.color=color;textAlign=Paint.Align.CENTER;typeface=face}
        if(l.option=="Week"){
            val cell=r.width()/7
            paint.textSize=min(cell*.43f,r.height()*.26f)
            repeat(7){n->
                val day=today.plusDays(n.toLong())
                val x=r.left+(n+.5f)*cell
                if(n==0){
                    paint.alpha=l.opacity*65/100
                    c.drawCircle(x,r.top+r.height()*.7f,min(cell*.47f,r.height()*.27f),paint)
                    paint.color=color
                }
                c.drawText(day.dayOfWeek.getDisplayName(TextStyle.NARROW,Locale.getDefault()),x,r.top+r.height()*.34f,paint)
                c.drawText(day.dayOfMonth.toString(),x,r.top+r.height()*.7f-(paint.ascent()+paint.descent())/2,paint)
            }
            return
        }
        val header=r.height()*.15f;val cellW=r.width()/7;val cellH=(r.height()-header)/7
        paint.textSize=min(header*.72f,r.width()/10);c.drawText(today.month.getDisplayName(TextStyle.FULL,Locale.getDefault())+" "+today.year,r.centerX(),r.top+header*.78f,paint)
        paint.textSize=min(cellH*.55f,cellW*.52f)
        List(7){start.plus(it.toLong()).getDisplayName(TextStyle.NARROW,Locale.getDefault())}.forEachIndexed{i,s->c.drawText(s,r.left+(i+.5f)*cellW,r.top+header+cellH*.68f,paint)}
        for(day in 1..today.lengthOfMonth()){val i=offset+day-1;val x=r.left+(i%7+.5f)*cellW;val y=r.top+header+(i/7+1.5f)*cellH
            if(day==today.dayOfMonth){val prev=paint.color;paint.alpha=l.opacity*55/100;c.drawCircle(x,y,min(cellW,cellH)*.44f,paint);paint.color=prev}
            c.drawText(day.toString(),x,y-(paint.ascent()+paint.descent())/2,paint)
        }
    }
    fun ring(c:Canvas,r:RectF,l:CanvasLayer,scale:Float,color:Int,part:Float?,face:Typeface){
        val sw=(l.stroke*scale).coerceAtMost(min(r.width(),r.height())*.24f).coerceAtLeast(1f);val radius=(min(r.width(),r.height())/2-sw).coerceAtLeast(1f)
        val circle=RectF(r.centerX()-radius,r.centerY()-radius,r.centerX()+radius,r.centerY()+radius)
        val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{this.color=color;style=Paint.Style.STROKE;strokeWidth=sw;strokeCap=Paint.Cap.ROUND}
        paint.alpha=l.opacity*55/100;c.drawOval(circle,paint);paint.color=color
        if(part!=null)c.drawArc(circle,-90f,360f*part.coerceIn(0f,1f),false,paint)
        if(l.showValue){paint.style=Paint.Style.FILL;paint.typeface=face;paint.textAlign=Paint.Align.CENTER;paint.textSize=min(l.size*scale,radius*.65f);c.drawText(part?.let{"${(it*100).roundToInt()}%"}?:"—",r.centerX(),r.centerY()-(paint.ascent()+paint.descent())/2,paint)}
    }
    fun analog(c:Canvas,r:RectF,color:Int,time:java.time.LocalTime=java.time.LocalTime.now()){
        val rad=min(r.width(),r.height())*.47f;val x=r.centerX();val y=r.centerY();val p=Paint(Paint.ANTI_ALIAS_FLAG).apply{this.color=color;strokeCap=Paint.Cap.ROUND;style=Paint.Style.STROKE;strokeWidth=max(1f,rad*.02f)}
        c.drawCircle(x,y,rad,p)
        for(i in 0..11){val a=i*PI/6;p.strokeWidth=max(1f,rad*(if(i%3==0).045f else .022f));val inner=rad*.83f;val outer=rad*.94f;c.drawLine(x+sin(a).toFloat()*inner,y-cos(a).toFloat()*inner,x+sin(a).toFloat()*outer,y-cos(a).toFloat()*outer,p)}
        val minute=time.minute/60.0;val hour=(time.hour%12+minute)/12
        fun hand(part:Double,length:Float,width:Float){val a=part*2*PI;p.strokeWidth=max(1f,rad*width);c.drawLine(x,y,x+sin(a).toFloat()*rad*length,y-cos(a).toFloat()*rad*length,p)}
        hand(hour,.52f,.085f);hand(minute,.86f,.05f);p.style=Paint.Style.FILL;c.drawCircle(x,y,rad*.06f,p)
    }
    fun artworkColor(b:Bitmap?):String? {
        if(b==null)return null
        val tiny=Bitmap.createScaledBitmap(b,24,24,true);val bins=HashMap<Int,Int>()
        for(y in 0 until tiny.height)for(x in 0 until tiny.width){val c=tiny.getPixel(x,y);if(Color.alpha(c)<128)continue;val hsv=FloatArray(3);Color.colorToHSV(c,hsv);if(hsv[1]<.25f||hsv[2]<.18f)continue;val bin=(hsv[0]/20).toInt();bins[bin]=(bins[bin]?:0)+1}
        val best=bins.maxByOrNull{it.value}?.key?:return "#DDDDDD";val color=Color.HSVToColor(floatArrayOf(best*20f+10f,.48f,.93f));return String.format(Locale.ROOT,"#%06X",color and 0xFFFFFF)
    }
    fun slide(ctx:Context,l:CanvasLayer):Bitmap? {
        val files=l.photos.filter{File(ctx.filesDir,it).isFile};if(files.isEmpty())return null
        val i=((System.currentTimeMillis()/(l.interval.coerceAtLeast(15)*60000L))%files.size).toInt()
        return BitmapFactory.decodeFile(File(ctx.filesDir,files[i]).path)
    }
}
