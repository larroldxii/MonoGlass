package com.l4rxi.monoglass

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.*
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.provider.CalendarContract
import android.provider.Settings
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale

object UtilityElements {
    val zones=listOf("America/Chicago","America/New_York","America/Los_Angeles","Europe/London","Europe/Paris","Asia/Tokyo","Asia/Singapore","Australia/Sydney","UTC")
    val shortcuts=listOf("Wi-Fi","Bluetooth","Display","Sound","Battery","Settings","Calendar","Alarm","Storage","Accessibility")
    fun zone(value:String)=runCatching{ZoneId.of(value)}.getOrDefault(ZoneId.systemDefault())
    fun time(value:String,instant:Instant=Instant.now(),full:Boolean=true)=HourStyle.format(instant.atZone(zone(value)).toLocalTime(),full)
    fun tasks(value:String)=value.lineSequence().map{it.trim()}.filter{it.isNotEmpty()}.take(8).toList()
    fun checked(row:String)=row.trimStart().startsWith("[x] ",ignoreCase=true)
    fun taskLabel(row:String)=if(checked(row)||row.startsWith("[ ] "))row.drop(4) else row
    fun resetVisible(value:String):String {
        var index=0
        return value.split('\n').joinToString("\n"){line->
            if(line.isNotBlank() && index++<8 && checked(line))"[ ] "+taskLabel(line.trimStart()) else line
        }
    }
    fun toggle(value:String,index:Int):String {
        if(index !in 0..7)return value
        val lines=value.split('\n').toMutableList()
        val pos=lines.indices.filter{lines[it].isNotBlank()}.getOrNull(index)?:return value
        val row=lines[pos].trim()
        lines[pos]=(if(checked(row))"[ ] " else "[x] ")+taskLabel(row)
        return lines.joinToString("\n")
    }
    /** Calendar days an event covers. All-day events are stored at midnight UTC, whatever the phone's time zone. */
    fun days(begin:Long,end:Long,allDay:Boolean,zone:ZoneId=ZoneId.systemDefault()):ClosedRange<LocalDate>{
        val at=if(allDay)ZoneOffset.UTC else zone
        fun day(ms:Long)=Instant.ofEpochMilli(ms).atZone(at).toLocalDate()
        return day(begin)..day((end-1).coerceAtLeast(begin))
    }
    fun agenda(ctx:Context, hours: Int = 168, countdown: Boolean = false):List<String> {
        val upcomingOnly = hours < 168 || countdown
        fun message(value: String) = if (upcomingOnly) emptyList() else listOf(value)
        if(ctx.checkSelfPermission(android.Manifest.permission.READ_CALENDAR)!=PackageManager.PERMISSION_GRANTED)return message("Allow calendar access")
        return runCatching{
            val now=System.currentTimeMillis();val uri=CalendarContract.Instances.CONTENT_URI.buildUpon().appendPath((now-86400000L).toString()).appendPath((now+hours*3600000L).toString()).build()
            val projection=arrayOf(CalendarContract.Instances.TITLE,CalendarContract.Instances.BEGIN,CalendarContract.Instances.ALL_DAY,CalendarContract.Instances.END)
            val today=LocalDate.now()
            val result=mutableListOf<String>();ctx.contentResolver.query(uri,projection,CalendarOptions.filter(ctx),null,CalendarContract.Instances.BEGIN+" ASC")?.use{cursor->
                while(cursor.moveToNext()&&result.size<5){if (upcomingOnly && (cursor.getInt(2)==1 || cursor.getLong(1)<now)) continue
                    // The search starts a day early for all-day events, so skip whatever is already over.
                    if(if(cursor.getInt(2)==1)days(cursor.getLong(1),cursor.getLong(3),true).endInclusive<today else maxOf(cursor.getLong(1),cursor.getLong(3))<now)continue
                    val stamp=Instant.ofEpochMilli(cursor.getLong(1)).atZone(if(cursor.getInt(2)==1)ZoneOffset.UTC else ZoneId.systemDefault());val fmt=DateTimeFormatter.ofPattern(if(cursor.getInt(2)==1)"EEE · MMM d" else "EEE "+HourStyle.pattern(HourStyle.is24(ctx)),Locale.getDefault());val minutes = (cursor.getLong(1)-now+59999)/60000
                    val whenText = if (!countdown) stamp.format(fmt) else if (minutes>=60)
                        "In ${minutes/60}h ${minutes%60}m" else "In ${minutes}m"
                    result.add(whenText+"  "+(cursor.getString(0)?:"Event").take(80))}
            };result.ifEmpty{message("No upcoming events")}
        }.getOrDefault(message("Calendar unavailable"))
    }
    /** A week of events, starting with today's. Null without calendar access or when the calendar does not answer. */
    internal fun events(ctx:Context):List<CalendarItem>?{
        if(!TapTargets.calendarAllowed(ctx))return null
        return runCatching{
            val now=System.currentTimeMillis();val today=LocalDate.now()
            val uri=CalendarContract.Instances.CONTENT_URI.buildUpon().appendPath((now-86400000L).toString()).appendPath((now+168*3600000L).toString()).build()
            val projection=arrayOf(CalendarContract.Instances.TITLE,CalendarContract.Instances.BEGIN,CalendarContract.Instances.ALL_DAY,CalendarContract.Instances.END)
            val found=mutableListOf<CalendarItem>()
            requireNotNull(ctx.contentResolver.query(uri,projection,CalendarOptions.filter(ctx),null,CalendarContract.Instances.BEGIN+" ASC")).use{cursor->
                while(cursor.moveToNext() && found.size<60){
                    val allDay=cursor.getInt(2)==1;val begin=cursor.getLong(1);val end=maxOf(begin,cursor.getLong(3))
                    if(days(begin,end,allDay).endInclusive<today)continue
                    fun local(ms:Long)=Instant.ofEpochMilli(ms).atZone(if(allDay)ZoneOffset.UTC else ZoneId.systemDefault()).toLocalDateTime()
                    found+=CalendarItem((cursor.getString(0)?.trim().orEmpty().ifEmpty{"Event"}).take(80),local(begin),local(end),allDay)
                }
            }
            found
        }.getOrNull()
    }
    /** The soonest day's first timed event, or its all-day event when it has no other. Null when the week is free. */
    internal fun next(ctx:Context):DashArt.Event?{
        val now=java.time.LocalDateTime.now()
        return events(ctx)?.let{DayPlan(it,now,HourStyle.is24(ctx)).next}?.let{DashArt.event(it.title,it.start,it.allDay,HourStyle.is24(ctx),now.toLocalDate())}
    }
    fun hasUsage(ctx:Context):Boolean=runCatching{val m=ctx.getSystemService(AppOpsManager::class.java);m?.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,android.os.Process.myUid(),ctx.packageName)==AppOpsManager.MODE_ALLOWED}.getOrDefault(false)
    fun usage(ctx:Context):String{
        if(!hasUsage(ctx))return "Allow usage access"
        return runCatching{val now=System.currentTimeMillis();val start=LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();val manager=requireNotNull(ctx.getSystemService(UsageStatsManager::class.java));val stats=manager.queryAndAggregateUsageStats(start,now);val mins=stats.values.sumOf{it.totalTimeInForeground}/60000; (mins/60).toString()+"h "+(mins%60)+"m"}.getOrDefault("Unavailable")
    }
    fun network(ctx:Context):String=runCatching{
        val m=requireNotNull(ctx.getSystemService(ConnectivityManager::class.java));val cap=m.getNetworkCapabilities(m.activeNetwork)?:return@runCatching "Offline"
        val name=when{cap.hasTransport(NetworkCapabilities.TRANSPORT_VPN)->"VPN";cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)->"Wi-Fi";cap.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)->"Mobile data";cap.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)->"Ethernet";else->"Connected"}
        name+if(cap.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED))" · Online" else " · No internet"
    }.getOrDefault("Unavailable")
    fun shortcut(ctx:Context,option:String):Intent?{
        if(option=="Calendar")return TapTargets.calendar(ctx)
        if(option=="Alarm")return TapTargets.alarms(ctx)
        val action=when(option){"Wi-Fi"->Settings.ACTION_WIFI_SETTINGS;"Bluetooth"->Settings.ACTION_BLUETOOTH_SETTINGS;"Display"->Settings.ACTION_DISPLAY_SETTINGS;"Sound"->Settings.ACTION_SOUND_SETTINGS;"Battery"->Settings.ACTION_BATTERY_SAVER_SETTINGS;else->Settings.ACTION_SETTINGS}
        return Intent(when(option){"Storage"->Settings.ACTION_INTERNAL_STORAGE_SETTINGS;"Accessibility"->Settings.ACTION_ACCESSIBILITY_SETTINGS;else->action})
    }
    fun rows(c:Canvas,r:RectF,l:CanvasLayer,scale:Float,rows:List<String>,check:Boolean,face:Typeface=Typeface.DEFAULT){
        val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=(Color.parseColor(l.color) and 0xffffff) or ((l.opacity*255/100) shl 24);textSize=(l.size*scale).coerceAtMost(r.height()/rows.size.coerceAtLeast(1)*.55f);typeface=face}
        val h=r.height()/rows.size.coerceAtLeast(1)
        rows.forEachIndexed{i,row->
            val y=r.top+h*(i+.5f);val done=checked(row);val x=r.left+4*scale
            if(check){val side=minOf(h*.48f,paint.textSize);val box=RectF(x,y-side/2,x+side,y+side/2);paint.style=Paint.Style.STROKE;paint.strokeWidth=scale.coerceAtLeast(1f);c.drawRoundRect(box,2*scale,2*scale,paint);if(done){c.drawLine(box.left+side*.2f,y,box.left+side*.45f,y+side*.23f,paint);c.drawLine(box.left+side*.45f,y+side*.23f,box.right-side*.12f,y-side*.24f,paint)};paint.style=Paint.Style.FILL}
            val textX=x+if(check)paint.textSize+8*scale else 0f
            paint.isStrikeThruText=check&&done
            val label=if(check)taskLabel(row)else row
            c.drawText(android.text.TextUtils.ellipsize(label,android.text.TextPaint(paint),(r.right-textX-3*scale).coerceAtLeast(1f),android.text.TextUtils.TruncateAt.END).toString(),textX,y-(paint.ascent()+paint.descent())/2,paint);paint.isStrikeThruText=false
        }
    }
    fun collage(ctx:Context,c:Canvas,r:RectF,l:CanvasLayer,scale:Float){
        val photos=l.photos.take(6).mapNotNull{CanvasArt.localImage(ctx,it)}
        if(photos.isEmpty()){rows(c,r,l,scale,listOf("Choose photos"),false);return}
        val cols=if(photos.size==1)1 else if(photos.size<=4)2 else 3
        val rowCount=(photos.size+cols-1)/cols;val w=r.width()/cols;val h=r.height()/rowCount
        val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply{alpha=l.opacity*255/100}
        photos.forEachIndexed{i,b->val tile=RectF(r.left+i%cols*w,r.top+i/cols*h,r.left+(i%cols+1)*w,r.top+(i/cols+1)*h);tile.inset(scale,scale);val path=GlassEffects.shape(tile,"Rounded",l.radius*scale);val z=maxOf(tile.width()/b.width,tile.height()/b.height);val bw=b.width*z;val bh=b.height*z;c.save();c.clipPath(path);c.drawBitmap(b,null,RectF(tile.centerX()-bw/2,tile.centerY()-bh/2,tile.centerX()+bw/2,tile.centerY()+bh/2),paint);c.restore()}
    }
}
