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

    /** Live clocks need the font named in their layout. */
    fun clockLayout(l:CanvasLayer)=if(!uses(l))null else when{
        l.weight in 1..350->R.layout.clock_dm_light
        l.weight>=700->R.layout.clock_dm_bold
        l.weight>=500 || l.bold->R.layout.clock_dm_medium
        else->R.layout.clock_dm
    }

    /** Average character width in ems. DM Sans has a wide zero, which matters most for two digits. */
    fun advance(l:CanvasLayer,chars:Float):Float {
        val date=l.kind=="Date"
        if(!uses(l))return if(date).62f else .59f
        return if(chars<=2f).74f else if(date).65f else .67f
    }

    /** New gallery widgets use DM Sans wherever a design asks for the plain family. */
    fun apply(p:Preset)=p.copy(kit=p.kit.copy(face=if(p.kit.face=="Sans")DM else p.kit.face),
        layers=p.layers.map{if(it.font=="Sans" && it.fontFile.isEmpty())it.copy(font=DM) else it})
}
