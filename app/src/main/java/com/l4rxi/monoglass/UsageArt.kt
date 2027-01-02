package com.l4rxi.monoglass

import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.graphics.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.*

/** The sized screen time layouts. [SizeForms] names the look and size in the reading's option. */
internal object UsageArt {
    private const val TOTAL="Total"
    private const val APPS="Apps"
    /** Saved under its own name, since a clock design is already called Week. */
    const val WEEK="Screen week"
    fun option(look:String,size:SizeForms.Size)="$look ${size.name}"
    private val options=listOf(TOTAL,APPS,WEEK).flatMap{look->SizeForms.Size.entries.map{option(look,it)}}.toSet()
    fun supports(option:String)=option in options

    /** [icon] draws into a square, or is null for the sample, which names one of the app's own glyphs. */
    class App(val name:String,val minutes:Int,val glyph:String="",val icon:((Canvas,RectF)->Unit)?=null)
    /** Minutes per day for a week that ends today, with null where the phone kept nothing. */
    class Use(val week:List<Int?>,val apps:List<App>,val today:LocalDate){
        val total get()=week.last()?:0
        val yesterday get()=week[week.size-2]
        /** Of the days before today, which are complete. */
        val average get()=week.dropLast(1).filterNotNull().let{if(it.isEmpty())null else it.sum()/it.size}
    }

    fun sample(today:LocalDate)=Use(listOf(201,246,188,273,232,251,222),
        listOf(App("Videos",72,"Play"),App("Mail",48,"Mail"),App("Search",41,"Search"),App("Music",26,"Music"),App("Photos",15,"Image")),today)

    /** Adds up daily records by the day they began. A record can start moments before its midnight. */
    fun days(records:List<Pair<Long,Long>>,today:LocalDate,zone:ZoneId):List<Int?>{
        val sums=records.groupBy({Instant.ofEpochMilli(it.first+1800000).atZone(zone).toLocalDate()},{it.second}).mapValues{it.value.sum()}
        return List(7){sums[today.minusDays(6L-it)]?.let{ms->(ms/60000).toInt().coerceAtMost(1440)}?.takeIf{it>0}}
    }

