package com.l4rxi.monoglass

// Project only presentation fields. Legacy colors stay intact in saved designs and backups.
internal object BlackStyle {
    const val black="#000000"
    val ink=listOf("#FFFFFF","#E0E0E0","#C0C0C0","#A0A0A0")
    val surfaces=listOf(black,"#101010","#202020","#303030","#404040")

    fun tone(hex:String,surface:Boolean=false):String{
        val rgb=hex.removePrefix("#").toIntOrNull(16)?:return if(surface)black else "#FFFFFF"
        val gray=((rgb shr 16 and 255)*30+(rgb shr 8 and 255)*59+(rgb and 255)*11)/100
        val value=if(surface)gray.coerceAtMost(64) else gray.coerceAtLeast(160)
        return "#"+value.toString(16).padStart(2,'0').uppercase().repeat(3)
    }
    fun darkInk(p:Preset,wallpaperGray:Int):Boolean{
        val light=QuickStyles.light(p.glassStyle)
        if(!p.finish.contrast && !(light && p.finish.depth.isNotEmpty() && p.finish.intensity<100))return light
        val gray=when(p.glassStyle){"Silver"->200;"Frost"->238;"Graphite"->53;"Smoke"->24;else->0}
        val opacity=if(p.glassStyle=="Clear")0 else p.opacity*p.finish.intensity/100
        return (gray*opacity+wallpaperGray*(100-opacity))>=12500
    }

    fun display(p:Preset,context:android.content.Context?=null):Preset{
        val background=if(p.finish.contrast && context!=null)wallpaperGray(context) else 36
        val light=darkInk(p,background)
        fun ink(hex:String):String{
            if(!light)return tone(hex)
            val gray=tone(hex).substring(1,3).toInt(16)
            val dark=24+(255-gray)/3
            return "#"+dark.toString(16).repeat(3)
        }
        fun fill(hex:String):String{
            val gray=tone(hex,true)
            if(!light)return gray
            return "#"+(238-gray.substring(1,3).toInt(16)).toString(16).repeat(3)
        }
        return p.copy(
        gradientStart=black,gradientEnd=black,color=ink(p.color),glowColor=tone(p.glowColor),
        monochrome=true,kit=p.kit.copy(ink=ink(p.kit.ink)),
        layers=p.layers.map{layer->
            layer.copy(color=if(layer.kind=="Shape")fill(layer.color) else ink(layer.color),accent=false,
                outlineColor=ink(layer.outlineColor),glowInk=layer.glowInk.takeIf{it.isNotBlank()}?.let{tone(it)}.orEmpty(),
                fillEnd=layer.fillEnd.takeIf{it.isNotBlank()}?.let{fill(it)}.orEmpty())
        })
    }
}
