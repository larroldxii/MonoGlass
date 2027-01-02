package com.l4rxi.monoglass

import android.graphics.*
import kotlin.math.*

/**
 * The sized checklists. The tasks are the layer's own text, so the look comes from the widget and the size from its box.
 * Each task drawn here also says where it can be tapped.
 */
internal object ListArt {
    class Task(val index:Int,val label:String,val done:Boolean)
    /** Where a tap finishes or reopens a task, in the units of the card it was made for. */
    class Spot(val task:Task,val box:RectF)

    /** The design a checklist uses while it fills its card, or null for the plain list. */
    fun look(p:Preset,l:CanvasLayer)=p.kit.home.sizes.takeIf{it in SizeForms.lists && it!=SizeForms.TASKS && l.kind=="Checklist" && l.width>.999f && l.height>.999f}
    fun tasks(value:String)=UtilityElements.tasks(value).mapIndexed{i,row->Task(i,UtilityElements.taskLabel(row),UtilityElements.checked(row))}
    /** When there is not room for everything, open tasks come before finished ones. The order on the list stays. */
    fun pick(all:List<Task>,room:Int)=all.sortedBy{it.done}.take(room).sortedBy{it.index}
    private fun queue(all:List<Task>)=all.sortedBy{it.done}

    private class Row(val task:Task,val x:Float,val y:Float,val width:Float,val height:Float,val type:Float)
    private fun column(tasks:List<Task>,x:Float,y:Float,width:Float,height:Float,type:Float,most:Int,step:Float=height/most):List<Row>{
        val each=min(step,if(tasks.isEmpty())step else height/tasks.size)
        val top=y+(height-each*tasks.size)/2
        return tasks.mapIndexed{i,t->Row(t,x,top+i*each,width,each,min(type,each*.43f))}
    }
    /** The rows of each design, in dp on the sheet for that size. */
    private fun rows(look:String,size:SizeForms.Size,all:List<Task>):List<Row>{
        val open=queue(all)
        return when(look){
            "Big list"->when(size){
                SizeForms.Size.Short->column(pick(all,2),14f,9f,154f,90f,15.5f,2)
                SizeForms.Size.Square->column(pick(all,4),14f,12f,154f,156f,14.5f,4)
                SizeForms.Size.Row->{
                    val shown=pick(all,4)
                    if(shown.size<=2)column(shown,18f,11f,334f,86f,17f,2)
                    else column(shown.take(2),18f,11f,164f,86f,15f,2)+column(shown.drop(2),198f,11f,160f,86f,15f,2).map{Row(it.task,it.x,if(shown.size==3)11f else it.y,it.width,43f,15f)}
                }
                SizeForms.Size.Wide->column(pick(all,4),22f,16f,326f,185f,19f,4)
                SizeForms.Size.Large->column(all,24f,20f,322f,394f,23f,6)
            }
            RING->when(size){
                SizeForms.Size.Row->column(open.take(2),118f,11f,236f,86f,17f,2)
                SizeForms.Size.Wide->column(open.take(4),178f,20f,178f,177f,17f,4)
                SizeForms.Size.Large->column(open.take(4),40f,208f,300f,208f,20f,4)
                else->emptyList()
            }
            else->if(size==SizeForms.Size.Large && open.firstOrNull()?.done==false)column(open.drop(1).take(3),40f,300f,300f,120f,18f,3) else emptyList()
        }
    }
    /** The large task of One thing takes the whole card above its progress. */
    private fun main(size:SizeForms.Size)=when(size){
        SizeForms.Size.Short->RectF(0f,0f,180f,68f);SizeForms.Size.Square->RectF(0f,0f,180f,122f);SizeForms.Size.Row->RectF(0f,0f,284f,108f)
        SizeForms.Size.Wide->RectF(0f,0f,370f,138f);else->RectF(0f,0f,370f,230f)}

    fun spots(look:String,value:String,w:Float,h:Float,scale:Float):List<Spot>{
        val size=SizeForms.size((w/scale).roundToInt(),(h/scale).roundToInt())
        val sx=w/size.width;val sy=h/size.height
        fun place(l:Float,t:Float,r:Float,b:Float)=RectF(l*sx,t*sy,r*sx,b*sy)
        val all=tasks(value)
        val lead=if(look==ONE)all.firstOrNull{!it.done}?.let{Spot(it,main(size).let{b->place(b.left,b.top,b.right,b.bottom)})} else null
        return listOfNotNull(lead)+rows(look,size,all).map{Spot(it.task,place(it.x-8,it.y,it.x+it.width+4,it.y+it.height))}
    }
    const val ONE="One thing"
    /** "Ring" alone is a battery design. */
    const val RING="Ring tasks"

