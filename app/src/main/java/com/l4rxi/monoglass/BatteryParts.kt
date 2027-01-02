package com.l4rxi.monoglass

import android.content.Context
import android.graphics.*
import android.os.BatteryManager
import kotlin.math.*

/** What the sized battery layouts draw besides their text layers: the charge itself, and other readings beside it. */
internal object BatteryParts {
    const val LINE="Charge line"
    const val RING="Charge ring"
    const val CELLS="Charge cells"
    /** These show the chosen Bluetooth accessory when it has a reading, and the phone's own numbers otherwise. */
    const val LIST="Detail list"
    const val SECOND="Second ring"
    const val FACT="Second fact"
    const val TRIO="Ring row"
    /** Plain wording for status and temperature. */
    const val PLAIN="Plain"
    /** The charge and its status in one line. */
    const val LEVEL="Level line"
    /** For the system monitor: one reading as a filling column, all three as nested rings, and a list of facts. */
    const val TANK="Tank"
    const val NEST="Nested rings"
    const val FACTS="System facts"
    private val charge=setOf(LINE,RING,CELLS)
    /** Drawings of a single reading, which a System info layer names in its option. */
    val gauges=setOf(LINE,RING,TANK)
    val extras=setOf(LIST,SECOND,FACT,TRIO,NEST,FACTS)
    val charts=charge+extras

    class Extra(val name:String,val value:String,val part:Float?,val short:String=name)

    private fun percent(name:String,part:Float?,short:String=name)=Extra(name,part?.let{"${(it*100).roundToInt()}%"}?:"—",part,short)
    private fun accessory(c:Context,sample:Boolean):Extra? {
        if(sample)return percent("Headphones",.64f,"Buds")
        val level=AccessoryBattery.level(c)?:return null
        return if(AccessoryBattery.audio(c))percent("Headphones",level/100f,"Buds") else percent("Accessory",level/100f,"Device")
    }
    private fun storage(c:Context,sample:Boolean,source:String)=
        (if(sample)GallerySamples.levels[source] else null)?:AdvancedElements.fraction(c,source,null)
    fun rings(c:Context,sample:Boolean)=listOfNotNull(accessory(c,sample),
        percent("Memory",storage(c,sample,"RAM used")),percent("Storage",storage(c,sample,"Storage used")))
    /** Always four rows. Readings that need a permission or an accessory give way to ones that don't. */
    fun rows(c:Context,sample:Boolean):List<Extra>{
        val rest=rings(c,sample)
        val headphones=rest.firstOrNull{it.name !in listOf("Memory","Storage")}
        return listOfNotNull(
            Extra("Temperature",temperature(c,sample),null),headphones,
            if(sample)Extra("Screen time","2h 14m",null) else if(UtilityElements.hasUsage(c))Extra("Screen time",UtilityElements.usage(c),null) else null,
            Extra("Since restart",if(sample)"3d 4h" else uptime(android.os.SystemClock.elapsedRealtime()),null)
        ).plus(rest.filter{it!==headphones}).take(4)
    }
    fun facts(c:Context,sample:Boolean)=listOf(Extra("Temperature",temperature(c,sample),null),
        Extra("Network",if(sample)"Wi-Fi" else UtilityElements.network(c).let{if(it.endsWith("No internet"))"No internet" else it.substringBefore(" · ")},null),
        Extra("Since restart",if(sample)"3d 4h" else uptime(android.os.SystemClock.elapsedRealtime()),null))
    private fun gauge(c:Context,source:String,sample:Boolean)=percent(title(source),storage(c,sample,source))
    fun reading(c:Context,source:String,sample:Boolean)=gauge(c,source,sample).value
    private val sources=listOf("Battery","RAM used","Storage used")
    /** "5.5 of 12 GB". Small amounts keep one decimal. */
    fun amount(used:Long,total:Long,unit:Long):String{
        fun show(n:Long)=(n.toDouble()/unit).let{v->if(v<9.95 && v.roundToInt().toDouble()!=v)String.format(java.util.Locale.ROOT,"%.1f",v).removeSuffix(".0") else v.roundToInt().toString()}
        return show(used)+" of "+show(total)+" GB"
    }
    fun uptime(ms:Long):String{
        val hours=ms/3600000
        return if(hours>=24)"${hours/24}d ${hours%24}h" else "${hours}h ${ms/60000%60}m"
    }
    private fun temperature(c:Context,sample:Boolean):String{
        val celsius=if(sample)29.0 else AdvancedElements.temperature(c)?:return "—"
        return Units.current(c).degrees(celsius)
    }
    /** Null leaves the layer's usual wording, which its own options or taps may have changed. */
    fun plain(c:Context,option:String,sample:Boolean):String?=when(option){
        "Battery temperature"->temperature(c,sample)
        "Charging status"->if(sample)"On battery" else AdvancedElements.system(c,option).let{if(it=="Discharging")"On battery" else it}
        "RAM used"->if(sample)"5.5 of 12 GB" else AdvancedElements.memory(c)?.takeIf{it.second>0}?.let{amount(it.first,it.second,1L shl 30)}?:"—"
        "Storage used"->if(sample)"156 of 256 GB" else AdvancedElements.storage(c)?.takeIf{it.second>0}?.let{amount(it.first,it.second,1_000_000_000L)}?:"—"
        else->null
    }
    fun title(option:String)=when(option){"Charging status"->"Status";"Battery temperature"->"Temperature";"RAM used"->"Memory";"Storage used"->"Storage";else->option}
    fun charging(c:Context)=c.getSystemService(BatteryManager::class.java)?.isCharging==true