    fun read(ctx:Context,today:LocalDate=LocalDate.now(),zone:ZoneId=ZoneId.systemDefault()):Use?=runCatching{
        val manager=requireNotNull(ctx.getSystemService(UsageStatsManager::class.java))
        val now=System.currentTimeMillis()
        fun start(day:LocalDate)=day.atStartOfDay(zone).toInstant().toEpochMilli()
        // The same total as the classic reading.
        val current=manager.queryAndAggregateUsageStats(start(today),now).mapValues{it.value.totalTimeInForeground}
        val past=manager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY,start(today.minusDays(6)),now).orEmpty().map{it.firstTimeStamp to it.totalTimeInForeground}
        val pm=ctx.packageManager
        val home=pm.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),0)?.activityInfo?.packageName
        val apps=current.entries.filter{it.value>=60000 && it.key!=home}.sortedByDescending{it.value}.asSequence()
            .filter{pm.getLaunchIntentForPackage(it.key)!=null}.take(5).map{(app,time)->
                val picture=IconPacks.system(ctx,app)
                App(runCatching{pm.getApplicationLabel(pm.getApplicationInfo(app,0)).toString()}.getOrDefault(app),(time/60000).toInt()){c,box->
                    picture?.let{AppPicks.original(c,box,it,255)}}
            }.toList()
        Use(days(past,today,zone).dropLast(1)+(current.values.sum()/60000).toInt(),apps,today)
    }.getOrNull()

    fun time(minutes:Int)=if(minutes<60)"${minutes}m" else "${minutes/60}h ${minutes%60}m"
    fun compared(use:Use):String{
        val before=use.yesterday?:return "Today"
        val gap=use.total-before
        return if(gap==0)"Same as yesterday" else time(abs(gap))+(if(gap<0)" less" else " more")+" than yesterday"
    }

    private fun fade(ink:Int,f:Float)=Color.argb((Color.alpha(ink)*f).toInt(),Color.red(ink),Color.green(ink),Color.blue(ink))

    fun draw(c:Canvas,r:RectF,option:String,use:Use,title:String,ink:Int,plain:Typeface,medium:Typeface,bold:Typeface){
        val size=SizeForms.Size.valueOf(option.substringAfterLast(' '))
        val unit=min(r.width()/size.width,r.height()/size.height)
        if(unit<=0)return
        c.save();c.translate(r.left,r.top);c.scale(unit,unit)
        val card=Card(c,r.width()/unit,r.height()/unit,size,use,title,ink,plain,medium,bold)
        when(option.substringBeforeLast(' ')){TOTAL->card.total();APPS->card.apps();else->card.week()}
        c.restore()
    }

    private class Card(c:Canvas,w:Float,h:Float,size:SizeForms.Size,val use:Use,val title:String,val ink:Int,plain:Typeface,medium:Typeface,bold:Typeface):CardText(c,w,h,size,plain,medium,bold){
        private val soft=fade(ink,.64f)
        private val track=fade(ink,.15f)

        /** Hours and minutes with small letters after them. Draws when [x] is given, and returns the width. */
        private fun amount(minutes:Int,z:Float,x:Float?=null,middle:Float=0f):Float{
            val parts=buildList{if(minutes>=60){add((minutes/60).toString() to "h")};add((minutes%60).toString() to "m")}
            p.style=Paint.Style.FILL;p.typeface=bold;p.color=ink;p.textAlign=Paint.Align.LEFT
            var at=0f
            parts.forEachIndexed{i,(number,letter)->
                if(i>0)at+=z*.14f
                p.textSize=z;p.letterSpacing=-.03f
                if(x!=null)c.drawText(number,x+at,middle+z*.35f,p)
                at+=p.measureText(number)+z*.03f
                p.textSize=z*.5f;p.letterSpacing=0f
                if(x!=null)c.drawText(letter,x+at,middle+z*.35f,p)
                at+=p.measureText(letter)
            }
            return at
        }
        /** The time and its words, centered as one group. [lead] goes above the time. */
        private fun group(x:Float,top:Float,height:Float,room:Float,z:Float,gap:Float,lead:Line?,vararg under:Line){
            val fit=min(z,z*room/amount(use.total,z))
            val above=lead?.let{sized(it,room)*.7f+gap}?:0f
            val below=under.map{sized(it,room)*.7f+gap}
            var y=top+(height-above-fit*.7f-below.sum())/2
            if(lead!=null){put(lead,x,y+(above-gap)/2,room,Paint.Align.CENTER);y+=above}
            amount(use.total,fit,x-amount(use.total,fit)/2,y+fit*.35f);y+=fit*.7f
            under.forEachIndexed{i,l->put(l,x,y+gap+(below[i]-gap)/2,room,Paint.Align.CENTER);y+=below[i]}
        }
        private fun bar(x:Float,y:Float,width:Float,tall:Float,share:Float,color:Int){
            p.style=Paint.Style.FILL;p.color=color
            c.drawRoundRect(x,y-tall/2,x+max(tall,width*share.coerceIn(0f,1f)),y+tall/2,tall/2,tall/2,p)
        }

        fun total(){
            val change=compared(use)
            when(size){
                SizeForms.Size.Short->group(w/2,0f,h,w-28,52f,14f,null,line(title,15f,plain,soft))
                SizeForms.Size.Square->group(w/2,0f,h,w-24,54f,18f,line(title,16f,medium,ink),line(change,13f,plain,soft))
                SizeForms.Size.Row->{
                    val left=sx(216f)
                    group(left/2+sx(3f),0f,h,left-sx(30f),66f,0f,null)
                    val cut=change.indexOf(" than ")
                    val words=if(cut>0)listOf(change.take(cut+5),change.drop(cut+6)) else listOf(change)
                    stack((left+w-sx(14f))/2,0f,h,w-left-sx(14f),9f,Paint.Align.CENTER,listOf(line(title,18f,medium,ink))+words.map{line(it,14f,plain,soft)})
                }
                SizeForms.Size.Wide->group(w/2,0f,h,w-48,100f,23f,line(title,20f,medium,ink),line(change,16f,plain,soft))
                SizeForms.Size.Large->{
                    val before=use.yesterday
                    group(w/2,if(before==null)0f else sy(22f),if(before==null)h else sy(236f),w-48,112f,27f,line(title,24f,medium,ink),line(change,18f,plain,soft))
                    if(before!=null){
                        val most=max(1,max(use.total,before)).toFloat();val x=sx(28f);val wide=w-x*2
                        for((i,part) in listOf("Today" to use.total,"Yesterday" to before).withIndex()){
                            val y=sy(300f+i*58);val color=if(i==0)ink else soft
                            put(line(part.first,17f,medium,color),x,y,wide*.6f,Paint.Align.LEFT)
                            put(line(time(part.second),17f,medium,color),w-x,y,wide*.4f,Paint.Align.RIGHT)
                            bar(x,y+21,wide,10f,part.second/most,if(i==0)ink else fade(ink,.28f))
                        }
                    }
                }
            }
        }

        private fun icon(app:App,x:Float,y:Float,side:Float){
            val box=RectF(x-side/2,y-side/2,x+side/2,y+side/2)
            if(app.icon!=null)app.icon.invoke(c,box) else FlatArt.tile(c,box,ink){inner,tint->FlatArt.glyph(c,inner,app.glyph,tint)}
        }
        private fun list(x:Float,wide:Float,first:Float,step:Float,most:Int,side:Float,z:Float,tall:Float){
            val shown=use.apps.take(most)
            val top=first+(most-shown.size)*step/2
            shown.forEachIndexed{i,app->
                val y=top+i*step;val left=x+side+10;val room=wide-side-10
                icon(app,x+side/2,y,side)
                val said=line(time(app.minutes),z,medium,ink)
                set(said,z);val used=p.measureText(said.text)
                put(said,x+wide,y-z*.55f,room,Paint.Align.RIGHT)
                put(line(app.name,z,medium,ink),left,y-z*.55f,room-used-8,Paint.Align.LEFT)
                bar(left,y+z*.7f,room,tall,1f,track)
                bar(left,y+z*.7f,room,tall,app.minutes/use.apps.first().minutes.toFloat().coerceAtLeast(1f),ink)
            }
        }
        private fun strip(most:Int,step:Float,side:Float,z:Float){
            val shown=use.apps.take(most)
            shown.forEachIndexed{i,app->
                val x=w/2+(i-(shown.size-1)/2f)*sx(step)
                icon(app,x,h/2-z*.85f,side)
                put(line(time(app.minutes),z,medium,ink),x,h/2+side/2+z*.35f,sx(step)-4,Paint.Align.CENTER)
            }
        }
        fun apps(){
            if(use.apps.isEmpty()){
                // Early in the day there may be no app to list yet.
                group(w/2,0f,h,w-28,if(size==SizeForms.Size.Short || size==SizeForms.Size.Row || size==SizeForms.Size.Square)52f else 84f,14f,null,line(title,16f,plain,soft))
                return
            }
            when(size){
                SizeForms.Size.Short->strip(3,54f,44f,13f)
                SizeForms.Size.Row->strip(5,68.5f,46f,14f)
                SizeForms.Size.Square->list(sx(14f),w-sx(28f),sy(38f),sy(52f),3,34f,13f,5f)
                SizeForms.Size.Wide->{
                    group(sx(74f),0f,h,sx(116f),42f,13f,null,line(title,15f,plain,soft))
                    list(sx(150f),sx(200f),sy(46f),sy(62f),3,40f,15f,6f)
                }
                SizeForms.Size.Large->{
                    group(w/2,sy(18f),sy(110f),w-48,72f,17f,null,line(title,18f,plain,soft))
                    list(sx(24f),w-sx(48f),sy(166f),sy(58f),5,42f,17f,6f)
                }
            }
        }

        private fun bars(x:Float,y:Float,wide:Float,tall:Float,z:Float,space:Float){
            val each=(wide-space*6)/7
            val most=max(1,use.week.maxOf{it?:0}).toFloat()
            use.week.forEachIndexed{i,minutes->
                val left=x+i*(each+space);val today=i==6
                val high=max(min(each,4f),tall*(minutes?:0)/most)
                p.style=Paint.Style.FILL;p.color=if(today)ink else fade(ink,if(minutes==null).1f else .21f)
                val round=min(min(each,high)/2,7f)
                c.drawRoundRect(left,y+tall-high,left+each,y+tall,round,round,p)
                val name=use.today.minusDays(6L-i).dayOfWeek.getDisplayName(TextStyle.NARROW,Locale.getDefault())
                put(line(name,z,if(today)medium else plain,if(today)ink else soft),left+each/2,y+tall+z*1.05f,each+space,Paint.Align.CENTER)
            }
        }
        fun week(){
            val today=line("Today",if(size==SizeForms.Size.Large)20f else if(size==SizeForms.Size.Wide)16f else if(size==SizeForms.Size.Row)15f else 13f,if(size==SizeForms.Size.Large)medium else plain,if(size==SizeForms.Size.Large)ink else soft)
            val usual=use.average?.let{line("Average "+time(it),if(size==SizeForms.Size.Large)16f else 14f,plain,soft)}
            val under=if(size==SizeForms.Size.Large || size==SizeForms.Size.Wide)listOfNotNull(today,usual) else listOf(today)
            when(size){
                SizeForms.Size.Short->{group(sx(50f),0f,h,sx(76f),30f,10f,null,*under.toTypedArray());bars(sx(95f),sy(21f),sx(72f),sy(52f),10f,4f)}
                SizeForms.Size.Square->{group(w/2,sy(8f),sy(68f),w-28,40f,9f,null,*under.toTypedArray());bars(sx(18f),sy(84f),w-sx(36f),sy(62f),12f,7f)}
                SizeForms.Size.Row->{group(sx(88f),0f,h,sx(140f),48f,13f,null,*under.toTypedArray());bars(sx(176f),sy(18f),sx(172f),sy(56f),12f,9f)}
                SizeForms.Size.Wide->{group(sx(84f),0f,h,sx(130f),46f,12f,null,*under.toTypedArray());bars(sx(166f),sy(28f),sx(182f),sy(136f),14f,10f)}
                SizeForms.Size.Large->{group(w/2,sy(14f),sy(142f),w-48,86f,17f,null,*under.toTypedArray());bars(sx(30f),sy(186f),w-sx(60f),sy(190f),17f,16f)}
            }
        }
    }
}
