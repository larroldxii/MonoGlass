package com.l4rxi.monoglass

/**
 * Layouts for the templates that open the gallery: flat near-black cards with one bold reading, a shared left
 * edge and open space around it. Titles stay stable for favorites and history.
 */
internal object FirstPage {
    private fun sheet(name:String,draw:Nocturne.Sheet.()->Unit)=
        QuickStyles.apply(Nocturne.sheet(name,"Gallery",draw),FlatArt.surface).copy(radius=FlatArt.radius)
    private val transport=listOf("Previous","Play / pause","Next")
    private fun b(vararg v:Int)=v.toList()

    // The shared column: icon, reading, name, detail. Square boxes first, then wide.
    private fun Nocturne.Sheet.icon(name:String)=put("Icon",b(12,11,12,12),b(7,13,7,14)){it.copy(glyph=name,iconTint=true)}
    private fun Nocturne.Sheet.hero(kind:String,size:Int=42,option:String="",value:String="",edit:(CanvasLayer)->CanvasLayer={it})=
        put(kind,b(12,28,84,26),b(7,31,50,30),size,option,value,weight=700,edit=edit)
    private fun Nocturne.Sheet.name(kind:String,option:String="",value:String="",wide:Int=50)=
        put(kind,b(12,56,82,12),b(7,63,wide,13),17,option,value,weight=500)
    private fun Nocturne.Sheet.detail(kind:String,option:String="",value:String="",wide:Int=50)=
        put(kind,b(12,69,82,11),b(7,76,wide,13),15,option,value,opacity=66)

    /** Parts that only the larger [SizeForms] layouts show. */
    private fun Nocturne.Sheet.extra(kind:String,edit:(CanvasLayer)->CanvasLayer)=
        put(kind,b(12,69,82,11),b(7,76,50,13),16){edit(it.copy(displayOn=SizeForms.EXTRA))}
    private fun Preset.sized(name:String,live:Boolean=false)=copy(kit=kit.copy(home=kit.home.copy(sizes=name,live=live)))

    fun time()=sheet("Time / mono"){
        icon("Clock")
        put("Clock",b(12,28,86,26),b(7,30,66,32),46,weight=700)
        name("Date","Weekday")
        detail("Date","Month day")
        extra("System info"){it.copy(option="Next alarm",label="Next alarm",glyph="Alarm")}
        extra("Calendar"){it.copy(option=SignatureArt.DAYS)}
    }.sized(SizeForms.clocks.first())

    fun battery()=sheet("Battery"){
        icon("Battery")
        hero("Battery")
        name("System info","Charging status")
        detail("System info","Battery temperature")
        extra("Text"){it.copy(value="Phone",label="Phone name",weight=500)}
        extra("Battery"){it.copy(value=BatteryParts.LINE,label="Charge")}
        extra("System info"){it.copy(option="Bluetooth battery",value=BatteryParts.LIST,label="More readings")}
    }.sized(SizeForms.batteries.first())

    fun note()=sheet("Text"){
        put("Text",b(12,18,78,40),b(7,18,86,42),30,value="Your text",weight=700)
        put("Text",b(12,58,78,14),b(7,60,86,16),15,value="A line below",opacity=66)
    }.sized(SizeForms.WORDS)

    fun orbit()=sheet("Orbit"){
        put("Analog clock",b(12,11,50,50),b(7,14,33,72))
        put("Battery",b(12,66,82,12),b(48,28,46,30),17,weight=600){it.copy(displayOn="Cover")}
        put("Battery",b(12,66,82,12),b(48,28,46,30),42,weight=700){it.copy(displayOn="Unfolded")}
        put("System info",b(12,78,82,11),b(48,59,46,14),15,"Charging status",opacity=66)
        extra("Date"){it.copy(option="Weekday",label="Weekday",weight=600)}
        extra("Date"){it.copy(option="Long date",label="Date",opacity=66)}
        extra("Battery"){it.copy(value=BatteryParts.LINE,label="Charge")}
    }.sized(SizeForms.dials.first())

    /** Parts of the music designs that the saved layouts leave out. */
    private fun Nocturne.Sheet.scrim()=extra("Shape"){it.copy(option=PlayerParts.SCRIM,label="Cover shade")}
    private fun Nocturne.Sheet.song(){
        extra("Music bars"){it.copy(option=PlayerParts.WAVE,label="Song wave")}
        extra("Text"){it.copy(value="{elapsed}",label="Time played",opacity=66)}
        extra("Text"){it.copy(value="{remaining}",label="Time left",opacity=66)}
    }

