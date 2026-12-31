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
        Design("Time / mono","Oversized digital clock and date","Clock",true){
            design("Time / mono",listOf(
                layer("Clock",.04f,.07f,.92f,.56f,84,align="Center").copy(weight=300,wideBox=LayerBox(.02f,.1f,.58f,.8f)),
                layer("Date",.05f,.68f,.43f,.17f,18,option="Weekday",align="Center").copy(wideBox=LayerBox(.63f,.25f,.34f,.24f)),
                layer("Date",.52f,.68f,.43f,.17f,18,option="Month day",align="Center").copy(wideBox=LayerBox(.63f,.51f,.34f,.24f))
            )).copy(wideAt=360)
        },
        Design("Orbit","Analog clock with power readout","Clock",false){
            design("Orbit",listOf(layer("Analog clock",.12f,.04f,.76f,.65f,option="Index"),layer("Battery",.30f,.71f,.40f,.23f,19,option="Charging bar",align="Center")))
        },
        Design("Now playing","Artwork, track and playback controls","Music",true){
            design("Now playing",listOf(layer("Album art",.04f,.11f,.30f,.78f),layer("Track title",.39f,.09f,.56f,.22f,19,bold=true),layer("Artist",.39f,.31f,.56f,.18f,13,color="#BBBBBB"),layer("Progress",.39f,.52f,.56f,.12f),layer("Previous",.40f,.68f,.16f,.24f,20,align="Center"),layer("Play / pause",.59f,.68f,.16f,.24f,20,align="Center"),layer("Next",.78f,.68f,.16f,.24f,20,align="Center")))
        },
        Design("System monitor","Three independent system indicators","System",true){
            val metrics=listOf("Battery" to "Battery","RAM used" to "RAM","Storage used" to "Storage")
            val gauges=metrics.mapIndexed{i,(source,_)->
                val x=.025f+i*.32f
                layer("Ring",x,.195f,.31f,.385f,17,option=source,align="Center")
                    .copy(value="Gauge",weight=400,wideBox=LayerBox(x,.08f,.31f,.67f))
            }
            val labels=metrics.mapIndexed{i,(_,name)->
                val x=.025f+i*.32f
                layer("Text",x,.595f,.31f,.16f,13,name,align="Center")
                    .copy(wideBox=LayerBox(x,.765f,.31f,.155f))
            }
            design("System monitor",gauges+labels).copy(wideAt=360)
        },
        Design("Month at a glance","Month grid or weekly agenda","Calendar",false){
            design("Month at a glance",listOf(layer("Calendar",.035f,.035f,.93f,.93f,option="Sunday grid")))
        },
        Design("Until then","A countdown to a date of your choice","Calendar",true){
            val today=java.time.LocalDate.now()
            design("Until then",listOf(layer("Countdown",.035f,.035f,.93f,.93f,36,
                today.plusDays(7).toString(),option="Deadline",align="Center").copy(countdownStart=today.toString())))
        },
        Design("Weather station","Set your location in Content","Weather",true){
            design("Weather station",listOf(
                layer("Weather",.04f,.06f,.51f,.31f,55,"Daylight",option="Temperature",align="Center")
                    .copy(wideBox=LayerBox(.035f,.08f,.39f,.45f)),
                layer("Weather",.57f,.06f,.39f,.31f,16,"Sky",option="Condition",align="Center")
                    .copy(wideBox=LayerBox(.065f,.54f,.33f,.36f)),
                layer("Weather",.05f,.39f,.43f,.13f,14,option="Humidity",align="Left")
                    .copy(wideBox=LayerBox(.47f,.1f,.23f,.2f)),
                layer("Weather",.52f,.39f,.43f,.13f,14,option="Wind",align="Right")
                    .copy(wideBox=LayerBox(.71f,.1f,.23f,.2f))
            )).copy(wideAt=360)
        },
        Design("Photo frame","Instant print or frameless photo","Photo",false){
            design("Photo frame",listOf(layer("Photo",.03f,.03f,.94f,.94f,20,java.time.LocalDate.now().toString(),option="Print",align="Center")))
        },
        Design("Glass reflections","Layered highlights and frosted texture","Clock",true){
            design("Glass reflections",listOf(layer("Clock",.05f,.12f,.53f,.76f,45,bold=true,align="Center"),layer("Date",.60f,.23f,.36f,.25f,14,align="Center"),layer("Battery",.60f,.52f,.36f,.23f,16,align="Center"))).copy(highlight=48,frost=24,innerShade=30,edgeGlow=35)
        },
        Design("Vinyl player","Circular album artwork and music controls","Music",true){
            fun part(kind:String,box:LayerBox,wide:LayerBox,size:Int=16)=
                CanvasLayer.create(kind).copy(x=box.x,y=box.y,width=box.width,height=box.height,wideBox=wide,size=size)
            val record=part("Album art",LayerBox(.04f,.06f,.47f,.48f),LayerBox(.03f,.09f,.39f,.82f))
                .copy(mask="Circle",spin=true,option="Tonearm")
            val layers=listOf(record,
                part("Text",LayerBox(.55f,.11f,.41f,.08f),LayerBox(.45f,.05f,.5f,.09f),11)
                    .copy(value="ON VINYL",align="Left",tracking=8),
                part("Track title",LayerBox(.55f,.21f,.42f,.15f),LayerBox(.45f,.15f,.5f,.16f),19).copy(align="Left"),
                part("Artist",LayerBox(.55f,.37f,.41f,.12f),LayerBox(.45f,.32f,.5f,.13f),14).copy(align="Left"),
                part("Music bars",LayerBox(.07f,.56f,.86f,.14f),LayerBox(.45f,.46f,.50f,.15f)).copy(option="Mirror",value="Position")
            )+listOf("Previous","Play / pause","Next").mapIndexed{i,kind->
                part(kind,LayerBox(.11f+i*.26f,.72f,.26f,.23f),LayerBox(.43f+i*.18f,.64f,.18f,.31f),22)
            }
            design("Vinyl player",layers).copy(wideAt=360,highlight=32,innerShade=35)
        },
        Design("Daily dashboard","Battery, temperature, RAM and connection","System",true){
            design("Daily dashboard",listOf(layer("Battery",.04f,.05f,.43f,.39f,35,option="Charging bar",align="Center"),layer("System info",.51f,.05f,.45f,.39f,19,"Metric",option="Battery temperature",align="Center"),layer("System info",.04f,.48f,.92f,.29f,16,"Metric",option="RAM used",align="Center"),layer("Network",.05f,.79f,.90f,.16f,14,align="Center")))
        },
        Design("Upcoming agenda","Next events from your Android calendar","Calendar",false){
            design("Upcoming agenda",listOf(layer("Text",.05f,.04f,.90f,.16f,18,"UP NEXT",bold=true),layer("Agenda",.05f,.23f,.90f,.71f,15,option="Calendar").copy(value="Timeline")))
        },
        Design("Today's checklist","Tap tasks to mark them complete","Productivity",false){
            design("Today's checklist",listOf(layer("Text",.06f,.05f,.88f,.17f,20,"TO DO",bold=true),layer("Checklist",.06f,.25f,.88f,.68f,18,"[ ] First task\n[ ] Second task\n[ ] Third task")))
        },
        Design("Across the world","Live clocks in three time zones","Clock",true){
            val cities=listOf("America/Chicago","Europe/London","Asia/Tokyo")
            val labels=cities.indices.map{i->
                layer("Shape",.04f,.04f+i*.31f,.49f,.29f,value=i.toString(),option="Zone label")
                    .copy(wideBox=LayerBox(.03f+i*.32f,.07f,.30f,.42f))
            }
            val clocks=cities.mapIndexed{i,zone->
                layer("World clock",.54f,.04f+i*.31f,.42f,.29f,33,option=zone,align="Center")
                    .copy(weight=300,wideBox=LayerBox(.03f+i*.32f,.5f,.30f,.41f))
            }
            design("Across the world",labels+clocks).copy(wideAt=360)
        },
        Design("Photo mosaic","Filmstrip or grid of up to six images","Photo",false){
            design("Photo mosaic",listOf(layer("Photo collage",.03f,.03f,.94f,.94f,option="Filmstrip")))
        },
        Design("Usage today","Approximate daily foreground app usage","System",true){
            design("Usage today",listOf(layer("Text",.06f,.08f,.88f,.22f,13,"APP USAGE TODAY"),layer("Screen time",.06f,.34f,.88f,.52f,32,bold=true)))
        },
        Design("Quick controls","Open Wi-Fi, Bluetooth and display settings","System",true){
            design("Quick controls",listOf(layer("Settings shortcut",.05f,.12f,.28f,.76f,14,option="Wi-Fi",align="Center").copy(label="Wi-Fi"),layer("Settings shortcut",.36f,.12f,.28f,.76f,14,option="Bluetooth",align="Center").copy(label="Bluetooth"),layer("Settings shortcut",.67f,.12f,.28f,.76f,14,option="Display",align="Center").copy(label="Display")))
        },
        Design("Room dashboard","Brightness, climate and a scene · set four entity IDs","Home",true){
            fun tile(x:Float,y:Float,label:String,option:String)=layer("HA control",x,y,.445f,.405f,15,value="",option=option,align="Center").copy(label=label,shapeStyle="Room tile")
            design("Room dashboard",listOf(tile(.04f,.06f,"Lights","Brightness"),tile(.515f,.06f,"Scene","Activate scene"),
                tile(.04f,.53f,"Temperature","Temperature"),tile(.515f,.53f,"Humidity","Humidity")))
        },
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
