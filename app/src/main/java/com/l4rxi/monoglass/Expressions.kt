package com.l4rxi.monoglass

import android.content.Context
import android.media.session.PlaybackState
import android.media.MediaMetadata
import java.util.Locale

internal object Expressions {
    private class Reader(val s:String,val vars:Map<String,Double>){
        var at=0
        fun take(token:String):Boolean{
            while(at<s.length&&s[at].isWhitespace())at++
            if(!s.startsWith(token,at))return false
            at+=token.length
            return true
        }
        fun atom(depth:Int):Double{
            require(depth<=12)
            if(take("-"))return -atom(depth+1)
            if(take("(")){val x=compare(depth+1);require(take(")"));return x}
            val start=at
            while(at<s.length && (s[at].isLetterOrDigit()||s[at]=='_'||s[at]=='.'))at++
            val key=s.substring(start,at)
            return vars[key]?:key.toDouble()
        }
        fun product(d:Int):Double {
            var x=atom(d)
            while(true)x=when{
                take("*")->x*atom(d)
                take("/")->x/atom(d).also{require(it!=0.0)}
                take("%")->x%atom(d).also{require(it!=0.0)}
                else->return x
            }
        }
        fun sum(d:Int):Double{
            var x=product(d)
            while(true)x=when{
                take("+")->x+product(d)
                take("-")->x-product(d)
                else->return x
            }
        }
        fun compare(d:Int):Double{
            val x=sum(d)
            val yes=when{
                take("<=")->x<=sum(d)
                take(">=")->x>=sum(d)
                take("!=")->x!=sum(d)
                take("==")->x==sum(d)
                take(">")->x>sum(d)
                take("<")->x<sum(d)
                else->return x
            }
            return if(yes)1.0 else 0.0
        }
    }
    fun eval(s:String,vars:Map<String,Double>):Double?=runCatching{
        require(s.length in 1..120)
        val r=Reader(s.trim(),vars)
        r.compare(0).also{require(it.isFinite()&&r.at==r.s.length)}
    }.getOrNull()
    val token=Regex("""\{([^{}]{1,120})\}""")
    fun format(s:String,vars:Map<String,Double>,labels:Map<String,String>):String=token.replace(s){m->
        val raw=m.groupValues[1]
        val name=raw.substringBefore(':').trim()
        val decimals=raw.substringAfter(':',"0").toIntOrNull()?.coerceIn(0,2)?:0
        labels[name] ?: eval(name,vars)?.let{String.format(Locale.ROOT,"%."+decimals+"f",it)} ?: "—"
    }.take(400)
    fun active(l:CanvasLayer)=l.linked || l.condition.isNotBlank() || l.meter.isNotBlank() ||
        (l.kind in listOf("Text","Button") && token.containsMatchIn(l.value))

    fun resolve(c:Context,p:Preset,playback:PlaybackFrame?=null):Preset{
        if(p.layers.none{active(it)})return p
        val code=p.kit.vars+" "+p.layers.filter{active(it)}.joinToString(" "){it.value+" "+it.condition+" "+it.meter}
        val time=java.time.LocalTime.now()
        val vars=mutableMapOf("hour" to time.hour.toDouble(),"minute" to time.minute.toDouble())
        val labels=mutableMapOf<String,String>()
        if("battery" in code)AdvancedElements.battery(c)?.let{vars["battery"]=it.toDouble()}
        if("storage" in code)AdvancedElements.fraction(c,"Storage used",null)?.let{vars["storage"]=it*100.0}
        if("ram" in code)AdvancedElements.fraction(c,"RAM used",null)?.let{vars["ram"]=it*100.0}
        if("network" in code)labels["network"]=UtilityElements.network(c)
        if("playing" in code || "progress" in code || "remaining" in code || "elapsed" in code){
            val ctrl=if(playback==null)Music.controller(c,p.kit.player) else null
            val state=playback?.state?:ctrl?.playbackState
            val duration=(playback?.metadata?:ctrl?.metadata)?.getLong(MediaMetadata.METADATA_KEY_DURATION)?:0L
            val position=Music.positionAt(state,duration)
            vars["playing"]=if(state?.state==PlaybackState.STATE_PLAYING)1.0 else 0.0
            vars["progress"]=if(duration>0)position*100.0/duration else 0.0
            labels["elapsed"]=if(duration>0)Music.format(position) else "—"
            labels["remaining"]=if(duration>0)"−"+Music.format(duration-position) else "—"
        }
        p.kit.vars.lineSequence().take(16).forEach{line->
            val name=line.substringBefore('=').trim()
            if(name.matches(Regex("[a-z][a-z0-9_]{0,19}")) && name !in vars)
                eval(line.substringAfter('=',""),vars)?.let{vars[name]=it}
        }
        return p.copy(layers=p.layers.map{l->
            if(!active(l))l else {
                val show=l.condition.isBlank() || (eval(l.condition,vars)?:0.0)!=0.0
                val fraction=if(l.meter.isBlank())null else ((eval(l.meter,vars)?:0.0)/100.0).coerceIn(0.0,1.0).toFloat()
                l.copy(hidden=l.hidden||!show||(l.kind=="Shape"&&fraction==0f),
                    color=if(l.linked)p.kit.ink else l.color,font=if(l.linked)p.kit.face else l.font,
                    fontFile=if(l.linked)"" else l.fontFile,
                    value=if(l.kind=="Text"||l.kind=="Button")format(l.value,vars,labels)else l.value,
                    width=if(l.kind=="Shape"&&fraction!=null)l.width*fraction else l.width,
                    meter=fraction?.toString().orEmpty(),condition="",linked=false)
            }
        })
    }
}
