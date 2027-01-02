package com.l4rxi.monoglass

import android.graphics.*
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.*

/** One calendar event on this phone. All-day events run from midnight to midnight. */
internal class CalendarItem(val title:String,val start:LocalDateTime,val end:LocalDateTime,val allDay:Boolean){
    /** Something that began earlier and is still on counts as today. */
    fun day(today:LocalDate):LocalDate=maxOf(start.toLocalDate(),today)
    fun over(now:LocalDateTime)=if(allDay)end.toLocalDate()<=now.toLocalDate() && start.toLocalDate()<now.toLocalDate() else maxOf(start,end)<=now
}

/** What the sized agendas say, worked out apart from the drawing. */
internal class DayPlan(all:List<CalendarItem>,val now:LocalDateTime,private val full:Boolean,private val locale:Locale=Locale.getDefault()){
    val today:LocalDate=now.toLocalDate()
    /** What is still on or ahead, a day at a time. All-day events follow the timed ones, which are easier to miss. */
    val ahead=all.filterNot{it.over(now)}.sortedWith(compareBy({it.day(today)},{it.allDay},{it.start}))
    val next=ahead.firstOrNull()
    val day=next?.day(today)?:today
    /** Every timed event on the day shown, including those already over. */
    val timed=all.filter{!it.allDay && it.start.toLocalDate()<=day && it.end>day.atStartOfDay() || !it.allDay && it.start.toLocalDate()==day}.sortedBy{it.start}
    val left=ahead.count{it.day(today)==today}

    fun time(t:LocalDateTime):String=t.format(DateTimeFormatter.ofPattern(if(full)"HH:mm" else "h:mm",locale))
    private fun brief(d:LocalDate)=d.dayOfWeek.getDisplayName(TextStyle.SHORT,locale)
    fun name(d:LocalDate)=when(d){today->"Today";today.plusDays(1)->"Tomorrow";else->d.dayOfWeek.getDisplayName(TextStyle.FULL,locale)}
    /** For lists: "1:00" today and "Sun 1:00" later on. */
    fun stamp(e:CalendarItem):String{
        val d=e.day(today)
        val at=if(e.allDay)"All day" else if(e.start.toLocalDate()<d)"Now" else time(e.start)
        return if(d==today)at else if(e.allDay)brief(d) else brief(d)+" "+at
    }
    fun lead(e:CalendarItem)=if(e.allDay)"All day" else if(e.start.toLocalDate()<today)"Now" else time(e.start)
    /** "Until 11:00", or the day when it is not today. */
    fun note(e:CalendarItem,long:Boolean):String{
        val d=e.day(today)
        val last=if(e.allDay)maxOf(e.end.toLocalDate().minusDays(1),e.start.toLocalDate()) else e.end.toLocalDate()
        val until=if(last>d && Duration.between(e.start,e.end).toHours()>=24)"until ${brief(last)}" else if(e.allDay || e.end<=e.start)"" else "until ${time(e.end)}"
        val words=if(d!=today && !long)name(d) else if(d==today && !long && until.isNotEmpty())until else listOf(name(d),until).filter{it.isNotEmpty()}.joinToString(" ")
        return words.replaceFirstChar{it.titlecase(locale)}
    }
    /** "10:30 to 11:00", with the day in front when it is not today. */
    fun range(e:CalendarItem):String{
        val d=e.day(today)
        val hours=if(e.allDay)"all day" else if(e.start.toLocalDate()<d)"until ${time(e.end)}" else if(e.end<=e.start)time(e.start) else "${time(e.start)} to ${time(e.end)}"
        return if(d!=today)name(d)+", "+hours else hours.replaceFirstChar{it.titlecase(locale)}
    }
    fun count()=if(left==0)"Nothing left today" else "$left left today"
    fun hours(t:LocalDateTime)=(Duration.between(day.atStartOfDay(),t).toMinutes()/60f).coerceIn(0f,24f)
    /** The hours a strip covers: most of the day, and more when something falls outside. */
    fun span():IntRange{
        val first=timed.minOfOrNull{floor(hours(it.start)).toInt()}?:8
        val last=timed.maxOfOrNull{ceil(hours(it.end)).toInt()}?:22
        return min(8,first)..max(22,last).coerceAtMost(24)
    }
    /** The hours ahead on the full-size plan, starting at an even hour and covering at least ten. */
    fun ahead():IntRange{
        val shown=timed.filterNot{it.over(now)}
        var from=shown.minOfOrNull{hours(it.start)}?:9f
        if(day==today)from=min(from,hours(now))
        val start=min(14,(from/2).toInt()*2)
        val last=ceil((shown.maxOfOrNull{hours(it.end)}?:0f)/2).toInt()*2
        return start..max(start+10,last).coerceAtMost(24)
    }
    fun hour(h:Int)=if(full)String.format(Locale.ROOT,"%02d:00",h%24) else if(h==12)"Noon" else "${(h+11)%12+1} ${if(h%24<12)"AM" else "PM"}"
}