    /** Artwork inset in the card with a caption bar underneath. */
    fun playing()=sheet("Now playing"){
        put("Album art",b(2,2,96,56),b(2,4,43,92)){it.copy(radius=8)}
        scrim()
        put("Track title",b(8,61,84,11),b(50,14,45,17),17,weight=600)
        put("Artist",b(8,71,84,9),b(50,31,45,13),14,"Record",opacity=66)
        put("Progress",b(8,57,84,2),b(50,49,44,5)){it.copy(stroke=3,displayOn="Unfolded")}
        transport.forEachIndexed{i,kind->
            put(kind,b(8+i*29,81,26,17),b(48+i*16,60,15,30),option="Plain",align="Center")
        }
        song()
    }.sized("Cover",live=true)

    fun turntable()=sheet("Turntable"){
        put("Album art",b(17,5,66,66),b(5,8,38,84),option="Groove",align="Center"){it.copy(mask="Circle",spin=true)}
        scrim()
        put("Track title",b(8,75,60,12),b(50,26,45,17),17,weight=600)
        put("Artist",b(8,86,60,9),b(50,43,45,13),14,"Record",opacity=66)
        put("Previous",b(12,40,10,10),b(48,62,15,28),option="Plain",align="Center"){it.copy(displayOn="Unfolded")}
        put("Play / pause",b(74,76,20,19),b(64,62,15,28),option="Plain",align="Center")
        put("Next",b(12,40,10,10),b(80,62,15,28),option="Plain",align="Center"){it.copy(displayOn="Unfolded")}
        extra("Progress"){it.copy(stroke=3)}
        song()
    }.sized("Record",live=true)

    fun system()=sheet("System monitor"){
        listOf(Triple("Battery","Battery","battery"),Triple("Memory","Memory","ram"),Triple("Folder","Storage","storage"))
            .forEachIndexed{i,(glyph,name,source)->
                val y=12+i*27
                put("Icon",b(10,y,20,20),b(7,y,10,22),option="Tile"){it.copy(glyph=glyph)}
                put("Text",b(34,y,33,20),b(21,y,40,22),14,value=name,weight=500)
                put("Text",b(67,y,24,20),b(70,y,23,22),16,value="{$source}%",align="Right",weight=700)
            }
        val sources=listOf("Battery" to "Battery","Memory" to "RAM used","Storage" to "Storage used")
        sources.forEach{(name,source)->extra("System info"){it.copy(option=source,value=BatteryParts.LINE,label="$name gauge")}}
        sources.forEach{(name,source)->extra("System info"){
            it.copy(option=if(name=="Battery")"Charging status" else source,value=BatteryParts.PLAIN,label="$name detail",opacity=66)}}
        extra("System info"){it.copy(option="Battery",value=BatteryParts.NEST,label="Rings")}
        extra("System info"){it.copy(option="Uptime",value=BatteryParts.FACTS,label="More readings")}
        extra("Text"){it.copy(value="{battery}%",label="Battery percent",align="Right",weight=700)}
    }.sized(SizeForms.monitors.first())

    fun month()=sheet("Month at a glance"){
        put("Calendar",b(8,8,84,86),b(5,7,90,88),option="Sunday grid")
        extra("Date"){it.copy(option="Day",label="Day",weight=700)}
        extra("Date"){it.copy(option="Weekday",label="Weekday",weight=600)}
        extra("Date"){it.copy(option="Month",label="Month",weight=700)}
        extra("Date"){it.copy(option="Year",label="Year",opacity=66)}
        extra("Calendar"){it.copy(option=MonthArt.NAMES,label="Date and names")}
        extra("Calendar"){it.copy(option=MonthArt.LEFT,label="Days left",opacity=66)}
    }.sized(SizeForms.months.first())

    fun countdown()=sheet("Until then"){
        val today=java.time.LocalDate.now()
        icon("Star")
        hero("Countdown",40,CountdownArt.PLAIN,value=today.plusDays(7).toString()){it.copy(countdownStart=today.toString())}
        name("Text",value="Until then")
    }.sized(SizeForms.countdowns.first())

