package com.l4rxi.monoglass

import android.graphics.Color
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan

/** One line of text in white that turns gray part of the way, such as the minutes after the hour. */
internal object TwoTone {
    const val CLOCK="Two tone"
    const val DATE="Day line"

    fun pattern(full:Boolean)=if(full)"HH mm" else "h mm"
    /** Where the gray part begins, or -1. */
    fun split(l:CanvasLayer,s:String)=when{
        l.kind=="Clock" && l.option==CLOCK->s.indexOf(' ')
        l.kind=="Date" && l.option==DATE->s.indexOf("  ")
        l.kind=="Weather" && l.value==WeatherCharts.LINE->s.indexOf("  ")
        else->-1
    }
    fun soften(ink:Int,l:CanvasLayer)=Color.argb(Color.alpha(ink)*(if(l.kind=="Clock")42 else 64)/100,Color.red(ink),Color.green(ink),Color.blue(ink))

    /** The launcher's clock keeps the color of the part of the pattern it replaces. */
    fun format(full:Boolean,ink:Int,l:CanvasLayer):CharSequence {
        val pattern=pattern(full)
        return SpannableString(pattern).apply{
            setSpan(ForegroundColorSpan(soften(ink,l)),pattern.indexOf(' '),pattern.length,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }
}
