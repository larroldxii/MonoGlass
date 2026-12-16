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
    val shortcuts=listOf("Wi-Fi","Bluetooth","Display","Sound","Battery","Settings","Calendar")
    fun zone(value:String)=runCatching{ZoneId.of(value)}.getOrDefault(ZoneId.systemDefault())
    fun time(value:String)=ZonedDateTime.now(zone(value)).format(DateTimeFormatter.ofPattern("HH:mm",Locale.getDefault()))
    fun tasks(value:String)=value.lineSequence().map{it.trim()}.filter{it.isNotEmpty()}.take(8).toList()
    fun toggle(value:String,index:Int):String {
        val items=tasks(value).toMutableList();if(index !in items.indices)return value
        val row=items[index];items[index]=if(row.startsWith("[x] "))"[ ] "+row.drop(4)else "[x] "+row.removePrefix("[ ] ")
        val updated=items.joinToString("\n");return if(updated.length<=250)updated else value
    }
    fun agenda(ctx:Context):List<String> {
        if(ctx.checkSelfPermission(android.Manifest.permission.READ_CALENDAR)!=PackageManager.PERMISSION_GRANTED)return listOf("Allow calendar access")
        return runCatching{
            val now=System.currentTimeMillis();val uri=CalendarContract.Instances.CONTENT_URI.buildUpon().appendPath(now.toString()).appendPath((now+7*86400000L).toString()).build()
            val projection=arrayOf(CalendarContract.Instances.TITLE,CalendarContract.Instances.BEGIN,CalendarContract.Instances.ALL_DAY)
            val result=mutableListOf<String>();ctx.contentResolver.query(uri,projection,null,null,CalendarContract.Instances.BEGIN+" ASC")?.use{cursor->
                while(cursor.moveToNext()&&result.size<5){val stamp=Instant.ofEpochMilli(cursor.getLong(1)).atZone(if(cursor.getInt(2)==1)ZoneOffset.UTC else ZoneId.systemDefault());val fmt=DateTimeFormatter.ofPattern(if(cursor.getInt(2)==1)"EEE · MMM d" else "EEE HH:mm",Locale.getDefault());result.add(stamp.format(fmt)+"  "+(cursor.getString(0)?:"Event").take(80))}
            };result.ifEmpty{listOf("No upcoming events")}
        }.getOrDefault(listOf("Calendar unavailable"))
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
        val action=when(option){"Wi-Fi"->Settings.ACTION_WIFI_SETTINGS;"Bluetooth"->Settings.ACTION_BLUETOOTH_SETTINGS;"Display"->Settings.ACTION_DISPLAY_SETTINGS;"Sound"->Settings.ACTION_SOUND_SETTINGS;"Battery"->Settings.ACTION_BATTERY_SAVER_SETTINGS;"Calendar"->null;else->Settings.ACTION_SETTINGS}
        val i=if(action==null)Intent(Intent.ACTION_VIEW,CalendarContract.CONTENT_URI)else Intent(action)
        return i.takeIf{it.resolveActivity(ctx.packageManager)!=null||action!=null}
    }
    fun rows(c:Canvas,r:RectF,l:CanvasLayer,scale:Float,rows:List<String>,check:Boolean){
        val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=(Color.parseColor(l.color) and 0xffffff) or ((l.opacity*255/100) shl 24);textSize=(l.size*scale).coerceAtMost(r.height()/rows.size.coerceAtLeast(1)*.55f);typeface=Typeface.create("sans-serif",Typeface.NORMAL)}
        val h=r.height()/rows.size.coerceAtLeast(1)
        rows.forEachIndexed{i,row->
            val y=r.top+h*(i+.5f);val done=row.startsWith("[x] ");val x=r.left+4*scale
            if(check){val side=minOf(h*.48f,paint.textSize);val box=RectF(x,y-side/2,x+side,y+side/2);paint.style=Paint.Style.STROKE;paint.strokeWidth=scale.coerceAtLeast(1f);c.drawRoundRect(box,2*scale,2*scale,paint);if(done){c.drawLine(box.left+side*.2f,y,box.left+side*.45f,y+side*.23f,paint);c.drawLine(box.left+side*.45f,y+side*.23f,box.right-side*.12f,y-side*.24f,paint)};paint.style=Paint.Style.FILL}
            val textX=x+if(check)paint.textSize+8*scale else 0f
            paint.isStrikeThruText=check&&done
            val label=if(check)row.removePrefix("[x] ").removePrefix("[ ] ")else row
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