/** The sized agendas. One drawing holds the whole card, so what belongs together is centered together. */
internal object AgendaArt {
    private val looks=listOf("Next up","List","Day plan")
    fun option(look:String,size:SizeForms.Size)="$look ${size.name}"
    private val options=looks.flatMap{look->SizeForms.Size.entries.map{option(look,it)}}.toSet()
    fun supports(value:String)=value in options

    fun sample(today:LocalDate=LocalDate.now())=listOf(Triple("Coffee with Sam",10.5f,.5f),Triple("Design review",13f,1f),Triple("Dentist",15.5f,.75f),
        Triple("Dinner with Mia",18f,2f),Triple("Movie night",20.5f,2f)).map{(title,at,length)->
            val start=today.atStartOfDay().plusMinutes((at*60).toLong())
            CalendarItem(title,start,start.plusMinutes((length*60).toLong()),false)}

    /** [empty] is the heading and detail to show when there are no events to draw. */
    fun draw(c:Canvas,r:RectF,option:String,plan:DayPlan,empty:Pair<String,String>,ink:Int,grow:Float,plain:Typeface,medium:Typeface,bold:Typeface){
        val size=SizeForms.Size.valueOf(option.substringAfterLast(' '))
        val unit=min(r.width()/size.width,r.height()/size.height)
        if(unit<=0)return
        c.save()
        c.translate(r.left,r.top);c.scale(unit,unit)
        val card=Card(c,r.width()/unit,r.height()/unit,size,plan,ink,grow,plain,medium,bold)
        if(plan.next==null)card.nothing(empty,option.startsWith("List")) else when(option.substringBeforeLast(' ')){"Next up"->card.next(plan.next);"List"->card.list();else->card.day(plan.next)}
        c.restore()
    }

    private fun fade(ink:Int,f:Float)=Color.argb((Color.alpha(ink)*f).toInt(),Color.red(ink),Color.green(ink),Color.blue(ink))

    private class Card(c:Canvas,w:Float,h:Float,size:SizeForms.Size,val plan:DayPlan,val ink:Int,val grow:Float,plain:Typeface,medium:Typeface,bold:Typeface):CardText(c,w,h,size,plain,medium,bold){
        private val soft=fade(ink,.64f)
        private val paper=if(Color.red(ink)>128)Color.rgb(13,13,13) else Color.WHITE
        private fun big(s:String,z:Float)=line(s,z*grow,bold,ink)
        private fun name(s:String,z:Float)=line(s,z*grow,medium,ink)
        private fun quiet(s:String,z:Float)=line(s,z*grow,plain,soft)
        private fun wide(l:Line):Float{set(l,l.size);return p.measureText(l.text)}
        private fun box(left:Float,top:Float,right:Float,bottom:Float,round:Float,color:Int){
            p.style=Paint.Style.FILL;p.color=color;c.drawRoundRect(left,top,right,bottom,round,round,p)}
        private fun rule(x:Float,y:Float,right:Float)=box(x,y-.5f,right,y+.5f,0f,fade(ink,.13f))
        private fun wall(x:Float,y:Float,bottom:Float)=box(x-.5f,y,x+.5f,bottom,0f,fade(ink,.13f))
        /** Titles in a list stay close to one size and shorten instead of shrinking. */
        private fun entry(s:String,z:Float,face:Typeface,color:Int,x:Float,y:Float,room:Float){
            val full=line(s,z*grow,face,color)
            if(wide(full)<=room)return put(full,x,y,room,Paint.Align.LEFT)
            val small=line(s,z*grow*.92f,face,color);set(small,small.size)
            put(line(shorten(s,room),small.size,face,color),x,y,room+2,Paint.Align.LEFT)
        }
        private val date=plan.today.dayOfMonth.toString()
        private fun weekday(short:Boolean)=plan.today.dayOfWeek.getDisplayName(if(short)TextStyle.SHORT else TextStyle.FULL,Locale.getDefault())
        private fun month(short:Boolean)=plan.today.month.getDisplayName(if(short)TextStyle.SHORT else TextStyle.FULL,Locale.getDefault())