    fun describe(c:Context,kind:String,source:String="")=when(kind){
        in gauges->listOf(gauge(c,source,false))
        NEST->sources.map{gauge(c,it,false)}
        FACTS->facts(c,false)
        LIST->rows(c,false)
        TRIO->rings(c,false)
        in extras->rings(c,false).take(1)
        else->emptyList()
    }.joinToString(". "){it.name+" "+it.value}

    fun draw(ctx:Context,c:Canvas,r:RectF,kind:String,ink:Int,sample:Boolean,align:String,plain:Typeface,medium:Typeface,bold:Typeface,scale:Float,source:String="Battery"){
        val p=Paint(Paint.ANTI_ALIAS_FLAG)
        fun fade(f:Float)=Color.argb((Color.alpha(ink)*f).toInt().coerceIn(0,255),Color.red(ink),Color.green(ink),Color.blue(ink))
        val track=fade(.13f);val soft=fade(.64f)
        val level=storage(ctx,sample,source)
        fun label(s:String,x:Float,y:Float,size:Float,color:Int,face:Typeface,align:Paint.Align,room:Float=Float.MAX_VALUE){
            p.style=Paint.Style.FILL;p.typeface=face;p.textSize=size;p.color=color;p.textAlign=align
            val need=p.measureText(s)
            if(need>room)p.textSize=size*room/need
            c.drawText(s,x,y-(p.ascent()+p.descent())/2,p)
        }
        fun ring(x:Float,y:Float,d:Float,stroke:Float,part:Float?){
            val box=RectF(x-(d-stroke)/2,y-(d-stroke)/2,x+(d-stroke)/2,y+(d-stroke)/2)
            p.style=Paint.Style.STROKE;p.strokeWidth=stroke;p.strokeCap=Paint.Cap.ROUND
            p.color=track;c.drawOval(box,p)
            p.color=ink;if(part!=null && part>0)c.drawArc(box,-90f,360*part,false,p)
            p.style=Paint.Style.FILL
        }
        when(kind){
            LINE->{
                val round=r.height()/2
                p.color=track;c.drawRoundRect(r,round,round,p)
                // Never shorter than its own round ends, so a nearly empty phone still shows a dot.
                p.color=ink;if(level!=null && level>0)c.drawRoundRect(r.left,r.top,r.left+max(r.width()*level,r.height()),r.bottom,round,round,p)
            }
            RING->{
                val d=min(r.width(),r.height())
                ring(r.centerX(),r.centerY(),d,d*(if(d<100*scale).11f else .078f),level)
            }
            CELLS->{
                val stacked=r.height()>r.width()*.7f
                val n=if(!stacked && r.width()>=300*scale)20 else 10
                val run=if(stacked)r.height() else r.width()
                val step=run/n
                val gap=min(step*.27f,7*scale)
                repeat(n){i->
                    val cell=if(stacked)RectF(r.left,r.bottom-(i+1)*step+gap/2,r.right,r.bottom-i*step-gap/2)
                        else RectF(r.left+i*step+gap/2,r.top,r.left+(i+1)*step-gap/2,r.bottom)
                    val part=(((level?:0f)*n-i).coerceIn(0f,1f)*20).roundToInt()/20f
                    p.color=fade(if(part==1f)1f else if(part==0f).13f else .25f+.4f*part)
                    val round=min(min(cell.width(),cell.height())*.36f,8*scale)
                    c.drawRoundRect(cell,round,round,p)
                }
            }
            TANK->{
                val round=min(8*scale,r.width()*.4f)
                p.color=track;c.drawRoundRect(r,round,round,p)
                // At least as tall as its rounded corners, so a low reading still shows.
                p.color=ink;if(level!=null && level>0)c.drawRoundRect(r.left,r.bottom-max(r.height()*level,2*round).coerceAtMost(r.height()),r.right,r.bottom,round,round,p)
            }
            NEST->{
                val d=min(r.width(),r.height())
                val large=d>=210*scale
                val stroke=d*(if(large).072f else .081f);val step=d*(if(large).195f else .216f)
                sources.forEachIndexed{i,s->ring(r.centerX(),r.centerY(),d-i*step,stroke,storage(ctx,sample,s))}
            }
            LIST,FACTS->{
                val shown=(if(kind==FACTS)facts(ctx,sample) else rows(ctx,sample)).take((r.height()/(30*scale)).toInt().coerceIn(1,4))
                val step=min(r.height()/shown.size,46*scale)
                val size=min(step*.4f,r.width()*.052f)
                shown.forEachIndexed{i,row->
                    val y=r.top+(i+.5f)*step
                    label(row.name,r.left,y,size,soft,plain,Paint.Align.LEFT,r.width()*.55f)
                    label(row.value,r.right,y,size,ink,medium,Paint.Align.RIGHT,r.width()*.42f)
                    if(i>0 || kind==FACTS){p.color=track;c.drawRect(r.left,r.top+i*step-scale/2,r.right,r.top+i*step+scale/2,p)}
                }
            }
            SECOND->{
                val extra=rings(ctx,sample).first()
                val d=min(r.height(),r.width()*.54f)
                ring(r.left+d/2,r.centerY(),d,d*.105f,extra.part)
                label(extra.value,r.left+d/2,r.centerY(),d*.255f,ink,bold,Paint.Align.CENTER,d*.66f)
                val x=r.left+d*1.16f
                label(extra.short,x,r.centerY(),d*.235f,ink,medium,Paint.Align.LEFT,r.right-x-2*scale)
            }
            FACT->{
                val extra=rings(ctx,sample).first()
                val right=align=="Right";val x=if(right)r.right else r.left
                val side=if(right)Paint.Align.RIGHT else Paint.Align.LEFT
                label(extra.name,x,r.top+r.height()*.23f,r.height()*.357f,soft,plain,side,r.width())
                label(extra.value,x,r.top+r.height()*.73f,r.height()*.429f,ink,medium,side,r.width())
            }
            TRIO->{
                val shown=rings(ctx,sample)
                val slot=min(r.width()/3,r.height()*1.15f)
                val d=min(slot*.72f,r.height()*.76f)
                shown.forEachIndexed{i,extra->
                    val x=r.centerX()+(i-(shown.size-1)/2f)*slot
                    val y=r.top+d/2
                    ring(x,y,d,d*.105f,extra.part)
                    label(extra.value,x,y,d*.25f,ink,bold,Paint.Align.CENTER,d*.66f)
                    label(extra.name,x,r.bottom-d*.12f,d*.2f,soft,plain,Paint.Align.CENTER,slot*.94f)
                }
            }
        }
    }
}