    fun weather()=sheet("Weather station"){
        put("Weather",b(12,11,14,14),b(7,12,8,17),option="Condition",value="Lumen sky",align="Center")
        put("Weather",b(12,28,84,26),b(7,31,38,30),44,"Temperature",weight=700)
        name("Weather","Condition",wide=36)
        detail("Weather","Humidity","Named",wide=36)
        put("Weather",b(12,82,82,8),b(47,16,47,68),option="Hourly",value="Nocturne hours",align="Center"){it.copy(displayOn="Unfolded")}
        extra("Weather"){it.copy(option="Today high / low",value=WeatherCharts.LETTERS,label="High and low",opacity=66)}
        extra("Weather"){it.copy(option="Feels like",value=WeatherCharts.STAT,label="Feels like")}
        extra("Weather"){it.copy(option="Wind",value=WeatherCharts.STAT,label="Wind")}
        extra("Weather"){it.copy(option="Seven days",value=WeatherCharts.DAYS,label="Forecast chart")}
        extra("Weather"){it.copy(option="Seven days",value=WeatherCharts.DAYS,label="Days ahead")}
    }.sized(SizeForms.weathers.first())

    fun photo()=sheet("Photo frame"){
        put("Photo",b(2,2,96,78),b(2,4,60,92)){it.copy(radius=8)}
        put("Icon",b(9,84,10,11),b(67,16,7,14)){it.copy(glyph="Image",iconTint=true)}
        put("Text",b(23,83,40,13),b(67,58,30,14),14,value="Photos",weight=500)
        put("Date",b(62,83,31,13),b(67,72,30,13),14,"Month day",align="Right",opacity=66){it.copy(displayOn="Cover")}
        put("Date",b(62,83,31,13),b(67,72,30,13),14,"Month day",opacity=66){it.copy(displayOn="Unfolded")}
    }.sized(SizeForms.FRAME)

    fun vinyl()=sheet("Vinyl player"){
        put("Album art",b(10,9,44,44),b(5,8,38,84),option="Tonearm",align="Center"){it.copy(mask="Circle",spin=true)}
        put("Track title",b(12,56,80,12),b(50,14,45,17),17,weight=600)
        put("Artist",b(12,67,80,10),b(50,31,45,13),14,"Record",opacity=66)
        put("Music bars",b(62,14,28,34),b(50,46,44,13),option="Mirror",value="Position")
        transport.forEachIndexed{i,kind->
            put(kind,b(8+i*29,79,26,18),b(48+i*16,62,15,30),option="Plain",align="Center")
        }
        extra("Progress"){it.copy(stroke=3)}
    }.sized(SizeForms.CLASSIC)

    fun dashboard()=sheet("Daily dashboard"){
        icon("Battery")
        put("Battery",b(12,28,84,26),b(7,31,38,30),42,weight=700)
        name("System info","Charging status",wide=38)
        put("Text",b(12,69,82,11),b(7,76,38,13),15,value="Memory {ram}%",opacity=66){it.copy(displayOn="Cover")}
        listOf("Memory" to "{ram}%","Storage" to "{storage}%","Temp" to "Battery temperature").forEachIndexed{i,(name,source)->
            val y=14+i*25
            put("Text",b(12,82,40,8),b(53,y,20,22),15,value=name,opacity=66){it.copy(displayOn="Unfolded")}
            put(if(i<2)"Text" else "System info",b(52,82,40,8),b(73,y,21,22),16,if(i<2)"" else source,if(i<2)source else "",align="Right",weight=600){it.copy(displayOn="Unfolded")}
        }
        listOf("Battery","RAM used","Storage used","Battery temperature").forEach{source->
            extra("System info"){it.copy(option=source,value=DashArt.FIGURE,label=DashArt.name(source)+" reading",weight=700)}}
        listOf("Weekday","Day","Month").forEach{part->extra("Date"){it.copy(option=part,label="Morning "+part.lowercase(),weight=if(part=="Day")700 else if(part=="Month")400 else 600,opacity=if(part=="Month")66 else 100)}}
        extra("Calendar"){it.copy(option=MonthArt.NAMES,label="Date and names")}
        // These ask for a location and calendar access, so they stay hidden until the design that shows them is chosen.
        extra("Weather"){it.copy(option="Temperature",value=DashArt.PAIR,label="Morning weather",action="Refresh",hidden=true)}
        extra("Agenda"){it.copy(value=DashArt.STACK,label="Next event",hidden=true)}
        repeat(3){extra("Shape"){it.copy(shapeStyle="Rectangle",radius=0,color="#FFFFFF",opacity=62,label=SizeForms.RULE)}}
    }.sized(SizeForms.DASH)