    fun speech(value:String):String{
        val all=tasks(value)
        if(all.isEmpty())return "No tasks yet"
        val done=all.count{it.done}
        return if(done==all.size)"All ${all.size} tasks done" else "$done of ${all.size} tasks done"
    }

    private fun fade(ink:Int,f:Float)=Color.argb((Color.alpha(ink)*f).toInt(),Color.red(ink),Color.green(ink),Color.blue(ink))

    fun draw(c:Canvas,r:RectF,look:String,value:String,ink:Int,grow:Float,scale:Float,plain:Typeface,medium:Typeface,bold:Typeface){
        val size=SizeForms.size((r.width()/scale).roundToInt(),(r.height()/scale).roundToInt())
        val unit=min(r.width()/size.width,r.height()/size.height)
        if(unit<=0)return
        c.save()
        c.translate(r.left,r.top);c.scale(unit,unit)
        Card(c,r.width()/unit,r.height()/unit,size,ink,grow,plain,medium,bold).draw(look,tasks(value))
        c.restore()
    }

    private class Card(c:Canvas,w:Float,h:Float,size:SizeForms.Size,val ink:Int,val grow:Float,plain:Typeface,medium:Typeface,bold:Typeface):CardText(c,w,h,size,plain,medium,bold){
        private val soft=fade(ink,.64f)
        private val paper=if(Color.red(ink)>128)Color.rgb(13,13,13) else Color.WHITE
        private fun big(s:String,z:Float)=line(s,z*grow,bold,ink)
        private fun name(s:String,z:Float)=line(s,z*grow,medium,ink)
        private fun quiet(s:String,z:Float)=line(s,z*grow,plain,soft)

        private fun check(x:Float,y:Float,side:Float,on:Boolean){
            val b=RectF(x,y-side/2,x+side,y+side/2)
            p.style=Paint.Style.FILL
            if(!on){
                p.style=Paint.Style.STROKE;p.strokeWidth=max(1.4f,side*.075f);p.color=fade(ink,.55f)
                b.inset(p.strokeWidth/2,p.strokeWidth/2);c.drawRoundRect(b,side*.27f,side*.27f,p);p.style=Paint.Style.FILL
                return
            }
            p.color=ink;c.drawRoundRect(b,side*.28f,side*.28f,p)
            tick(b,paper,.135f)
        }
        private fun tick(b:RectF,color:Int,weight:Float){
            val s=b.width()
            p.style=Paint.Style.STROKE;p.strokeCap=Paint.Cap.ROUND;p.strokeJoin=Paint.Join.ROUND;p.strokeWidth=s*weight;p.color=color
            c.drawPath(Path().apply{moveTo(b.left+s*.27f,b.top+s*.52f);lineTo(b.left+s*.43f,b.top+s*.68f);lineTo(b.left+s*.74f,b.top+s*.34f)},p)
            p.style=Paint.Style.FILL
        }
        private fun entry(row:Row){
            val z=row.type*grow.coerceAtMost(1.15f);val side=row.type*1.25f
            val x=sx(row.x);val y=sy(row.y+row.height/2)
            check(x,y,side,row.task.done)
            val left=x+side+row.type*.7f
            val color=if(row.task.done)fade(ink,.45f) else ink
            val full=line(row.task.label,z,plain,color)
            val room=sx(row.x+row.width)-left
            set(full,z)
            val fit=if(p.measureText(full.text)<=room)z else z*.94f
            set(full,fit);val text=shorten(row.task.label,room)
            val wide=p.measureText(text)
            put(line(text,fit,plain,color),left,y,room+2,Paint.Align.LEFT)
            if(row.task.done){p.color=color;c.drawRect(left,y-.5f,left+wide,y+.7f,p)}
        }
        private fun ring(x:Float,y:Float,d:Float,stroke:Float,part:Float){
            val b=RectF(x-(d-stroke)/2,y-(d-stroke)/2,x+(d-stroke)/2,y+(d-stroke)/2)
            p.style=Paint.Style.STROKE;p.strokeCap=Paint.Cap.ROUND;p.strokeWidth=stroke
            p.color=fade(ink,.13f);c.drawOval(b,p)
            p.color=ink;if(part>0)c.drawArc(b,-90f,360*part,false,p)
            p.style=Paint.Style.FILL
        }
        private fun segments(x:Float,y:Float,width:Float,tall:Float,gap:Float,total:Int,done:Int){
            val each=(width-gap*(total-1))/total
            repeat(total){i->p.color=if(i<done)ink else fade(ink,.15f);c.drawRoundRect(x+i*(each+gap),y,x+i*(each+gap)+each,y+tall,tall/2,tall/2,p)}
        }
        /** A task in one large line, or two when it is long. */
        private fun headline(text:String,z:Float):List<Line>{
            val room=w-sx(28f)
            val l=name(text,z);set(l,l.size)
            val cuts=text.indices.filter{text[it]==' '}
            if(p.measureText(text)<=room || cuts.isEmpty())return listOf(l)
            val cut=cuts.minBy{max(p.measureText(text.substring(0,it)),p.measureText(text.substring(it+1)))}
            val parts=listOf(text.substring(0,cut),text.substring(cut+1))
            val need=parts.maxOf{p.measureText(it)}
            val fit=z*min(1f,max(.5f,.97f*room/need))
            return parts.map{name(it,fit)}
        }