        fun nothing(words:Pair<String,String>,dated:Boolean){
            val (head,detail)=when(size){SizeForms.Size.Short->16f to 13f;SizeForms.Size.Square->17f to 14f;SizeForms.Size.Row->20f to 15f;SizeForms.Size.Wide->24f to 17f;else->26f to 18f}
            val tall=if(dated && size==SizeForms.Size.Large)sy(132f) else 0f
            if(tall>0){today(month(false));rule(sx(24f),sy(128f),w-sx(24f))}
            center(tall,h-tall,head*.8f,name(words.first,head),quiet(words.second,detail))
        }

        private fun lead(l:Line,space:Float,top:Float,height:Float,gap:Float,vararg lines:Line){
            val room=(w-sx(32f))*.62f
            val fit=sized(l,room);set(l,fit)
            val shown=line(l.text,fit,l.face,l.color)
            val across=min(room,p.measureText(l.text))
            val left=beside(across,space,top,height,gap,lines.toList())
            put(shown,left,top+height/2,across+1,Paint.Align.LEFT)
        }

        fun next(e:CalendarItem){
            val later=plan.ahead.drop(1)
            val away=e.day(plan.today)!=plan.today
            when(size){
                SizeForms.Size.Short->if(away)center(0f,h,11f,quiet(plan.note(e,false),13f),big(plan.lead(e),38f),name(e.title,15f))
                    else center(0f,h,15f,big(plan.lead(e),46f),name(e.title,16f))
                SizeForms.Size.Square->center(0f,h,19f,quiet(plan.note(e,false),15f),big(plan.lead(e),58f),name(e.title,18f))
                SizeForms.Size.Row->lead(big(plan.lead(e),62f),20f,0f,h,13f,name(e.title,20f),quiet(plan.note(e,false),15f))
                SizeForms.Size.Wide->{
                    val tall=if(later.isEmpty())h else sy(140f)
                    lead(big(plan.lead(e),78f),24f,0f,tall,13f,name(e.title,22f),quiet(plan.note(e,false),16f))
                    later.firstOrNull()?.let{
                        rule(sx(20f),tall,w-sx(20f))
                        val at=name(plan.stamp(it),19f);val title=line(it.title,19*grow,plain,fade(ink,.82f))
                        val room=w-sx(40f)-14-wide(at)
                        val across=min(wide(title),room)
                        val x=(w-wide(at)-14-across)/2;val y=tall+(h-tall)/2
                        put(at,x,y,w,Paint.Align.LEFT)
                        put(title,x+wide(at)+14,y,room,Paint.Align.LEFT)
                    }
                }
                SizeForms.Size.Large->{
                    val rows=later.take(4)
                    val step=sy(42f)
                    val tall=if(rows.isEmpty())h else h-sy(16f)-step*rows.size
                    center(sy(if(rows.isEmpty())0f else 8f),tall-sy(8f),28f,quiet(plan.note(e,true),19f),big(plan.lead(e),118f),name(e.title,26f))
                    val x=sx(40f);val column=(rows.maxOfOrNull{wide(name(plan.stamp(it),19f))}?:0f)+18
                    rows.forEachIndexed{i,it->
                        val y=tall+step*(i+.5f)
                        rule(if(i==0)sx(24f) else x,tall+step*i,w-if(i==0)sx(24f) else x)
                        put(name(plan.stamp(it),19f),x,y,w,Paint.Align.LEFT)
                        entry(it.title,19f,plain,fade(ink,.82f),x+column,y,w-2*x-column)
                    }
                }
            }
        }

