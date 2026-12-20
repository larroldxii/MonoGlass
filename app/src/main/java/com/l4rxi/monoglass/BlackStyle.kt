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
    fun display(p:Preset)=p.copy(
        gradientStart=black,gradientEnd=black,color=tone(p.color),glowColor=tone(p.glowColor),
        monochrome=true,kit=p.kit.copy(ink=tone(p.kit.ink)),
        layers=p.layers.map{layer->
            layer.copy(color=tone(layer.color,layer.kind=="Shape"),accent=false,
                outlineColor=tone(layer.outlineColor),glowInk=layer.glowInk.takeIf{it.isNotBlank()}?.let{tone(it)}.orEmpty(),
                fillEnd=layer.fillEnd.takeIf{it.isNotBlank()}?.let{tone(it,true)}.orEmpty())
        })
}
