package com.l4rxi.monoglass

import android.content.Context
import android.media.MediaMetadata
import android.media.session.PlaybackState
import android.os.BatteryManager

internal object OledGallery {
    private fun face(kind: String, top: Float, height: Float, size: Int, option: String = "") =
        CanvasLayer.create(kind).copy(x=.06f, y=top, width=.88f, height=height, size=size,
            wideBox=LayerBox(.05f,top,.9f,height), option=option, weight=400, align="Center")

    private fun card(name: String, description: String, vararg layers: CanvasLayer) =
        StudioLibrary.Design(name,description,"OLED",true) {
            Preset(name=name,type="Custom",folder="OLED",opacity=100,borderWidth=0,
                glassStyle="Solid",radius=32,wideAt=360,layers=layers.toList())
        }

    val designs = listOf(
        card("Night signal","Segment clock with a quiet date line",
            face("Clock",.10f,.56f,62,"Segments"),face("Date",.69f,.19f,16)),
        card("Pulse capsule","Music, charging, nearby events and weather in priority order",
            face("Weather",.12f,.76f,25,"Live capsule").copy(action="Refresh",lineHeight=135)),
        card("Week ahead","Tap the forecast to switch between six hours and seven days",
            face("Weather",.04f,.92f,22,"Forecast switch").copy(action="Toggle details")),
        card("Night wave","A fine waveform above the title and artist",
            face("Music bars",.12f,.32f,14,"Wave"),face("Track title",.49f,.22f,22),
            face("Artist",.73f,.15f,14)),
        card("Pixel reserve","Matrix time and remaining charge",
            face("Clock",.08f,.53f,56,"Matrix"),face("Battery",.66f,.22f,20)),
        card("Radial power","A slim battery gauge with a percentage readout",
            face("Ring",.08f,.84f,32,"Battery").copy(stroke=3,showValue=true))
    )
}

internal fun Preset.hasCapsule() = layers.any { !it.hidden && it.kind=="Weather" && it.option=="Live capsule" }

internal fun capsuleText(context: Context, preset: Preset, layer: CanvasLayer): String {
    val player = Music.controller(context,preset.kit.player)
    if (player?.playbackState?.state == PlaybackState.STATE_PLAYING) {
        val title = player.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: "Playing"
        return "NOW PLAYING\n$title"
    }
    if (context.getSystemService(BatteryManager::class.java)?.isCharging == true) {
        return "CHARGING\n" + (AdvancedElements.battery(context)?.let { "$it%" } ?: "Connected")
    }
    UtilityElements.agenda(context,2).firstOrNull()?.let { return "UP NEXT\n$it" }
    return Weather.field(context,layer.copy(option="Temperature")) + "\n" +
        Weather.field(context,layer.copy(option="Condition")).let {
            if (it == "Set location") "Weather in Properties" else it
        } + (Weather.age(context,layer)?.let { " · $it" } ?: "")
}