    fun agenda()=sheet("Upcoming agenda"){
        icon("Calendar")
        put("Date",b(30,11,60,12),b(7,63,28,13),17,"Weekday",weight=600)
        put("Date",b(12,28,84,20),b(7,31,28,30),44,"Day",weight=700){it.copy(displayOn="Unfolded")}
        put("Date",b(12,28,84,20),b(7,76,28,13),15,"Month",opacity=66){it.copy(displayOn="Unfolded")}
        put("Agenda",b(10,32,87,58),b(39,13,55,74),14,"Calendar")
    }.sized(SizeForms.EVENTS)

    fun checklist()=sheet("Today's checklist"){
        icon("Check")
        put("Text",b(30,11,60,12),b(7,63,28,13),17,value="To do",weight=600)
        put("Date",b(12,28,84,20),b(7,76,28,13),15,"Month day",opacity=66){it.copy(displayOn="Unfolded")}
        put("Checklist",b(10,32,82,58),b(39,13,55,74),17,value="[ ] First task\n[ ] Second task\n[ ] Third task",weight=500)
    }.sized(SizeForms.TASKS)

    fun world()=sheet("Across the world"){
        val cities=listOf("America/Chicago","Europe/London","Asia/Tokyo")
        cities.indices.forEach{i->
            put("Shape",b(8,12+i*27,53,22),b(7,12+i*27,40,22),option="Zone label",value=i.toString())
        }
        cities.forEachIndexed{i,zone->
            put("World clock",b(60,12+i*27,33,22),b(58,12+i*27,35,22),24,zone,align="Right",weight=700)
        }
        cities.indices.forEach{i->extra("Analog clock"){it.copy(option=WorldArt.FACE,value=i.toString(),label="City face")}}
        extra("Shape"){it.copy(option=WorldArt.PLATE,label="City names")}
    }.sized(SizeForms.CITIES)

    fun film()=sheet("Photo mosaic"){
        put("Photo collage",b(2,2,96,96),b(2,4,96,92)){it.copy(radius=8)}
    }.sized(SizeForms.ALBUM)

    fun usage()=sheet("Usage today"){
        icon("Phone")
        hero("Screen time",36)
        name("Text",value="Screen time")
        detail("Text",value="Today")
    }.sized(SizeForms.SCREEN)

    /** Icon tiles with names, like a short app list. */
    fun controls()=sheet("Quick controls"){
        listOf("Wi-Fi","Bluetooth","Display").forEachIndexed{i,name->
            put("Settings shortcut",b(10,11+i*27,82,24),b(7,11+i*27,86,24),17,name,"Row","Center"){
                it.copy(label=name)
            }
        }
        // Hidden until a design with room for them is chosen, so Classic asks about its three only.
        listOf("Sound","Battery","Alarm").forEach{name->extra("Settings shortcut"){it.copy(option=name,value="Row",label=name,hidden=true)}}
    }.sized(SizeForms.CONTROLS)

    fun appList()=sheet("App list"){
        repeat(4){i->
            put("App shortcut",b(9,8+i*21,82,21),b(7+i%2*46,14+i/2*38,42,32),16,AppPicks.row){it.copy(label="App ${i+1}")}
        }
        // Two more places for the designs that have room. Classic keeps its four.
        for(n in 5..6)extra("App shortcut"){it.copy(option=AppPicks.row,label="App $n",hidden=true)}
    }.sized(SizeForms.APPS)

    /** Nine icons on square cards. Wide ones have room for a tenth. */
    fun appGrid()=sheet("App grid"){
        repeat(10){i->
            put("App shortcut",if(i<9)b(8+i%3*31,8+i/3*31,22,22) else b(39,39,22,22),b(6+i%5*19,14+i/5*40,12,32),14,AppPicks.tile){
                it.copy(label="App ${i+1}",displayOn=if(i<9)"Both" else "Unfolded")
            }
        }
        // Two more places for the designs that have room.
        for(n in 11..12)extra("App shortcut"){it.copy(option=AppPicks.tile,label="App $n",hidden=true)}
    }.sized(SizeForms.GRID_CLASSIC)

    fun room()=sheet("Room dashboard"){
        listOf("Lights" to "Brightness","Scene" to "Activate scene","Temperature" to "Temperature","Humidity" to "Humidity")
            .forEachIndexed{i,(name,option)->
                put("HA control",b(9,7+i*22,84,20),b(7+i%2*46,14+i/2*38,42,32),16,option,weight=500){
                    it.copy(value="",label=name,shapeStyle="Row")
                }
            }
    }.sized(SizeForms.ROOM)
}