        private fun rows(x:Float,y:Float,right:Float,bottom:Float,z:Float,most:Int){
            val shown=plan.ahead.take(most)
            val step=(bottom-y)/most
            val top=y+(bottom-y-step*shown.size)/2
            shown.forEachIndexed{i,e->
                val m=top+step*(i+.5f)
                box(x,m-step*.3f,x+3,m+step*.3f,1.5f,if(i==0)ink else fade(ink,.27f))
                val at=quiet(plan.stamp(e),z*.88f)
                put(at,right,m,right-x,Paint.Align.RIGHT)
                entry(e.title,z,medium,ink,x+13,m,right-x-13-wide(at)-8)
            }
        }
        /** The date beside its names, across the top of the largest size. */
        private fun today(detail:String)=lead(big(date,96f),22f,sy(18f),sy(96f),15f,name(weekday(false),26f),quiet(detail,17f))
        private fun column(x:Float,gap:Float,vararg lines:Line)=stack(x/2,0f,h,x-sx(14f),gap,Paint.Align.CENTER,lines.toList())

        fun list()=when(size){
            SizeForms.Size.Short->rows(sx(14f),sy(10f),w-sx(14f),h-sy(10f),15f,2)
            SizeForms.Size.Square->{
                lead(big(date,40f),10f,sy(10f),sy(48f),9f,name(weekday(true),17f),quiet(month(true),14f))
                rows(sx(14f),sy(66f),w-sx(14f),h-sy(12f),14f,3)
            }
            SizeForms.Size.Row->{
                column(sx(106f),14f,big(date,58f),quiet(weekday(true),16f));wall(sx(106f),sy(22f),h-sy(22f))
                rows(sx(122f),sy(10f),w-sx(16f),h-sy(10f),17f,2)
            }
            SizeForms.Size.Wide->{
                column(sx(130f),16f,big(date,92f),name(weekday(false),18f),quiet(month(false),15f));wall(sx(130f),sy(24f),h-sy(24f))
                rows(sx(148f),sy(14f),w-sx(18f),h-sy(14f),16f,4)
            }
            SizeForms.Size.Large->{today(plan.count());rule(sx(24f),sy(128f),w-sx(24f));rows(sx(24f),sy(136f),w-sx(24f),h-sy(13f),20f,5)}
        }

        /** The day from left to right, with a block for each event and a line for now. */
        private fun strip(x:Float,y:Float,right:Float,tall:Float,z:Float,every:Int,e:CalendarItem){
            val span=plan.span();val a=span.first.toFloat();val b=span.last.toFloat()
            fun at(t:Float)=x+(t-a)/(b-a)*(right-x)
            box(x,y,right,y+tall,5f,fade(ink,.06f))
            // The next event goes on top of anything it overlaps.
            plan.timed.sortedBy{it===e}.forEach{
                val from=at(plan.hours(it.start));val to=max(at(plan.hours(it.end)),from+4)
                box(from,y,min(to,right),y+tall,min(4f,(to-from)/2),if(it===e)ink else if(it.over(plan.now))fade(ink,.15f) else fade(ink,.42f))
            }
            if(plan.day==plan.today && plan.hours(plan.now) in a..b){
                val n=at(plan.hours(plan.now))
                box(n-2.5f,y-5,n+2.5f,y+tall+5,0f,paper)
                box(n-1,y-5,n+1,y+tall+5,1f,ink)
            }
            if(z<=0)return
            var free=x
            for(t in span)if((t-8)%every==0){
                val l=quiet(plan.hour(t),z);val half=wide(l)/2
                val m=at(t.toFloat()).coerceIn(x+half,right-half)
                if(m-half<free)continue
                put(l,m,y+tall+z*1.1f,w,Paint.Align.CENTER)
                free=m+half+8
            }
        }

