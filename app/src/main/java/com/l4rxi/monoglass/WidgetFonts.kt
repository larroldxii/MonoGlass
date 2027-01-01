package com.l4rxi.monoglass

import android.content.Context
import android.graphics.Typeface

/** DM Sans ships with the app (SIL Open Font License, see assets/licenses). Other families come from the phone. */
internal object WidgetFonts {
    const val DM="DM Sans"
    val families=listOf(DM,"Sans","Serif","Mono","Condensed")
    // Each launcher cell is redrawn often, so keep the five weights once loaded.
    private val loaded=arrayOfNulls<Typeface>(5)

    fun uses(l:CanvasLayer)=l.font==DM && l.fontFile.isEmpty()

    fun dm(ctx:Context,weight:Int):Typeface {
        val slot=when{weight<=350->0;weight<=450->1;weight<=550->2;weight<=650->3;else->4}
        return loaded[slot]?:ctx.resources.getFont(when(slot){
            0->R.font.dm_sans_light
            1->R.font.dm_sans_regular
            2->R.font.dm_sans_medium
            3->R.font.dm_sans_semibold
            else->R.font.dm_sans_bold
        }).also{loaded[slot]=it}
    }

    /** Small print inside charts and lists. Layers in any other family keep the phone's font there. */
    fun detail(ctx:Context,l:CanvasLayer,weight:Int=400):Typeface=if(uses(l))dm(ctx,weight) else Typeface.DEFAULT

    fun weight(l:CanvasLayer)=if(l.weight==0)(if(l.bold)700 else 400) else l.weight

    /** Launchers draw live clocks themselves and refuse fonts from another app, so these use the phone's fonts. */
    fun launcherClock(l:CanvasLayer)=l.kind in listOf("Clock","World clock") && l.fontFile.isEmpty()

    /** Dates change once a day, so they can be drawn into the widget picture in any font. */
    fun drawnDate(l:CanvasLayer)=l.kind=="Date" && (uses(l) || l.fontFile.isNotEmpty())

    fun clockLayout(l:CanvasLayer):Int {
        val weight=weight(l)
        val bold=weight>=600
        return when(l.font){
            "Serif"->if(bold)R.layout.clock_serif_bold else R.layout.clock_serif
            "Mono"->if(bold)R.layout.clock_mono_bold else R.layout.clock_mono
            "Condensed"->if(bold)R.layout.clock_condensed_bold else R.layout.clock_condensed
            else->when{weight<=350->R.layout.light_clock;weight<=450->R.layout.custom_clock;bold->R.layout.clock_bold;else->R.layout.clock_medium}
        }
    }

    /** The same faces as [clockLayout], for previews. */
    fun clockFace(l:CanvasLayer):Typeface {
        val weight=weight(l)
        val style=if(weight>=600)Typeface.BOLD else Typeface.NORMAL
        return when(l.font){
            "Serif"->Typeface.create("serif",style)
            "Mono"->Typeface.create("monospace",style)
            "Condensed"->Typeface.create("sans-serif-condensed",style)
            else->if(weight<=350)Typeface.create("sans-serif-light",Typeface.NORMAL)
                else if(weight in 451..599)Typeface.create("sans-serif-medium",Typeface.NORMAL) else Typeface.create("sans-serif",style)
        }
    }

    /** The widest time a clock can show, so it keeps one size all day. */
    fun widest(l:CanvasLayer,is24:Boolean)=when{
        l.option in listOf("Hours","Minutes")->"00"
        l.option==TwoTone.CLOCK->"00 00"
        l.kind=="World clock" && !is24->"00:00 PM"
        else->"00:00"
    }

    /** New gallery widgets use DM Sans wherever a design asks for the plain family. */
    fun apply(p:Preset)=p.copy(kit=p.kit.copy(face=if(p.kit.face=="Sans")DM else p.kit.face),
        layers=p.layers.map{if(it.font=="Sans" && it.fontFile.isEmpty())it.copy(font=DM) else it})
}
