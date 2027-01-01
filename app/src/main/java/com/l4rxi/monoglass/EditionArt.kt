package com.l4rxi.monoglass

import android.content.Context
import android.graphics.*
import android.text.TextPaint
import android.text.TextUtils
import java.time.*
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.*

internal object EditionArt {
    fun progress(start:LocalDate,target:LocalDate,today:LocalDate):Float {
        if(!target.isAfter(today))return 1f
        val total=ChronoUnit.DAYS.between(start,target)
        return if(total<=0)0f else (ChronoUnit.DAYS.between(start,today).toFloat()/total).coerceIn(0f,1f)
    }

    fun offset(at:Instant,city:ZoneId,home:ZoneId):String {
        val local=at.atZone(home)
        val remote=at.atZone(city)
        val minutes=(remote.offset.totalSeconds-local.offset.totalSeconds)/60
        val delta=if(minutes==0)"Local time" else (if(minutes>0)"+" else "−")+
            (abs(minutes)/60).toString()+(if(minutes%60==0)"" else ":%02d".format(abs(minutes)%60))+" h"
        return if(local.toLocalDate()==remote.toLocalDate())delta
            else delta+" · "+remote.dayOfWeek.getDisplayName(TextStyle.SHORT,Locale.getDefault())
    }

    private fun text(c:Canvas,s:String,x:Float,y:Float,w:Float,size:Float,ink:Int,
                     left:Boolean=false,face:Typeface=Typeface.DEFAULT){
        val p=TextPaint(Paint.ANTI_ALIAS_FLAG).apply{
            color=ink
            typeface=face
            textAlign=if(left)Paint.Align.LEFT else Paint.Align.CENTER
            textSize=size
        }
        p.textSize*= (w/p.measureText(s).coerceAtLeast(1f)).coerceIn(.78f,1f)
        val label=TextUtils.ellipsize(s,p,w.coerceAtLeast(1f),TextUtils.TruncateAt.END)
        c.drawText(label.toString(),x,y-(p.ascent()+p.descent())/2,p)
    }
    private fun fade(color:Int,scale:Float)=Color.argb((Color.alpha(color)*scale).toInt(),Color.red(color),Color.green(color),Color.blue(color))

    fun deadline(c:Canvas,r:RectF,l:CanvasLayer,ink:Int,today:LocalDate,beside:Boolean=false,faces:((Int)->Typeface)?=null){
        val face=faces?.invoke(400)?:Typeface.DEFAULT
        val date=runCatching{LocalDate.parse(l.value.trim())}.getOrNull()
        if(date==null){
            text(c,"Set date",r.centerX(),r.centerY(),r.width(),r.height()*.15f,ink,face=face)
            return
        }
        val start=runCatching{LocalDate.parse(l.countdownStart)}.getOrDefault(today)
        val days=ChronoUnit.DAYS.between(today,date)
        val radius=min(r.width(),r.height())*.46f
        val split=beside && r.width()>r.height()*1.6f
        c.translate(if(split)r.left+r.height()*.5f else r.centerX(),r.centerY())
        val p=Paint(Paint.ANTI_ALIAS_FLAG).apply{
            style=Paint.Style.STROKE
            strokeCap=Paint.Cap.ROUND
            strokeWidth=radius*.065f
            color=fade(ink,.2f)
        }
        c.drawCircle(0f,0f,radius,p)
        p.color=ink
        c.drawArc(-radius,-radius,radius,radius,-90f,360f*(1-progress(start,date,today)),false,p)
        c.save()
        p.strokeWidth=radius*.014f
        p.color=fade(ink,.5f)
        repeat(48){i->
            c.drawLine(0f,-radius*.88f,0f,-radius*(if(i%4==0).8f else .84f),p)
            c.rotate(7.5f)
        }
        c.restore()
        val title=when{days<0->"Complete";days==0L->"Today";else->days.toString()}
        text(c,title,0f,-radius*.13f,1.32f*radius,radius*.69f,ink,face=faces?.invoke(300)?:Typeface.create("sans-serif-light",0))
        if(days>0)text(c,if(days==1L)"DAY LEFT" else "DAYS LEFT",0f,radius*.28f,radius*1.1f,radius*.115f,ink,face=face)
        if(!split){
            text(c,date.format(DateTimeFormatter.ofPattern("MMM d",Locale.getDefault())),0f,radius*.54f,radius,radius*.135f,fade(ink,.78f),face=face)
            return
        }
        // A wide card has room to spell the date out beside the dial.
        val x=radius*1.35f
        val room=r.width()-r.height()*.5f-x
        fun line(value:String,y:Float,size:Float,weight:Int,color:Int){
            val type=Paint(Paint.ANTI_ALIAS_FLAG).apply{
                this.color=color
                textSize=size
                typeface=faces?.invoke(weight)?:Typeface.create(if(weight==500)"sans-serif-medium" else "sans-serif",0)
            }
            type.textSize*=min(1f,room/type.measureText(value).coerceAtLeast(1f))
            c.drawText(value,x,y,type)
        }
        line(date.format(DateTimeFormatter.ofPattern("EEEE",Locale.getDefault())),-radius*.02f,radius*.36f,500,ink)
        line(date.format(DateTimeFormatter.ofPattern("MMMM d",Locale.getDefault())),radius*.32f,radius*.25f,400,fade(ink,.66f))
    }