        fun day(e:CalendarItem)=when(size){
            SizeForms.Size.Short->{center(sy(6f),sy(56f),12f,name(e.title,17f),quiet(plan.range(e),14f));strip(sx(16f),sy(74f),w-sx(16f),sy(20f),0f,8,e)}
            SizeForms.Size.Square->{center(sy(12f),sy(92f),14f,name(e.title,18f),quiet(plan.range(e),15f));strip(sx(16f),sy(114f),w-sx(16f),sy(30f),12f,8,e)}
            SizeForms.Size.Row->{column(sx(158f),14f,name(e.title,18f),quiet(plan.range(e),15f));strip(sx(164f),sy(30f),w-sx(18f),sy(34f),13f,8,e)}
            SizeForms.Size.Wide->{center(sy(14f),sy(90f),18f,name(e.title,26f),quiet(plan.range(e),17f));strip(sx(20f),sy(120f),w-sx(20f),sy(46f),14f,4,e)}
            SizeForms.Size.Large->{
                val whole=plan.ahead.firstOrNull{it.allDay && it.day(plan.today)==plan.day}
                val d=plan.day
                center(sy(12f),sy(66f),14f,name(d.dayOfWeek.getDisplayName(TextStyle.FULL,Locale.getDefault())+" "+d.dayOfMonth,24f),quiet(whole?.let{"All day, "+it.title}?:if(d==plan.today)plan.count() else if(d==plan.today.plusDays(1))"Tomorrow" else d.month.getDisplayName(TextStyle.FULL,Locale.getDefault()),16f))
                hours(sx(20f),sy(98f),w-sx(20f),h-sy(22f),e)
            }
        }

        /** The full-size plan reads from top to bottom. Events at the same time share the width. */
        private fun hours(x:Float,y:Float,right:Float,bottom:Float,e:CalendarItem){
            val span=plan.ahead();val a=span.first.toFloat();val b=span.last.toFloat()
            fun at(t:Float)=y+(t-a)/(b-a)*(bottom-y)
            val left=x+52
            for(t in span)if((t-span.first)%2==0){
                box(left,at(t.toFloat())-.5f,right,at(t.toFloat())+.5f,0f,fade(ink,.1f))
                put(quiet(plan.hour(t),13f),x,at(t.toFloat()),48f,Paint.Align.LEFT)
            }
            class Block(val e:CalendarItem,val top:Float,val end:Float,var lane:Int=0,var lanes:Int=1)
            val least=22f*grow
            val blocks=plan.timed.filterNot{it.over(plan.now)}.map{
                val from=at(plan.hours(it.start).coerceIn(a,b));val to=at(plan.hours(it.end).coerceIn(a,b))
                // A short event near the end of the plan moves up so it stays on the card.
                val top=min(from,bottom+10-least);Block(it,top,max(to,top+least))
            }
            val groups=mutableListOf<MutableList<Block>>()
            blocks.forEach{k->val g=groups.lastOrNull();if(g!=null && k.top<g.maxOf{it.end}-.5f)g+=k else groups+=mutableListOf(k)}
            groups.forEach{g->
                g.forEach{k->k.lane=(0..g.size).first{n->g.takeWhile{it!==k}.none{it.lane==n && it.end>k.top+.5f}}}
                val lanes=g.maxOf{it.lane}+1
                g.forEach{it.lanes=min(3,lanes)}
            }
            blocks.filter{it.lane<it.lanes}.forEach{k->
                val run=(right-left-6)/k.lanes
                val l=left+6+k.lane*run;val r=l+run-if(k.lane<k.lanes-1)4 else 0
                val lit=k.e===e
                box(l,k.top+1,r,k.end-1,6f,paper)
                box(l,k.top+1,r,k.end-1,6f,if(lit)ink else fade(ink,.13f))
                val text=if(lit)paper else ink
                val at=line(plan.stamp(k.e).substringAfter(' '),14*grow,plain,fade(text,.64f))
                val room=r-l-22-if(k.lanes==1)wide(at)+8 else 0f
                val m=min((k.top+k.end)/2,k.top+24)
                entry(k.e.title,15f,medium,text,l+12,m,room)
                if(k.lanes==1)put(at,r-12,m,80f,Paint.Align.RIGHT)
            }
            val n=plan.hours(plan.now)
            if(plan.day==plan.today && n in a..b){
                p.style=Paint.Style.FILL;p.color=ink;c.drawCircle(left,at(n),3.5f,p)
                // Only to the blocks' edge, so it never runs through a title.
                box(left-1,at(n)-.75f,if(blocks.any{at(n) in it.top..it.end})left+6 else right,at(n)+.75f,0f,ink)
            }
        }
    }
}
