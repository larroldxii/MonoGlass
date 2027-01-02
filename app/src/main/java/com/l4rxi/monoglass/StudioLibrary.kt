package com.l4rxi.monoglass

import androidx.compose.material3.*
import androidx.compose.ui.graphics.Color
import java.util.UUID

object StudioThemes {
    val names=listOf("Obsidian","Graphite","Midnight","Warm glass","AMOLED","Light","Follow system")
    fun accent(name:String)=when(name){"Graphite"->"#BFC5CD";"Midnight"->"#A9C7F3";"Warm glass"->"#E6C8AB";else->"#F0F0F2"}
    fun scheme(name:String)=if(name=="Light")lightColorScheme(primary=Color(0xFF303039),onPrimary=Color.White,background=Color(0xFFF4F4F6),surface=Color(0xFFFFFFFF),onBackground=Color(0xFF151519),onSurface=Color(0xFF151519),secondary=Color(0xFF55555F),surfaceVariant=Color(0xFFE4E4EA),onSurfaceVariant=Color(0xFF34343E),outline=Color(0xFF77777E)) else darkColorScheme(
        primary=Color(android.graphics.Color.parseColor(accent(name))),onPrimary=Color(0xFF101012),
        background=when(name){"AMOLED"->Color.Black;"Midnight"->Color(0xFF10141D);"Warm glass"->Color(0xFF191411);"Graphite"->Color(0xFF1B1B1E);else->Color(0xFF101012)},
        surface=when(name){"AMOLED"->Color(0xFF131315);"Midnight"->Color(0xFF1B2331);"Warm glass"->Color(0xFF29211D);else->Color(0xFF202024)},
        onBackground=Color(0xFFF0F0F2),onSurface=Color(0xFFF0F0F2),secondary=Color(0xFFAAAAAF),outline=Color(0xFF66666C))
    fun apply(p:Preset,name:String):Preset {
        val c="#FFFFFF"
        return p.copy(color=c,layers=p.layers.map{if(it.kind in listOf("Photo","Album art","Slideshow","Icon","App shortcut","Shape"))it else it.copy(color=c)})
    }
}

object StudioLibrary {
    class Design(val title:String,val description:String,val category:String,val wide:Boolean,internal val create:()->Preset){
        fun build()=GalleryFinish.apply(create(),category)
    }
    private fun layer(k:String,x:Float,y:Float,w:Float,h:Float,size:Int=24,value:String="",color:String="#FFFFFF",option:String="",align:String="Left",bold:Boolean=false):CanvasLayer =
        CanvasLayer.create(k).copy(x=x,y=y,width=w,height=h,size=size,value=value,color=color,option=option,align=align,bold=bold).fitted()
    private fun design(name:String,layers:List<CanvasLayer>)=Preset(name=name,type="Custom",radius=24,border=15,opacity=90,layers=layers,folder="Gallery")
    val designs=listOf(
        Design("Time / mono","Bold time with the day and date","Clock",true){ FirstPage.time() },
        Design("Orbit","Analog clock with your charge level","Clock",false){ FirstPage.orbit() },
        Design("Now playing","Artwork, track and playback controls","Music",true){ FirstPage.playing() },
        Design("System monitor","Battery, memory and storage in a short list","System",true){ FirstPage.system() },
        Design("Month at a glance","Month grid or weekly agenda","Calendar",false){ FirstPage.month() },
        Design("Until then","A countdown to a date of your choice","Calendar",true){ FirstPage.countdown() },
        Design("Weather station","Temperature, conditions and humidity · set your location in Content","Weather",true){ FirstPage.weather() },
        Design("Battery","Charge level as a line, ring or blocks","System",true){ FirstPage.battery() },
        Design("Photo frame","Your photo with a caption bar","Photo",false){ FirstPage.photo() },
        Design("Glass reflections","Layered highlights and frosted texture","Clock",true){
            design("Glass reflections",listOf(layer("Clock",.05f,.12f,.53f,.76f,45,bold=true,align="Center"),layer("Date",.60f,.23f,.36f,.25f,14,align="Center"),layer("Battery",.60f,.52f,.36f,.23f,16,align="Center"))).copy(highlight=48,frost=24,innerShade=30,edgeGlow=35)
        },
        Design("Vinyl player","Spinning record, waveform and music controls","Music",true){ FirstPage.vinyl() },
        Design("Daily dashboard","Large charge reading with memory, storage and temperature","System",true){ FirstPage.dashboard() },
        Design("Upcoming agenda","Next events from your Android calendar","Calendar",false){ FirstPage.agenda() },
        Design("Today's checklist","Tap tasks to mark them complete","Productivity",false){ FirstPage.checklist() },
        Design("Across the world","Live clocks in three time zones","Clock",true){ FirstPage.world() },
        Design("Photo mosaic","Grid or filmstrip of up to six images","Photo",false){ FirstPage.film() },
        Design("Usage today","Approximate daily foreground app usage","System",true){ FirstPage.usage() },
        Design("Quick controls","Open Wi-Fi, Bluetooth and display settings","System",true){ FirstPage.controls() },
        Design("App list","Four apps with their names · choose them in Content","Productivity",false){ FirstPage.appList() },
        Design("App grid","Nine app icons, or ten on wide widgets · choose them in Content","Productivity",false){ FirstPage.appGrid() },
        Design("Room dashboard","Brightness, climate and a scene · set four entity IDs","Home",true){ FirstPage.room() },
        Design("Home controls","Two configurable smart-home actions","Home",true){
            design("Home controls",listOf(layer("HA control",.04f,.12f,.44f,.76f,16,"light.example",option="Toggle light",align="Center").copy(label="Lights"),layer("HA control",.52f,.12f,.44f,.76f,16,"switch.example",option="Toggle switch",align="Center").copy(label="Switch")))
        }
    ) + LiveGallery.designs + Lumen.designs + Nocturne.designs + Signature.designs + PremiumGallery.designs + BlackSeries.designs + DesignLibrary.designs + CollectionsGallery.items + MusicDeck.designs + InteractiveCards.designs + BlackEdition.designs + OledGallery.designs + PremiumGallery.additions + PremiumGallery.studio + PremiumGallery.edition + listOf("Evening lights","Room overview").mapIndexed{i,name->
        Design(name,"Fold layout · choose your devices in the editor","Home",false){
            val tiles=if(i==0)listOf("Color" to "Light color","Dimmer" to "Brightness","Lights" to "Toggle light","Relax" to "Activate scene")
                else listOf("Room" to "Temperature","Humidity" to "Humidity","Fan" to "Toggle switch","Light" to "Brightness")
            val layers=tiles.mapIndexed{index,(label,option)->
                val col=index%2
                val row=index/2
                layer("HA control",.04f+col*.47f,.05f+row*.46f,.45f,.44f,16,"",option=option,align="Center")
                    .copy(label=label,wideBox=LayerBox(.024f+index*.241f,.09f,.229f,.82f))
            }
            design(name,layers).copy(wideAt=360,glassStyle="Gradient",highlight=30,innerShade=32,
                gradientStart=if(i==0)"#4B2933" else "#163846",gradientEnd="#09090D",gradientAngle=120)
        }
    }
}