    fun zoneLabel(c:Canvas,r:RectF,l:CanvasLayer,p:Preset,ink:Int,instant:Instant,face:Typeface=Typeface.DEFAULT){
        val clock=p.layers.filter{it.kind=="World clock"}.getOrNull(l.value.toIntOrNull()?:return)?:return
        if(clock.hidden)return
        val zone=clock.option
        val city=UtilityElements.zone(zone)
        val unit=min(r.height()*.32f,r.width()*.135f)
        val x=r.left+unit*.75f
        val y=r.centerY()
        val icon=if(instant.atZone(city).hour in 6..17)"Sun" else "Moon"
        symbol(c,icon,x,y,unit*1.24f,ink)
        val left=x+unit*1.1f
        text(c,WorldCities.name(clock),left,y-unit*.56f,r.right-left,unit,ink,true,face=face)
        text(c,offset(instant,city,ZoneId.systemDefault()),left,y+unit*.63f,r.right-left,unit*.78f,fade(ink,.76f),true,face=face)
    }

    private fun symbol(c:Canvas,name:String,x:Float,y:Float,side:Float,ink:Int){
        val bitmap=StudioIcons.bitmap(name)?:return
        val d=side/2
        val paint=Paint(Paint.FILTER_BITMAP_FLAG).apply{colorFilter=PorterDuffColorFilter(ink,PorterDuff.Mode.SRC_IN)}
        c.drawBitmap(bitmap,null,RectF(x-d,y-d,x+d,y+d),paint)
    }

    fun active(status:String)=status=="On" || status.startsWith("On · ")
    fun roomIcon(option:String)=when(option){"Brightness"->"Bulb";"Activate scene"->"Moon";"Temperature"->"Thermometer";"Humidity"->"Drop";else->"Home"}

