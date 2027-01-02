package com.l4rxi.monoglass

import android.content.Context
import android.media.MediaMetadata
import android.media.session.PlaybackState
import android.os.BatteryManager
import kotlin.math.roundToInt

/** Says what a drawn widget shows. Native clocks and checklists already speak for themselves. */
internal object WidgetSpeech {
    const val limit=600
    fun song(title:String?,artist:String?,playing:Boolean):String{
        if(title.isNullOrBlank())return "Nothing playing"
        return (if(playing)"Playing " else "Paused, ")+title+if(artist.isNullOrBlank())"" else " by $artist"
    }
    fun join(parts:List<String>)=parts.map{it.replace(Regex("\\s*\\n\\s*"),", ").replace(Regex(" {2,}")," ").trim()}
        .filter{it.any(Char::isLetterOrDigit)}.distinct().joinToString(". ").take(limit)

    fun battery(c:Context):String{
        val level=AdvancedElements.battery(c)?.let{"Battery $it%"}?:"Battery level unavailable"
        return level+if(c.getSystemService(BatteryManager::class.java)?.isCharging==true)", charging" else ""
    }
    /** [p] is the resolved design, with formulas already replaced by their values. */
    fun describe(c:Context,p:Preset):String{
        val shown=p.layers.filterNot{it.hidden}
        val music=setOf("Track title","Artist","Album art","Music bars","Play / pause")
        val song by lazy{
            val ctrl=Music.controller(c,p.kit.player)
            val meta=ctrl?.metadata
            song(meta?.getString(MediaMetadata.METADATA_KEY_TITLE)?:meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE),
                meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)?:meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST),
                ctrl?.playbackState?.state==PlaybackState.STATE_PLAYING)
        }
        val old=shown.firstOrNull{it.kind=="Weather" && it.option!="Live capsule"}?.let{Weather.age(c,it)}
        // A drawn gauge already says its name and percentage together.
        val gauges=shown.filter{it.kind=="System info" && it.value in BatteryParts.gauges}.map{BatteryParts.title(it.option)}
        val parts=shown.mapNotNull{l->
            when(l.kind){
                in music->song
                "Text"->if(TextArt.supports(l.option))listOfNotNull(l.value,TextArt.under(p,l)?.value).filter{it.isNotBlank()}.joinToString(", ") else l.value.takeIf{gauges.isEmpty() || it !in gauges && !it.matches(Regex("[0-9]+%"))}
                "Battery"->battery(c)
                "Ring"->when(l.option){
                    "Battery"->battery(c)
                    "Music"->song
                    "Habits"->"Habits ${(p.habitProgress()*100).roundToInt()}%"
                    else->AdvancedElements.fraction(c,l.option,null)?.let{l.option+" ${(it*100).roundToInt()}%"}
                }
                "System info"->if(l.value in DashArt.figures || l.value in DashArt.pairs)(if(l.option=="Battery")battery(c) else BatteryParts.title(l.option)+" "+DashArt.value(c,l.option,false))
                    else if(l.value in BatteryParts.extras || l.value in BatteryParts.gauges)BatteryParts.describe(c,l.value,l.option)
                    else if(l.value==BatteryParts.PLAIN)BatteryParts.plain(c,l.option,false)?:AdvancedElements.system(c,l.option)
                    else l.option+" "+AdvancedElements.system(c,l.option)
                "Weather"->when(l.option){
                    "Live capsule"->capsuleText(c,p,l)
                    "Condition","Hourly","Seven days"->Weather.field(c,l)
                    else->l.option.ifBlank{"Temperature"}+" "+Weather.field(c,l)
                }
                "Countdown"->(if(CountdownArt.supports(l.option))p.layers.firstOrNull{it.kind=="Text"}?.value.orEmpty().ifBlank{"Countdown"}+": " else "Countdown ")+AdvancedElements.countdown(l.value)
                "Agenda"->if(l.value in DashArt.pairs)UtilityElements.next(c)?.let{"Next, "+it.title+", "+it.full}?:if(TapTargets.calendarAllowed(c))"Nothing coming up this week" else "Calendar access needed"
                    else UtilityElements.agenda(c,countdown=l.option=="Next countdown").joinToString("\n")
                "Shape"->if(WorldArt.supports(l.option))WorldArt.cities(p).filter(WorldArt::shown).joinToString(", ",transform=WorldCities::name) else null
                "Checklist"->ListArt.look(p,l)?.let{ListArt.speech(l.today().value)}
                "Screen time"->"Screen time "+UtilityElements.usage(c)
                "Network"->UtilityElements.network(c)
                "HA control"->l.label+" "+HomeAssistant.status(c,l)
                // Launcher dates speak for themselves. Dates drawn into the picture need words, unless a calendar says them.
                "Date"->if(WidgetFonts.drawnDate(l) && shown.none{it.kind=="Calendar"})java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.FULL)) else null
                "Calendar"->"Calendar, "+java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.LONG))
                "Photo"->if(PhotoArt.supports(l.option))listOf("Photo",p.layers.firstOrNull{it.kind=="Text"}?.value.orEmpty()).filter{it.isNotBlank()}.joinToString(", ") else "Photo"
                "Slideshow","Photo collage"->"Photo"
                else->null
            }
        }
        return join(parts+listOfNotNull(old?.let{"Weather from $it"})).ifEmpty{p.name.ifBlank{"MonoGlass widget"}}
    }
}