        fun draw(look:String,all:List<Task>){
            val done=all.count{it.done};val left=all.size-done
            if(all.isEmpty()){
                val (z,y)=when(size){SizeForms.Size.Short->17f to 13f;SizeForms.Size.Square->18f to 14f;SizeForms.Size.Row->20f to 15f;else->25f to 17f}
                return center(0f,h,z*.8f,name("Add your tasks",z),quiet("Tap to write a list",y))
            }
            rows(look,size,all).forEach(::entry)
            val count="$done of ${all.size} done"
            when(look){
                RING->{
                    val (at,d)=when(size){SizeForms.Size.Short->(52f to 54f) to 72f;SizeForms.Size.Square->(90f to 90f) to 140f;SizeForms.Size.Row->(56f to 54f) to 76f
                        SizeForms.Size.Wide->(86f to 108.5f) to 132f;else->(185f to 104f) to 164f}
                    val x=sx(at.first);val y=sy(at.second)
                    ring(x,y,d,d*(if(d<100)0.11f else .093f),done.toFloat()/all.size)
                    if(left==0)tick(RectF(x-d*.25f,y-d*.25f,x+d*.25f,y+d*.25f),ink,.12f)
                    else if(d<100)put(big(left.toString(),d*.42f),x,y,d*.6f,Paint.Align.CENTER)
                    else stack(x,y-d/2,d,d*.68f,d*.09f,Paint.Align.CENTER,listOf(big(left.toString(),d*.415f),quiet("left",d*.112f)))
                    if(size==SizeForms.Size.Short)stack(sx(136f),0f,h,sx(78f),12f,Paint.Align.CENTER,if(left==0)listOf(name("All done",17f)) else listOf(name("$done of ${all.size}",18f),quiet("done",15f)))
                }
                ONE->{
                    val next=all.firstOrNull{!it.done}
                    val then=queue(all).drop(1).firstOrNull{!it.done}
                    val title=next?.label?:"All done"
                    if(size==SizeForms.Size.Row){
                        check(sx(24f),h/2,40f,next==null)
                        val lines=listOfNotNull(name(title,24f),(if(next==null)null else then)?.let{quiet("Then: "+it.label,15f)})
                        stack(sx(80f),0f,h,sx(196f),13f,Paint.Align.LEFT,wrapped(lines,sx(196f)))
                        stack(sx(324f),0f,h,sx(72f),11f,Paint.Align.CENTER,listOf(name("$done/${all.size}",24f),quiet("done",14f)))
                        return
                    }
                    val (top,tall,z)=when(size){SizeForms.Size.Short->Triple(8f,60f,20f);SizeForms.Size.Square->Triple(14f,100f,30f);SizeForms.Size.Wide->Triple(16f,116f,40f)
                        else->if(next==null)Triple(24f,300f,56f) else Triple(20f,208f,56f)}
                    val lines=headline(title,z)
                    val also=if(size==SizeForms.Size.Wide && lines.size==1 && then!=null && next!=null)listOf(quiet("Then: "+then.label,17f)) else if(size==SizeForms.Size.Large && next!=null)listOf(quiet("Next",18f)) else emptyList()
                    center(sy(top),sy(tall),max(if(size==SizeForms.Size.Large)22f else 0f,lines.first().size*(if(lines.size>1).43f else .5f)),*(if(size==SizeForms.Size.Large)also+lines else lines+also).toTypedArray())
                    when(size){
                        SizeForms.Size.Short->segments(sx(20f),sy(76f),w-sx(40f),6f,6f,all.size,done)
                        SizeForms.Size.Square->{segments(sx(20f),sy(130f),w-sx(40f),7f,5f,all.size,done);put(quiet(count,14f),w/2,sy(156f),w,Paint.Align.CENTER)}
                        SizeForms.Size.Wide->{segments(sx(24f),sy(148f),w-sx(48f),9f,7f,all.size,done);put(quiet(count,16f),w/2,sy(182f),w,Paint.Align.CENTER)}
                        else->{val y=if(next==null)340f else 240f;segments(sx(24f),sy(y),w-sx(48f),10f,7f,all.size,done);put(quiet(count,16f),w/2,sy(y+34),w,Paint.Align.CENTER)}
                    }
                }
            }
        }
    }
}