    fun room(c:Canvas,r:RectF,l:CanvasLayer,status:String,ink:Int,face:Typeface=Typeface.DEFAULT){
        val active=active(status)
        val side=min(r.width(),r.height())
        val contrast=if(Color.red(ink)>127)16 else 255
        val fg=if(active)Color.argb(Color.alpha(ink),contrast,contrast,contrast) else ink
        val p=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=if(active)ink else fade(ink,.14f)}
        c.drawRoundRect(r,side*.18f,side*.18f,p)
        symbol(c,roomIcon(l.option),r.left+side*.23f,r.top+side*.23f,side*.26f,fg)
        p.color=fade(fg,if(active)1f else .36f)
        c.drawCircle(r.right-side*.18f,r.top+side*.21f,side*.042f,p)
        val x=r.left+side*.12f
        val width=r.width()-side*.24f
        text(c,l.label,x,r.top+r.height()*.54f,width,min(side*.155f,width*.15f),fg,true,face=face)
        text(c,status.removePrefix("On · "),x,r.top+r.height()*.79f,width,side*.134f,fade(fg,.82f),true,face=face)
    }

    fun sky(c:Canvas,r:RectF,field:String,night:Boolean,ink:Int,face:Typeface=Typeface.DEFAULT){
        val side=min(r.height()*.58f,r.width()*.54f)
        val x=r.centerX()
        val y=r.top+r.height()*.32f
        val code=when(field){"Clear"->0;"Cloudy"->3;"Fog"->45;"Rain","Drizzle"->61;"Snow"->71;"Thunderstorm"->95;else->null}
        if(code==null || code==0 && night)symbol(c,if(night)"Moon" else "Sun",x,y,side,ink)
        else{
            c.save()
            c.translate(x,y)
            c.scale(side/24,side/24)
            SignatureArt.symbol(c,code,ink)
            c.restore()
        }
        text(c,field,x,r.top+r.height()*.81f,r.width(),r.height()*.225f,ink,face=face)
    }

    private data class WeekEvent(val day:LocalDate,val time:String,val title:String)

    private fun weekEvents(ctx:Context,first:LocalDate):List<WeekEvent>{
        val zone=ZoneId.systemDefault()
        val result=mutableListOf<WeekEvent>()
        val start=first.atStartOfDay(zone).toInstant().toEpochMilli()
        val uri=android.provider.CalendarContract.Instances.CONTENT_URI.buildUpon()
            .appendPath((start-86400000L).toString()).appendPath((start+9*86400000L).toString()).build()
        val columns=arrayOf(android.provider.CalendarContract.Instances.BEGIN,
            android.provider.CalendarContract.Instances.ALL_DAY,android.provider.CalendarContract.Instances.TITLE,
            android.provider.CalendarContract.Instances.END)
        ctx.contentResolver.query(uri,columns,CalendarOptions.filter(ctx),null,"begin ASC")?.use{cursor->
            while(cursor.moveToNext() && result.size<256){
                val all=cursor.getInt(1)==1
                val stamp=Instant.ofEpochMilli(cursor.getLong(0)).atZone(if(all)ZoneOffset.UTC else zone)
                val covered=UtilityElements.days(cursor.getLong(0),cursor.getLong(3),all,zone)
                for(i in 0L..6L){
                    val day=first.plusDays(i)
                    if(day !in covered)continue
                    val time=if(all)"All day" else if(day>covered.start)"Ongoing" else HourStyle.format(stamp.toLocalTime(),HourStyle.is24(ctx))
                    result.add(WeekEvent(day,time,cursor.getString(2)?.take(96)?:"Event"))
                }
            }
        }
        return result
    }

    fun week(ctx:Context,c:Canvas,r:RectF,ink:Int,sample:Boolean,face:Typeface=Typeface.DEFAULT){
        val today=LocalDate.now()
        val first=today.minusDays((today.dayOfWeek.value-CalendarOptions.start(ctx).value+7L)%7)
        val connected=ctx.checkSelfPermission(android.Manifest.permission.READ_CALENDAR)==0
        val rows=when{
            sample->listOf(WeekEvent(today,"10:30","Design review"),WeekEvent(today,"12:15","Lunch with Sam"),
                WeekEvent(first,HourStyle.show("09:00",HourStyle.is24(ctx)),"Planning"),WeekEvent(first.plusDays(5),HourStyle.show("15:00",HourStyle.is24(ctx)),"Walk"))
            !connected->emptyList()
            else->runCatching{weekEvents(ctx,first)}.getOrNull()
        }
        val w=r.width()
        val h=r.height()
        val locale=Locale.getDefault()
        c.translate(r.left,r.top)
        text(c,today.format(DateTimeFormatter.ofPattern("MMMM yyyy",locale)),w*.04f,h*.095f,w*.92f,h*.105f,ink,true,face=face)
        val p=Paint(Paint.ANTI_ALIAS_FLAG)
        repeat(7){i->
            val day=first.plusDays(i.toLong())
            val x=w*(i+.5f)/7
            val size=min(h*.085f,w*.071f)
            text(c,day.dayOfWeek.getDisplayName(TextStyle.NARROW,locale),x,h*.25f,w/8,size*.84f,fade(ink,.75f),face=face)
            p.color=ink
            if(day==today)c.drawCircle(x,h*.408f,size*.86f,p)
            val selectedInk=if(Color.red(ink)>128)Color.BLACK else Color.WHITE
            text(c,day.dayOfMonth.toString(),x,h*.408f,w/8,size,if(day==today)selectedInk else ink,face=face)
            if(rows?.any{it.day==day}==true)c.drawCircle(x,h*.535f,size*.135f,p)
        }
        val events=rows.orEmpty().filter{it.day==today}.take(2)
        p.color=fade(ink,.22f)
        c.drawLine(0f,h*.61f,w,h*.61f,p)
        if(events.isEmpty()){
            val message=when{
                !connected && !sample->"Connect calendar in Content"
                rows==null->"Calendar unavailable"
                else->"No events today"
            }
            text(c,message,w/2,h*.79f,w*.94f,h*.079f,fade(ink,.8f),face=face)
        }
        events.forEachIndexed{i,event->
            val y=h*(.71f+i*.18f)
            text(c,event.time,w*.04f,y,w*.23f,h*.072f,fade(ink,.75f),true,face=face)
            text(c,event.title,w*.30f,y,w*.67f,h*.085f,ink,true,face=face)
        }
    }

    fun print(c:Canvas,r:RectF,l:CanvasLayer,b:Bitmap){
        val side=min(r.width(),r.height())*.81f
        val width=min(side*2.2f,r.width()*.86f)
        c.translate(r.centerX(),r.centerY())
        c.rotate(if(r.width()>r.height()*1.9f)-3f else -5f)
        val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=Color.WHITE;alpha=l.opacity*255/100}
        c.drawRect(-width/2,-side/2,width/2,side/2,paint)
        crop(c,b,RectF(-width/2+side*.04f,-side*.46f,width/2-side*.04f,side*.32f),l.opacity)
        val date=runCatching{LocalDate.parse(l.value).format(DateTimeFormatter.ofPattern("MMM d  /  yyyy")).uppercase()}.getOrNull()
        if(date!=null)text(c,date,0f,side*.407f,side*.86f,side*.064f,Color.DKGRAY,face=Typeface.MONOSPACE)
    }

    private fun crop(c:Canvas,b:Bitmap,r:RectF,opacity:Int){
        val factor=max(r.width()/b.width,r.height()/b.height)
        val x=b.width*factor/2
        val y=b.height*factor/2
        c.save()
        c.clipRect(r)
        c.drawBitmap(b,null,RectF(r.centerX()-x,r.centerY()-y,r.centerX()+x,r.centerY()+y),
            Paint(Paint.FILTER_BITMAP_FLAG).apply{alpha=opacity*255/100})
        c.restore()
    }

    fun film(c:Canvas,r:RectF,l:CanvasLayer,images:List<Bitmap>){
        val w=r.width()
        val h=r.height()
        c.translate(r.left,r.top)
        val p=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=Color.WHITE;alpha=l.opacity*175/100}
        val stripCount=(w/h*10).toInt().coerceIn(8,40)
        repeat(stripCount){i->
            val x=w*(i+.5f)/stripCount
            val dx=w*.24f/stripCount
            for(y in listOf(h*.09f,h*.91f))c.drawRoundRect(x-dx,y-h*.022f,x+dx,y+h*.022f,dx*.2f,dx*.2f,p)
        }
        val count=images.size
        val step=if(count==3)w*.57f else w/count
        images.forEachIndexed{i,b->
            val x=w/2+(i-(count-1)/2f)*step
            crop(c,b,RectF(x-step*.48f,h*.16f,x+step*.48f,h*.84f),l.opacity)
        }
    }

    fun daylight(c:Canvas,r:RectF,light:SolarWindow,ink:Int,full:Boolean,face:Typeface=Typeface.DEFAULT){
        val h=r.height()
        val w=r.width()
        val p=Paint(Paint.ANTI_ALIAS_FLAG).apply{
            style=Paint.Style.STROKE
            strokeWidth=max(1f,h*.018f)
            color=fade(ink,.4f)
        }
        c.translate(r.left,r.top)
        c.drawLine(0f,h*.59f,w,h*.59f,p)
        p.color=ink
        val arc=Path().apply{moveTo(0f,.59f*h);quadTo(w/2,-.42f*h,w,.59f*h)}
        c.drawPath(arc,p)
        p.style=Paint.Style.FILL
        light.fraction?.let{t->c.drawCircle(t*w,h*(.59f-2.02f*t*(1-t)),h*.06f,p)}
        val size=min(h*.19f,w*.062f)
        text(c,HourStyle.show(light.rise,full),w*.11f,h*.82f,w*.22f,size,ink,face=face)
        text(c,light.phase,w*.5f,h*.82f,w*.52f,size,ink,face=face)
        text(c,HourStyle.show(light.set,full),w*.89f,h*.82f,w*.22f,size,ink,face=face)
    }
}

internal data class SolarWindow(val rise:String,val set:String,val local:LocalTime,val phase:String){
    val fraction:Float? get(){
        val start=runCatching{LocalTime.parse(rise).toSecondOfDay()}.getOrNull()?:return null
        val end=runCatching{LocalTime.parse(set).toSecondOfDay()}.getOrNull()?:return null
        val now=local.toSecondOfDay()
        return if(end<=start || now !in start..end)null else (now-start).toFloat()/(end-start)
    }
}
