package com.l4rxi.monoglass

/**
 * Main gallery widgets with a layout composed for each home screen size, instead of two layouts stretched to fit.
 * The layers stay the same everywhere, so edits to text, color and taps carry over. Once someone moves a layer,
 * their positions win and the composed layouts step aside.
 */
internal object SizeForms {
    /** Looks for the clock. Week covers every size, and the others use it where they have no layout of their own. */
    val clocks=listOf("Week","Column","Split")
    val weathers=listOf("Now","Hours","Range")
    val batteries=listOf("Level","Ring","Cells")
    val players=listOf("Cover","Record","Wave")
    val dials=listOf("Hands","Orbit","Numbers")
    val monitors=listOf("Lines","Rings","Tanks")
    val months=listOf("Grid","Today","Dots")
    /** The ring shares its name with a battery look, so the saved name says which one it is. */
    private const val CLOSING="Countdown ring"
    val countdowns=listOf("Number",CLOSING,"Fill")
    /** The original photo frame, which keeps its saved layout at every size. */
    const val FRAME="Frame"
    val photos=listOf(FRAME,"Full","Print","Date")
    /** The original vinyl player, kept the same way. */
    const val CLASSIC="Classic"
    val vinyls=listOf(CLASSIC,"Deck","Sleeve","Close-up")
    /** The original dashboard. Its saved name differs from the player's, and both show as Classic. */
    const val DASH="Classic dashboard"
    const val MORNING="Morning"
    val dashes=listOf(DASH,"Tiles","Headline",MORNING)
    /** The original agenda. */
    const val EVENTS="Classic agenda"
    val agendas=listOf(EVENTS,"Next up","List","Day plan")
    /** The original checklist. */
    const val TASKS="Classic checklist"
    val lists=listOf(TASKS,"Big list","Ring tasks",ListArt.ONE)
    /** The original world clock. */
    const val CITIES="Classic cities"
    /** Hands for another time zone need Android 12. */
    private const val CITY_DIALS="Dials"
    /** Marks a city that a layout names or draws without writing its time. */
    const val UNPLACED="Unplaced"
    val worlds=listOf(CITIES,"Home first",CITY_DIALS,"Day lines")
    /** An even grid, or the filmstrip chosen under Content. */
    const val ALBUM="Classic mosaic"
    val mosaics=listOf(ALBUM,MosaicArt.LEAD)
    /** The original screen time card. */
    const val SCREEN="Classic usage"
    val usages=listOf(SCREEN,"Total","Apps",UsageArt.WEEK)
    /** The original settings buttons. */
    const val CONTROLS="Classic controls"
    private const val BUTTONS="Control tiles"
    private const val MAIN="Main"
    val controls=listOf(CONTROLS,BUTTONS,"Round",MAIN)
    /** The original room list. */
    const val ROOM="Classic room"
    private const val ROOM_TILES="Room tiles"
    private const val CLIMATE="Climate"
    private const val LIGHTS="Lights"
    val rooms=listOf(ROOM,ROOM_TILES,CLIMATE,LIGHTS)
    /** The original app list. */
    const val APPS="Classic apps"
    private const val APP_NAMES="Names"
    private const val APP_CARDS="Cards"
    private const val APP_MAIN="Main app"
    val appLists=listOf(APPS,APP_NAMES,APP_CARDS,APP_MAIN)
    /** The original app grid. */
    const val GRID_CLASSIC="Classic grid"
    private const val GRID_TILES="App tiles"
    private const val GRID_LABELS="Labels"
    private const val GRID_MAIN="Main grid"
    val appGrids=listOf(GRID_CLASSIC,GRID_TILES,GRID_LABELS,GRID_MAIN)
    /** The original lines of text on the left, now sized to the card so they are never cut off. */
    const val WORDS="Classic text"
    val texts=listOf(WORDS,TextArt.CENTERED,TextArt.BAR,TextArt.CARD)
    private val kept=setOf(GRID_CLASSIC,APPS,ROOM,FRAME,CLASSIC,DASH,EVENTS,TASKS,CITIES,SCREEN,CONTROLS)
    /** Sizes where an original look has a composed layout after all, because its parts did not fit or drifted apart. */
    private fun redrawn(name:String,size:Size)=name==SCREEN && (size==Size.Short || size==Size.Large) || name==CONTROLS && size==Size.Large || name==ROOM && size!=Size.Square || name==APPS && size!=Size.Square || name==GRID_CLASSIC && (size==Size.Short || size==Size.Large)
    fun title(name:String)=when(name){CLOSING,"Ring tasks"->"Ring";DASH,EVENTS,TASKS,CITIES,ALBUM,SCREEN,CONTROLS,ROOM,APPS,GRID_CLASSIC,WORDS->"Classic";BUTTONS,ROOM_TILES,GRID_TILES->"Tiles";APP_MAIN,GRID_MAIN->MAIN;UsageArt.WEEK->"Week";else->name}
    val names=clocks+weathers+batteries+players+dials+monitors+months+countdowns+photos+vinyls+dashes+agendas+lists+worlds+mosaics+usages+controls+rooms+appLists+appGrids+texts
    private val cityHands get()=android.os.Build.VERSION.SDK_INT !in 1..30
    /** The designs to offer for a widget that follows a composed layout, with a heading. */
    fun looks(p:Preset)=if(!follows(p))null else when(p.kit.home.sizes){
        in clocks->"Clock design" to clocks
        in weathers->"Weather design" to weathers
        in batteries->"Battery design" to batteries
        in players->"Player design" to players
        in dials->"Clock design" to dials
        in monitors->"Monitor design" to monitors
        in months->"Month design" to months
        in countdowns->"Countdown design" to countdowns
        in photos->"Photo design" to photos
        in vinyls->"Player design" to vinyls
        in dashes->"Dashboard design" to dashes
        in agendas->"Agenda design" to agendas
        in lists->"List design" to lists
        in mosaics->"Mosaic design" to mosaics
        in usages->"Screen time design" to usages
        in controls->"Button design" to controls
        in rooms->"Room design" to rooms
        in appLists->"List design" to appLists
        in appGrids->"Grid design" to appGrids
        in texts->"Text design" to texts
        in worlds->"Clock design" to if(cityHands)worlds else worlds-CITY_DIALS
        else->null
    }
    fun note(name:String)=when(name){
        "Column"->"At 2×1 and 4×4 this uses the Week design."
        "Split"->"Made for one-row widgets. Taller sizes use the Week design."
        else->null
    }
    /** Layers that only some sizes have room for. The square and wide canvases leave them out. */
    const val EXTRA="Sizes"

    enum class Size(val width:Int,val height:Int){ Short(180,108), Square(180,180), Row(370,108), Wide(370,217), Large(370,434) }

    /** Launchers disagree about dp, so shape decides first and width only separates two cells from four. */
    fun size(width:Int,height:Int):Size {
        val ratio=width.toFloat()/height.coerceAtLeast(1)
        return when{
            ratio>=2.4f->if(width>=260)Size.Row else Size.Short
            ratio>=1.2f->if(width>=300 || height>150)Size.Wide else Size.Short
            width>=300 && height>=300->Size.Large
            else->Size.Square
        }
    }

    /** A place on the sheet in dp: left, vertical middle, width and type size. Pictures give a height instead. */
    private class Spot(val x:Int,val middle:Float,val width:Int,val type:Int,val align:String,val height:Int,val option:String,val value:String,val quiet:Boolean=false)
    private fun type(x:Int,middle:Int,width:Int,size:Int,align:String="Left",option:String="",value:String="",height:Int=0)=Spot(x,middle.toFloat(),width,size,align,height,option,value)
    private fun picture(x:Int,y:Int,width:Int,height:Int,option:String="",value:String="")=Spot(x,y+height/2f,width,0,"",height,option,value)

    private val week=mapOf(
        Size.Short to mapOf("Clock" to type(16,35,104,38),"Date" to type(112,35,50,15,"Right","Short weekday"),
            "Calendar" to picture(10,62,160,26,NocturneArt.DATES)),
        Size.Square to mapOf("Clock" to type(17,46,146,52),"Date" to type(18,89,90,16),"Date 2" to type(104,89,58,15,"Right"),
            "Calendar" to picture(10,110,160,58,NocturneArt.EVEN)),
        Size.Row to mapOf("Clock" to type(17,55,146,52),"Calendar" to picture(168,20,190,68,NocturneArt.EVEN)),
        Size.Wide to mapOf("Clock" to type(15,62,226,78),"Date" to type(242,45,110,19,"Right"),"Date 2" to type(242,71,110,16,"Right","Long date"),
            "Calendar" to picture(10,116,350,82,NocturneArt.EVEN)),
        Size.Large to mapOf("Clock" to type(15,70,250,92),"Date" to type(252,50,100,19,"Right"),"Date 2" to type(252,76,100,16,"Right","Month"),
            "Calendar" to picture(10,136,350,284)))
    private val column=week+mapOf(
        Size.Square to mapOf("Icon" to picture(20,18,22,22),"Clock" to type(17,86,150,56),
            "Date" to type(18,130,144,18),"Date 2" to type(18,153,144,15)),
        Size.Row to mapOf("Clock" to type(17,54,200,68),"Date" to type(222,42,130,18,"Right"),"Date 2" to type(222,67,130,15,"Right","Long date")),
        Size.Wide to mapOf("Icon" to picture(20,20,24,24),"Clock" to type(16,108,260,88),"Date" to type(18,176,208,18,option=TwoTone.DATE),
            "System info" to type(222,176,130,16,"Right")))
    private val split=week+mapOf(
        Size.Short to mapOf("Clock" to type(17,54,146,60,option=TwoTone.CLOCK)),
        Size.Row to mapOf("Clock" to type(17,55,200,72,option=TwoTone.CLOCK),"Date" to type(222,42,130,18,"Right"),
            "Date 2" to type(222,67,130,15,"Right","Long date")))

    // Weather layers in order: sky, temperature, condition, humidity, wide hours, high and low, feels like, wind, chart.
    private const val SKY="Weather"
    private const val HEAT="Weather 2"
    private const val TEXT="Weather 3"
    private const val DAMP="Weather 4"
    private const val PEAKS="Weather 6"
    private const val FEELS="Weather 7"
    private const val WIND="Weather 8"
    private const val CHART="Weather 9"
    private fun heat(x:Int,middle:Int,width:Int,size:Int)=type(x,middle,width,size,value=WeatherCharts.BARE)
    private fun stat(x:Int,y:Int,width:Int,align:String)=type(x,y+21,width,15,align,value=WeatherCharts.STAT,height=42)
    private fun hourly(x:Int,y:Int,width:Int,height:Int,kind:String)=picture(x,y,width,height,"Hourly",kind)
    private val heading=mapOf(HEAT to heat(16,70,172,92),SKY to picture(186,45,48,48),
        TEXT to type(236,49,116,19,"Right"),PEAKS to type(222,76,130,16,"Right"))

    private val now=mapOf(
        Size.Short to mapOf(HEAT to heat(17,43,110,46),SKY to picture(128,22,34,34),TEXT to type(18,82,60,15),PEAKS to type(74,82,88,14,"Right")),
        Size.Square to mapOf(SKY to picture(15,15,34,34),HEAT to heat(17,87,146,58),TEXT to type(18,131,144,18),DAMP to type(18,154,144,15)),
        Size.Row to mapOf(HEAT to heat(17,54,128,68),SKY to picture(142,32,44,44),TEXT to type(206,42,146,18,"Right"),PEAKS to type(206,67,146,15,"Right")),
        Size.Wide to mapOf(SKY to picture(14,15,36,36),HEAT to heat(16,106,200,88),TEXT to type(18,176,232,20,value=WeatherCharts.LINE),
            FEELS to stat(252,22,100,"Right"),DAMP to stat(252,80,100,"Right"),WIND to stat(252,138,100,"Right")),
        Size.Large to mapOf(SKY to picture(14,16,40,40),HEAT to heat(15,114,240,104),TEXT to type(18,191,334,21,value=WeatherCharts.LINE),
            CHART to hourly(8,232,354,76,WeatherCharts.HOURS),
            FEELS to stat(18,350,108,"Left"),DAMP to stat(140,350,108,"Left"),WIND to stat(258,350,104,"Left")))
    private val hours=mapOf(
        Size.Short to mapOf(HEAT to heat(17,31,100,34),SKY to picture(130,14,34,34),CHART to hourly(10,56,160,40,WeatherCharts.GLANCE)),
        Size.Square to mapOf(HEAT to heat(17,44,106,48),SKY to picture(122,23,42,42),TEXT to type(18,82,144,16),CHART to hourly(10,102,160,64,WeatherCharts.HOURS)),
        Size.Row to mapOf(HEAT to heat(17,45,100,46),TEXT to type(18,80,98,15),CHART to hourly(120,18,242,72,WeatherCharts.HOURS)),
        Size.Wide to mapOf(HEAT to heat(16,57,136,70),SKY to picture(150,36,44,44),TEXT to type(206,42,146,19,"Right"),PEAKS to type(206,69,146,16,"Right"),
            CHART to hourly(8,114,354,82,WeatherCharts.HOURS)),
        Size.Large to heading+mapOf(CHART to hourly(8,136,354,82,WeatherCharts.HOURS),"Weather 10" to picture(20,244,330,172,value=WeatherCharts.DAYS)))
    private val range=mapOf(
        Size.Short to mapOf(HEAT to heat(17,36,110,38),SKY to picture(128,18,36,36),CHART to picture(20,64,140,32,"Today high / low",WeatherCharts.TODAY)),
        Size.Square to mapOf(HEAT to heat(17,42,100,44),SKY to picture(124,22,40,40),CHART to hourly(10,76,160,92,WeatherCharts.BARS)),
        Size.Row to mapOf(HEAT to heat(17,46,110,54),TEXT to type(18,83,104,15),CHART to hourly(130,10,232,90,WeatherCharts.BARS)),
        Size.Wide to mapOf(HEAT to heat(16,59,130,70),SKY to picture(14,98,42,42),TEXT to type(18,161,120,19),PEAKS to type(18,186,120,15),
            CHART to hourly(142,18,220,180,WeatherCharts.BARS)),
        Size.Large to heading+mapOf(CHART to picture(20,136,330,276)))

    // Battery layers in order: percent, charge picture; status, temperature, other readings.
    private const val CHARGE="Battery 2"
    private const val STATUS="System info"
    private const val WARMTH="System info 2"
    private const val MORE="System info 3"
    private fun words(x:Int,middle:Int,width:Int,size:Int,align:String="Left")=type(x,middle,width,size,align,value=BatteryParts.PLAIN)
    private fun charge(x:Int,y:Int,width:Int,height:Int,kind:String)=picture(x,y,width,height,value=kind)

    private val level=mapOf(
        Size.Short to mapOf("Battery" to type(17,42,106,44),"Icon" to picture(136,29,24,24),CHARGE to charge(20,78,140,6,BatteryParts.LINE)),
        Size.Square to mapOf("Icon" to picture(18,18,28,28),"Battery" to type(17,86,146,56),STATUS to words(18,130,144,18),
            CHARGE to charge(20,151,140,6,BatteryParts.LINE)),
        Size.Row to mapOf("Battery" to type(17,53,180,64),STATUS to words(206,39,146,18,"Right"),WARMTH to words(206,63,146,15,"Right"),
            CHARGE to charge(210,82,140,6,BatteryParts.LINE)),
        Size.Wide to mapOf("Icon" to picture(18,20,30,30),"Battery" to type(16,106,226,88),STATUS to stat(232,62,120,"Right"),WARMTH to stat(232,112,120,"Right"),
            CHARGE to charge(20,178,330,8,BatteryParts.LINE)),
        Size.Large to mapOf("Icon" to picture(18,22,32,32),"Battery" to type(15,122,330,112),STATUS to words(18,200,330,22),
            CHARGE to charge(20,226,330,10,BatteryParts.LINE),MORE to charge(20,250,330,168,BatteryParts.LIST)))
    private val ring=mapOf(
        Size.Short to mapOf(CHARGE to charge(18,18,72,72,BatteryParts.RING),"Icon" to picture(41,41,26,26),"Battery" to type(102,41,70,30),
            STATUS to words(102,71,70,13)),
        Size.Square to mapOf(CHARGE to charge(20,20,140,140,BatteryParts.RING),"Battery" to type(40,90,100,36,"Center"),"Icon" to picture(79,118,22,22)),
        Size.Row to mapOf(CHARGE to charge(18,16,76,76,BatteryParts.RING),"Battery" to type(28,54,56,20,"Center"),
            "Text" to type(106,44,84,18),STATUS to words(106,66,84,15),MORE to charge(206,16,148,76,BatteryParts.SECOND)),
        Size.Wide to mapOf(CHARGE to charge(26,26,164,164,BatteryParts.RING),"Battery" to type(48,108,120,44,"Center"),"Icon" to picture(96,142,24,24),
            STATUS to words(212,54,142,21),WARMTH to stat(212,82,140,"Left"),MORE to charge(214,138,138,42,BatteryParts.FACT)),
        Size.Large to mapOf(CHARGE to charge(67,34,236,236,BatteryParts.RING),"Battery" to type(95,150,180,66,"Center"),STATUS to words(105,203,160,17,"Center"),
            MORE to charge(20,296,330,104,BatteryParts.TRIO)))
    private val cells=mapOf(
        Size.Short to mapOf("Battery" to type(17,34,106,36),"Icon" to picture(134,20,28,28),CHARGE to charge(18,66,144,24,BatteryParts.CELLS)),
        Size.Square to mapOf("Battery" to type(17,44,146,48),STATUS to words(18,84,144,16),CHARGE to charge(18,110,144,50,BatteryParts.CELLS)),
        Size.Row to mapOf("Battery" to type(17,45,114,46),STATUS to words(18,82,112,15),CHARGE to charge(138,26,214,56,BatteryParts.CELLS)),
        Size.Wide to mapOf("Battery" to type(16,58,200,72),STATUS to words(212,42,140,19,"Right"),WARMTH to words(212,68,140,16,"Right"),
            CHARGE to charge(18,116,334,80,BatteryParts.CELLS)),
        Size.Large to mapOf("Battery" to type(15,72,226,96),STATUS to words(226,50,126,19,"Right"),WARMTH to words(226,76,126,16,"Right"),
            CHARGE to charge(20,148,330,266,BatteryParts.CELLS)))

    private const val PLAY="Play / pause"
    private fun title(x:Int,middle:Int,width:Int,size:Int,align:String="Left")=type(x,middle,width,size,align)
    private val folded=type(106,38,68,16,value=PlayerParts.WRAP,height=44)
    private fun around(x:Int,y:Int,box:Int,option:String="")=picture(x-box/2,y-box/2,box,box,option)
    private fun controls(x:Int,y:Int,gap:Int,box:Int)=mapOf("Previous" to around(x-gap,y,box),PLAY to around(x,y,box),"Next" to around(x+gap,y,box))
    private val cover=mapOf(
        Size.Short to mapOf("Album art" to picture(12,12,84,84,PlayerParts.ART),"Track title" to folded,PLAY to around(118,80,36),"Next" to around(154,80,36)),
        Size.Square to mapOf("Album art" to picture(0,0,180,180,"Sleeve"),"Shape" to picture(0,70,180,110),
            "Track title" to title(14,133,112,17),"Artist" to title(14,154,112,14),PLAY to around(150,146,44)),
        Size.Row to controls(300,54,36,36)+mapOf("Album art" to picture(12,12,84,84,PlayerParts.ART),"Track title" to title(110,31,130,18),
            "Artist" to title(110,53,130,14),"Progress" to picture(112,77,122,10)),
        Size.Wide to controls(285,165,44,40)+mapOf("Album art" to picture(14,14,189,189,PlayerParts.ART),"Track title" to title(219,38,135,20),
            "Artist" to title(219,63,135,15),"Progress" to picture(221,97,130,10),"Text" to title(219,118,64,12),"Text 2" to title(287,118,66,12,"Right")),
        Size.Large to controls(185,404,76,44)+mapOf("Album art" to picture(14,14,342,270,PlayerParts.ART),"Track title" to title(18,316,334,24),
            "Artist" to title(18,343,334,17),"Progress" to picture(20,366,330,10)))
    private val record=mapOf(
        Size.Short to mapOf("Album art" to picture(0,0,96,108,PlayerParts.EDGE),"Track title" to folded,PLAY to around(118,80,36),"Next" to around(154,80,36)),
        Size.Square to mapOf("Album art" to picture(28,14,124,124,PlayerParts.DISC),"Track title" to title(16,156,112,15),PLAY to around(152,156,40)),
        Size.Row to controls(306,54,34,34)+mapOf("Album art" to picture(0,0,130,108,PlayerParts.EDGE),"Track title" to title(144,31,108,18),
            "Artist" to title(144,53,108,14),"Progress" to picture(146,77,100,10)),
        Size.Wide to controls(292,160,40,40)+mapOf("Album art" to picture(0,0,218,217,PlayerParts.EDGE),"Track title" to title(232,42,122,19),
            "Artist" to title(232,67,122,15),"Progress" to picture(234,99,116,10)),
        Size.Large to controls(185,405,76,44)+mapOf("Album art" to picture(54,21,262,262,PlayerParts.DISC),"Track title" to title(20,318,330,24,"Center"),
            "Artist" to title(20,345,330,17,"Center"),"Progress" to picture(60,368,250,10)))
    private val wave=mapOf(
        Size.Short to mapOf("Track title" to title(18,25,144,16),"Music bars" to picture(20,48,100,42),PLAY to around(148,70,40)),
        Size.Square to controls(90,153,58,38)+mapOf("Track title" to title(18,28,144,18),"Artist" to title(18,51,144,14),"Music bars" to picture(20,74,140,52)),
        Size.Row to mapOf("Track title" to title(18,32,108,18),"Artist" to title(18,54,108,14),"Text" to title(18,80,60,12),
            "Music bars" to picture(134,28,134,52),PLAY to around(300,54,36),"Next" to around(336,54,36)),
        Size.Wide to controls(185,186,52,40)+mapOf("Album art" to picture(20,18,52,52,PlayerParts.ART),"Track title" to title(84,33,266,19),
            "Artist" to title(84,57,266,15),"Music bars" to picture(20,88,330,58),"Text" to title(18,186,60,13),"Text 2" to title(290,186,62,13,"Right")),
        Size.Large to controls(185,370,86,44)+mapOf(PLAY to around(185,370,64,PlayerParts.BUTTON),"Album art" to picture(20,20,96,96,PlayerParts.ART),
            "Track title" to title(132,53,218,24),"Artist" to title(132,83,218,17),"Music bars" to picture(20,150,330,140),
            "Text" to title(18,314,80,14),"Text 2" to title(272,314,80,14,"Right")))

    private const val DIAL="Analog clock"
    private const val POWER="Battery 2"
    private fun dial(x:Int,y:Int,side:Int,face:String)=picture(x,y,side,side,face)
    private val beside=mapOf(POWER to type(110,46,68,24),"Date 2" to type(110,71,68,15,option="Short day"))
    private val hands=mapOf(
        Size.Short to beside+mapOf(DIAL to dial(16,14,80,ClockFaces.TICKS)),
        Size.Square to mapOf(DIAL to dial(36,16,108,ClockFaces.TICKS),POWER to type(18,147,70,20),"Date 2" to type(90,147,72,16,"Right","Short day")),
        Size.Row to mapOf(DIAL to dial(20,12,84,ClockFaces.TICKS),"Date" to type(128,41,112,20),"Date 2" to type(128,65,112,15),
            POWER to type(242,46,110,38,"Right"),STATUS to words(242,76,110,13,"Right")),
        Size.Wide to mapOf(DIAL to dial(22,22,172,ClockFaces.FINE),"Date" to type(220,47,132,22),"Date 2" to type(220,73,132,16),
            POWER to type(219,138,132,44),"Battery 3" to charge(222,172,128,6,BatteryParts.LINE)),
        Size.Large to mapOf(DIAL to dial(57,30,256,ClockFaces.FINE),"Date" to type(18,332,190,24),"Date 2" to type(18,360,190,17),
            POWER to type(212,335,140,38,"Right"),STATUS to words(212,363,140,15,"Right"),"Battery 3" to charge(20,396,330,8,BatteryParts.LINE)))
    private val orbit=mapOf(
        Size.Short to beside+mapOf(DIAL to dial(14,12,84,ClockFaces.RING)),
        Size.Square to mapOf(DIAL to dial(16,16,148,ClockFaces.RING)),
        Size.Row to mapOf(DIAL to dial(16,10,88,ClockFaces.RING),POWER to type(124,45,112,38),STATUS to words(125,76,110,15),
            "Date" to type(240,42,112,19,"Right"),"Date 2" to type(236,66,116,15,"Right")),
        Size.Wide to mapOf(DIAL to dial(19,19,178,ClockFaces.RING),POWER to type(219,71,135,52),STATUS to words(220,115,134,18),
            "Date 2" to type(220,155,136,15,option="Full line")),
        Size.Large to mapOf(DIAL to dial(45,26,280,ClockFaces.RING),POWER to type(18,366,170,46),STATUS to words(18,400,170,16),
            "Date" to type(190,366,162,22,"Right"),"Date 2" to type(190,400,162,17,"Right")))
    private val numbers=mapOf(
        Size.Short to beside+mapOf(DIAL to dial(12,10,88,ClockFaces.NUMBERS)),
        Size.Square to mapOf(DIAL to dial(12,12,156,ClockFaces.NUMBERS)),
        Size.Row to mapOf(DIAL to dial(16,8,92,ClockFaces.NUMBERS),"Date" to type(130,41,120,20),"Date 2" to type(130,65,120,15),
            POWER to type(252,54,100,26,"Right")),
        Size.Wide to mapOf(DIAL to dial(17,15,186,ClockFaces.NUMBERS),"Date" to type(228,59,124,48,option="Short weekday"),"Date 2" to type(230,105,122,18),
            STATUS to type(230,168,126,14,value=BatteryParts.LEVEL)),
        Size.Large to mapOf(DIAL to dial(43,24,284,ClockFaces.ALL),"Date" to type(18,358,190,30),"Date 2" to type(18,392,190,18),
            POWER to type(212,358,140,30,"Right"),STATUS to words(212,392,140,16,"Right")))

    // System monitor layers: an icon, name and percent for each reading, then its gauge and its detail.
    private val monitored=listOf("Battery","Memory","Storage")
    private fun nth(kind:String,n:Int)=if(n==1)kind else "$kind $n"
    private fun each(part:(Int)->Map<String,Spot>)=monitored.indices.map(part).reduce{a,b->a+b}
    private fun glyph(i:Int,x:Int,y:Int,side:Int)=nth("Icon",i+1) to picture(x-side/2,y-side/2,side,side,"Plain")
    private fun label(i:Int,x:Int,middle:Int,width:Int,size:Int,align:String="Left",quiet:Boolean=false)=
        nth("Text",i*2+1) to Spot(x,middle.toFloat(),width,size,align,0,"","",quiet)
    private fun share(i:Int,x:Int,middle:Int,width:Int,size:Int,align:String="Left")=nth("Text",i*2+2) to type(x,middle,width,size,align)
    private fun gauge(i:Int,x:Int,y:Int,width:Int,height:Int,kind:String)=nth("System info",i+1) to picture(x,y,width,height,value=kind)
    private fun around(i:Int,x:Int,y:Int,side:Int)=gauge(i,x-side/2,y-side/2,side,side,BatteryParts.RING)
    private fun about(i:Int,x:Int,middle:Int,width:Int,size:Int,align:String="Left")=nth("System info",i+4) to type(x,middle,width,size,align)
    private const val NEST="System info 7"
    private const val FACTS="System info 8"
    private val lines=mapOf(
        Size.Short to each{i->mapOf(glyph(i,29,26+i*28,17),gauge(i,48,23+i*28,70,6,BatteryParts.LINE),share(i,118,26+i*28,46,14,"Right"))},
        Size.Square to each{i->mapOf(label(i,18,32+i*50,90,15),share(i,108,32+i*50,54,16,"Right"),gauge(i,20,47+i*50,140,6,BatteryParts.LINE))},
        Size.Row to each{i->mapOf(label(i,18+i*116,30,102,14,quiet=true),share(i,18+i*116,54,102,26),gauge(i,20+i*116,79,98,6,BatteryParts.LINE))},
        Size.Wide to each{i->mapOf(glyph(i,31,40+i*58,22),label(i,52,40+i*58,80,18),about(i,138,40+i*58,136,14),share(i,276,40+i*58,76,20,"Right"),
            gauge(i,20,61+i*58,330,6,BatteryParts.LINE))},
        Size.Large to each{i->mapOf(glyph(i,33,38+i*92,26),label(i,58,38+i*92,180,20),share(i,242,38+i*92,110,28,"Right"),
            gauge(i,20,62+i*92,330,8,BatteryParts.LINE),about(i,18,86+i*92,330,15))}+mapOf(FACTS to picture(20,296,330,120)))
    private val rings=mapOf(
        Size.Short to each{i->mapOf(around(i,36+i*54,44,46),glyph(i,36+i*54,44,18),share(i,9+i*54,84,54,14,"Center"))},
        Size.Square to mapOf(NEST to picture(16,16,148,148),share(0,56,90,68,20,"Center")),
        Size.Row to each{i->mapOf(around(i,44+i*116,54,52),glyph(i,44+i*116,54,20),share(i,75+i*116,44,60,19),label(i,76+i*116,66,60,12,quiet=true))},
        Size.Wide to each{i->mapOf(around(i,72+i*113,86,96),share(i,36+i*113,86,72,24,"Center"),label(i,17+i*113,158,110,16,"Center"),
            about(i,17+i*113,180,110,12,"Center"))},
        Size.Large to each{i->mapOf(glyph(i,32,302+i*44,22),label(i,54,302+i*44,80,18),about(i,140,302+i*44,136,14))}+
            mapOf(NEST to picture(67,30,236,236),share(0,130,148,110,42,"Center"),"Text 7" to type(276,302,76,20,"Right"),share(1,276,346,76,20,"Right"),share(2,276,390,76,20,"Right")))
    private val tanks=mapOf(
        Size.Short to each{i->mapOf(gauge(i,18+i*27,18,20,72,BatteryParts.TANK))}+mapOf(share(0,104,42,72,26),label(0,105,68,70,14,quiet=true)),
        Size.Square to each{i->mapOf(gauge(i,20+i*50,18,40,118,BatteryParts.TANK),glyph(i,40+i*50,155,20))},
        Size.Row to each{i->mapOf(gauge(i,20+i*116,18,32,72,BatteryParts.TANK),share(i,60+i*116,42,74,24),label(i,61+i*116,68,73,14,quiet=true))},
        Size.Wide to each{i->mapOf(gauge(i,20+i*113,20,104,112,BatteryParts.TANK),share(i,18+i*113,154,106,24),label(i,18+i*113,181,106,15,quiet=true))},
        Size.Large to each{i->mapOf(gauge(i,20+i*113,20,104,262,BatteryParts.TANK),glyph(i,33+i*113,308,24),share(i,17+i*113,344,108,30),
            label(i,18+i*113,374,108,16),about(i,18+i*113,397,108,12))})

    // Month layers: the calendar, its day, weekday, month and year, then the grouped date and a line of detail.
    private const val GROUP="Calendar 2"
    private const val NOTE="Calendar 3"
    private const val DAY="Date"
    private const val NAMED="Date 2"
    private const val MONTH="Date 3"
    private const val ANNUAL="Date 4"
    private fun sheetOf(x:Int,y:Int,width:Int,height:Int,option:String,size:Int=0)=Spot(x,y+height/2f,width,size,"Left",height,option,"")
    private fun group(x:Int,y:Int,width:Int,height:Int,option:String,size:Int,align:String="Center")=Spot(x,y+height/2f,width,size,align,height,option,"")
    private val grid=mapOf(
        Size.Short to mapOf(MONTH to type(18,25,100,17),ANNUAL to type(112,25,50,14,"Right"),"Calendar" to sheetOf(10,46,160,51,MonthArt.THIS,14)),
        Size.Square to mapOf("Calendar" to sheetOf(10,15,160,152,MonthArt.GRID,12)),
        Size.Row to mapOf(MONTH to type(18,44,130,26),ANNUAL to type(19,70,100,15),"Calendar" to sheetOf(150,11,208,87,MonthArt.NEXT,14)),
        Size.Wide to mapOf(MONTH to type(18,34,122,24),ANNUAL to type(18,60,100,16),NAMED to type(18,162,122,17),NOTE to type(18,185,120,15,option=MonthArt.NUMBER),
            "Calendar" to sheetOf(142,13,216,191,MonthArt.GRID,14)),
        Size.Large to mapOf(MONTH to type(18,42,240,32),ANNUAL to type(262,42,90,20,"Right"),"Calendar" to sheetOf(10,76,350,342,MonthArt.GRID,18)))
    private val today=mapOf(
        Size.Short to mapOf(GROUP to group(10,27,160,53,MonthArt.SHORT,20)),
        Size.Square to mapOf(NAMED to type(10,31,160,18,"Center"),DAY to type(10,90,160,96,"Center"),
            MONTH to Spot(10,149f,160,17,"Center",0,"","",true)),
        Size.Row to mapOf(GROUP to group(18,26,192,56,MonthArt.NAMES,18,"Left"),"Calendar" to sheetOf(214,27,146,52,MonthArt.THIS,13)),
        Size.Wide to mapOf(GROUP to group(15,27,340,98,MonthArt.WEEK,22),"Calendar" to sheetOf(10,148,350,59,MonthArt.THIS,16)),
        Size.Large to mapOf(GROUP to group(15,37,340,108,MonthArt.YEAR,24),"Calendar" to sheetOf(10,179,350,240,MonthArt.GRID,16)))
    private val dots=mapOf(
        Size.Short to mapOf(MONTH to type(18,26,144,17,option="Long date"),"Calendar" to sheetOf(14,42,152,54,MonthArt.ROWS)),
        Size.Square to mapOf(MONTH to type(18,29,104,17),DAY to type(122,29,40,17,"Right"),"Calendar" to sheetOf(12,46,156,122,MonthArt.DOTS)),
        Size.Row to mapOf(MONTH to type(10,42,126,24,"Center"),NOTE to type(10,69,126,15,"Center"),"Calendar" to sheetOf(146,18,208,72,MonthArt.ROWS)),
        Size.Wide to mapOf(DAY to type(10,78,130,80,"Center"),MONTH to type(10,132,130,20,"Center"),NOTE to type(10,163,130,15,"Center"),
            "Calendar" to sheetOf(150,16,206,186,MonthArt.DOTS)),
        Size.Large to mapOf(MONTH to type(18,42,240,32,option="Long date"),NOTE to type(262,42,90,18,"Right",MonthArt.LEFT_SHORT),
            "Calendar" to sheetOf(12,80,346,340,MonthArt.DOTS)))

    /** The countdown draws its whole card, title included, so it can center them together. */
    private fun until(look:String)=Size.entries.associateWith{mapOf("Countdown" to picture(0,0,it.width,it.height,CountdownArt.option(look,it)))}

    private fun pictured(look:String)=Size.entries.associateWith{mapOf("Photo" to picture(0,0,it.width,it.height,PhotoArt.option(look,it)))}
    /** These draw their title themselves, so its layer goes along unseen. */
    private val titled=countdowns+photos+(usages-SCREEN)+texts

    private val deck=mapOf(
        Size.Short to mapOf("Album art" to picture(10,10,104,88,PlayerParts.DECK),PLAY to around(148,54,44)),
        Size.Square to mapOf("Album art" to picture(10,16,160,136,PlayerParts.DECK),PLAY to around(156,155,40)),
        Size.Row to controls(308,54,36,34)+mapOf("Album art" to picture(12,10,104,88,PlayerParts.DECK),"Track title" to title(126,42,126,19,"Center"),
            "Artist" to title(126,66,126,15,"Center")),
        Size.Wide to controls(294,150,44,40)+mapOf("Album art" to picture(14,17,215,182,PlayerParts.DECK),"Track title" to title(229,59,130,21,"Center"),
            "Artist" to title(229,86,130,16,"Center")),
        Size.Large to controls(185,403,76,44)+mapOf("Album art" to picture(12,20,346,292,PlayerParts.DECK),"Track title" to title(20,337,330,26,"Center"),
            "Artist" to title(20,366,330,18,"Center")))
    private val slip=mapOf(
        Size.Short to mapOf("Album art" to picture(14,14,104,80,PlayerParts.SLEEVE),PLAY to around(148,54,44)),
        Size.Square to mapOf("Album art" to picture(20,16,140,104,PlayerParts.SLEEVE),"Track title" to title(14,140,152,17,"Center"),"Artist" to title(14,161,152,14,"Center")),
        Size.Row to controls(308,54,36,34)+mapOf("Album art" to picture(14,14,104,80,PlayerParts.SLEEVE),"Track title" to title(126,42,126,19,"Center"),
            "Artist" to title(126,66,126,15,"Center")),
        Size.Wide to controls(296,152,44,40)+mapOf("Album art" to picture(18,26,211,165,PlayerParts.SLEEVE),"Track title" to title(233,58,126,20,"Center"),
            "Artist" to title(233,84,126,16,"Center")),
        Size.Large to controls(185,405,76,42)+mapOf("Album art" to picture(23,28,324,252,PlayerParts.SLEEVE),"Track title" to title(20,319,330,26,"Center"),
            "Artist" to title(20,347,330,18,"Center"),"Progress" to picture(60,370,250,10)))
    private val close=mapOf(
        Size.Short to mapOf("Album art" to picture(105,0,75,108,PlayerParts.RIGHT),
            "Track title" to type(6,36,100,17,"Center",value=PlayerParts.WRAP,height=46),PLAY to around(54,82,40)),
        Size.Square to mapOf("Album art" to picture(0,80,180,100,PlayerParts.BOTTOM),"Track title" to title(14,31,152,18,"Center"),"Artist" to title(14,55,152,14,"Center")),
        Size.Row to controls(208,54,36,34)+mapOf("Album art" to picture(265,0,105,108,PlayerParts.RIGHT),"Track title" to title(14,42,136,20,"Center"),
            "Artist" to title(14,67,136,15,"Center")),
        Size.Wide to controls(106,154,54,42)+mapOf("Album art" to picture(210,0,160,217,PlayerParts.RIGHT),"Track title" to title(14,62,184,24,"Center"),
            "Artist" to title(14,92,184,17,"Center")),
        Size.Large to controls(185,138,76,44)+mapOf("Album art" to picture(0,199,370,235,PlayerParts.BOTTOM),"Track title" to title(20,45,330,30,"Center"),
            "Artist" to title(20,77,330,19,"Center")))

    // Dashboard layers: a reading for each source, the date, weather, next event and the thin lines between groups.
    const val RULE="Divider"
    private const val SUN="Weather"
    private const val EVENT="Agenda"
    private val wholeDay=listOf("System info 3","System info 4","System info 5","System info 6")
    private fun figure(i:Int,x:Int,y:Int,width:Int,height:Int,size:Int,kind:String)=wholeDay[i] to Spot(x,y+height/2f,width,size,"",height,"",kind)
    private fun rule(n:Int,x:Int,y:Int,width:Int,height:Int)=nth("Shape",n) to picture(x,y,width,height)
    private fun part(x:Int,y:Int,width:Int,height:Int,size:Int,kind:String)=Spot(x,y+height/2f,width,size,"",height,"",kind)
    private fun tiled(size:Size,type:Int,kind:String,columns:Int=2):Map<String,Spot>{
        val rows=4/columns
        val w=(size.width-16-8*(columns-1))/columns;val h=(size.height-16-8*(rows-1))/rows
        return (0..3).associate{figure(it,8+it%columns*(w+8),8+it/columns*(h+8),w,h,type,kind)}
    }
    private val tiles=mapOf(Size.Short to tiled(Size.Short,21,DashArt.TILE_BARE),Size.Square to tiled(Size.Square,27,DashArt.TILE),
        Size.Row to tiled(Size.Row,27,DashArt.TILE,4),Size.Wide to tiled(Size.Wide,40,DashArt.TILE),Size.Large to tiled(Size.Large,58,DashArt.TILE_ICON))
    /** The other three readings in a row. */
    private fun trio(x:Int,y:Int,width:Int,height:Int,size:Int,kind:String=DashArt.FIGURE)=(0..2).associate{figure(it+1,x+it*width/3,y,width/3,height,size,kind)}
    private fun between(x:Int,y:Int,width:Int,height:Int)=mapOf(rule(2,x+width/3,y,1,height),rule(3,x+2*width/3,y,1,height))
    private val headline=mapOf(
        Size.Short to trio(21,69,138,30,16,DashArt.FIGURE_BARE).mapValues{(_,s)->Spot(s.x,s.middle,s.width,s.type,"",s.height,"",s.value,true)}+
            mapOf(figure(0,10,6,160,62,46,DashArt.FIGURE_BARE)),
        Size.Square to trio(6,116,168,50,18)+between(6,127,168,28)+mapOf(figure(0,8,8,164,104,62,DashArt.FIGURE)),
        Size.Row to trio(150,16,212,76,23)+between(150,35,212,38)+mapOf(figure(0,8,8,132,92,52,DashArt.FIGURE),rule(1,146,26,1,56)),
        Size.Wide to trio(14,144,342,62,26)+between(14,158,342,34)+mapOf(figure(0,14,14,342,116,88,DashArt.FIGURE),rule(1,20,138,330,1)),
        Size.Large to trio(14,318,342,96,38)+between(14,339,342,54)+mapOf(figure(0,14,26,342,250,138,DashArt.FIGURE_ICON),rule(1,24,306,322,1)))
    private val morning=mapOf(
        Size.Short to mapOf("Date 2" to type(8,45,76,58,"Center"),"Date" to Spot(8,81f,76,16,"Center",0,"Short weekday","",true),rule(1,90,24,1,60),
            SUN to part(94,22,82,30,18,DashArt.PAIR),wholeDay[0] to part(94,56,82,30,18,DashArt.PAIR)),
        Size.Square to mapOf("Date" to type(10,30,160,18,"Center"),"Date 2" to type(10,82,160,76,"Center"),rule(1,16,124,148,1),
            SUN to part(10,130,80,42,17,DashArt.PAIR),wholeDay[0] to part(90,130,80,42,17,DashArt.PAIR)),
        Size.Row to mapOf("Calendar" to group(8,31,150,46,MonthArt.NAMES,18),rule(1,166,26,1,56),
            SUN to part(172,14,92,80,21,DashArt.STACK),wholeDay[0] to part(266,14,92,80,21,DashArt.STACK)),
        Size.Wide to mapOf("Calendar" to group(15,27,340,78,MonthArt.NAMES,24),rule(1,20,134,330,1),SUN to part(8,138,118,74,20,DashArt.STACK),
            wholeDay[0] to part(126,138,118,74,20,DashArt.STACK),EVENT to part(244,138,118,74,20,DashArt.STACK)),
        Size.Large to mapOf("Date" to type(20,43,330,28,"Center"),"Date 2" to type(20,130,330,150,"Center"),"Date 3" to type(20,217,330,20,"Center"),
            rule(1,24,252,322,1),SUN to part(14,260,171,76,26,DashArt.LINES),wholeDay[0] to part(185,260,171,76,26,DashArt.LINES),
            rule(2,24,344,322,1),EVENT to part(20,350,330,72,20,DashArt.LINES)))

    private fun planned(look:String)=Size.entries.associateWith{mapOf("Agenda" to picture(0,0,it.width,it.height,value=AgendaArt.option(look,it)))}

    // World clocks: a plate with the names and lines, a ticking time for each city, and faces for Dials.
    private fun plate(look:String,size:Size)=mapOf("Shape 4" to picture(0,0,size.width,size.height,WorldArt.option(look,size)))
    private fun city(n:Int,x:Int,middle:Int,width:Int,size:Int,align:String="Center",quiet:Boolean=false)=nth("World clock",n) to Spot(x,middle.toFloat(),width,size,align,0,"","",quiet)
    private fun face(n:Int,x:Int,y:Int,side:Int)=nth(DIAL,n) to picture(x-side/2,y-side/2,side,side)
    private fun every(part:(Int)->Pair<String,Spot>)=(0..2).associate(part)
    private val homeFirst=mapOf(
        Size.Short to plate("Home first",Size.Short)+mapOf(city(1,6,45,96,40),city(2,108,26,70,18),city(3,108,72,70,18)),
        Size.Square to plate("Home first",Size.Square)+mapOf(city(1,8,52,164,62),city(2,4,138,86,21),city(3,90,138,86,21)),
        Size.Row to plate("Home first",Size.Row)+mapOf(city(1,8,46,160,62),city(2,176,45,94,26),city(3,270,45,94,26)),
        Size.Wide to plate("Home first",Size.Wide)+mapOf(city(1,20,67,330,96),city(2,20,168,165,30),city(3,185,168,165,30)),
        Size.Large to plate("Home first",Size.Large)+mapOf(city(1,20,138,330,136),city(2,14,346,171,50),city(3,185,346,171,50)))
    private val cityDials=mapOf(
        Size.Short to plate("Dials",Size.Short)+mapOf(face(1,48,46,66),face(2,132,46,66)),
        Size.Square to plate("Dials",Size.Square)+mapOf(face(1,48,50,68),face(2,132,50,68),face(3,136,146,54)),
        Size.Row to plate("Dials",Size.Row)+every{face(it+1,64+it*121,46,70)},
        Size.Wide to plate("Dials",Size.Wide)+every{face(it+1,68+it*117,80,104)}+every{city(it+1,12+it*117,180,112,15,quiet=true)},
        Size.Large to plate("Dials",Size.Large)+mapOf(face(1,185,116,188),face(2,100,314,112),face(3,270,314,112)))
    private val dayLines=mapOf(
        Size.Short to plate("Day lines",Size.Short)+mapOf(city(1,92,27,74,18,"Right"),city(2,92,75,74,18,"Right")),
        Size.Square to plate("Day lines",Size.Square)+every{city(it+1,92,27+it*54,74,18,"Right")},
        Size.Row to plate("Day lines",Size.Row)+every{city(it+1,20+it*116,56,98,26,"Left")},
        Size.Wide to plate("Day lines",Size.Wide)+every{city(it+1,240,36+it*64,110,24,"Right")},
        Size.Large to plate("Day lines",Size.Large)+every{city(it+1,198,66+it*130,150,46,"Right")})

    // Settings buttons, in the order they were chosen.
    private fun button(n:Int,x:Int,y:Int,width:Int,height:Int,size:Int,style:String)=nth("Settings shortcut",n+1) to part(x,y,width,height,size,style)
    private fun tiles(size:Size,columns:Int,rows:Int,type:Int,style:String=ControlArt.TILE):Map<String,Spot>{
        val w=(size.width-10-5*(columns-1))/columns;val h=(size.height-10-5*(rows-1))/rows
        return (0 until columns*rows).associate{button(it,5+it%columns*(w+5),5+it/columns*(h+5),w,h,type,style)}
    }
    private val buttons=mapOf(Size.Short to tiles(Size.Short,3,1,13,ControlArt.TILE_ICON),Size.Square to tiles(Size.Square,2,2,13),
        Size.Row to tiles(Size.Row,4,1,14),Size.Wide to tiles(Size.Wide,3,2,15),Size.Large to tiles(Size.Large,2,3,19))
    /** Circles of [d] with their first center at [x] and [y]. */
    private fun circles(count:Int,columns:Int,x:Int,y:Int,across:Int,down:Int,d:Int,type:Int)=(0 until count).associate{
        button(it,x+it%columns*across-across/2,y+it/columns*down-d/2,across,d+type*2,type,ControlArt.ROUND)}
    private val rounds=mapOf(Size.Short to (0..2).associate{button(it,13+it*54,31,46,46,13,ControlArt.ROUND_ICON)},
        Size.Square to circles(4,2,49,39,82,84,52,12),Size.Row to circles(4,4,53,43,88,0,54,13),
        Size.Wide to circles(6,3,70,52,115,98,60,14),Size.Large to circles(6,2,104,72,162,136,86,17))
    private val mains=mapOf(
        Size.Short to mapOf(button(0,5,5,85,98,14,ControlArt.TILE),button(1,95,5,80,47,13,ControlArt.TILE_ICON),button(2,95,57,80,46,13,ControlArt.TILE_ICON)),
        Size.Square to mapOf(button(0,5,5,170,85,17,ControlArt.TILE))+(0..2).associate{button(it+1,5+it*58,95,54,80,13,ControlArt.TILE_ICON)},
        Size.Row to mapOf(button(0,5,5,120,98,17,ControlArt.TILE))+(0..3).associate{button(it+1,146+it%2*114,13+it/2*42,108,40,15,ControlArt.LINE)},
        Size.Wide to mapOf(button(0,5,5,174,207,22,ControlArt.TILE))+(0..3).associate{button(it+1,202,9+it*50,152,49,18,ControlArt.LINE)},
        Size.Large to mapOf(button(0,5,5,360,172,26,ControlArt.TILE))+(0..4).associate{button(it+1,30,181+it*49,310,49,20,if(it<4)ControlArt.LINE_RULE else ControlArt.LINE)})

    // Room controls: the light, the scene, the temperature and the humidity. The style goes in the shape, since the value names the entity.
    private fun room(n:Int,x:Int,y:Int,width:Int,height:Int,size:Int,style:String)=nth("HA control",n+1) to part(x,y,width,height,size,style)
    private fun cards(size:Size,columns:Int,count:Int,type:Int):Map<String,Spot>{
        val rows=count/columns;val w=(size.width-10-5*(columns-1))/columns;val h=(size.height-10-5*(rows-1))/rows
        return (0 until count).associate{room(it,5+it%columns*(w+5),5+it/columns*(h+5),w,h,type,RoomArt.CARD)}
    }
    private val roomTiles=mapOf(Size.Short to cards(Size.Short,2,2,22),Size.Square to cards(Size.Square,2,4,17),
        Size.Row to cards(Size.Row,4,4,20),Size.Wide to cards(Size.Wide,2,4,27),Size.Large to cards(Size.Large,2,4,46))
    private val climate=mapOf(
        Size.Short to mapOf(room(2,8,14,106,56,52,RoomArt.LEAD),room(3,8,69,106,20,15,RoomArt.NOTE_VALUE),room(0,119,5,56,47,13,RoomArt.BUTTON_ICON),room(1,119,57,56,46,13,RoomArt.BUTTON_ICON)),
        Size.Square to mapOf(room(2,10,15,160,72,68,RoomArt.LEAD),room(3,14,82,152,20,14,RoomArt.NOTE),room(0,5,120,82,55,14,RoomArt.BUTTON_ICON),room(1,92,120,83,55,14,RoomArt.BUTTON_ICON)),
        Size.Row to mapOf(room(2,10,10,172,66,62,RoomArt.LEAD),room(3,10,71,172,20,14,RoomArt.NOTE),room(0,192,5,84,98,16,RoomArt.BUTTON_ICON),room(1,281,5,84,98,16,RoomArt.BUTTON_ICON)),
        Size.Wide to mapOf(room(2,12,42,180,104,98,RoomArt.LEAD),room(3,12,139,180,24,17,RoomArt.NOTE),room(0,202,5,163,101,18,RoomArt.BUTTON),room(1,202,111,163,101,18,RoomArt.BUTTON)),
        Size.Large to mapOf(room(2,20,42,330,164,150,RoomArt.LEAD_NAME),room(3,20,218,330,28,20,RoomArt.NOTE),room(0,5,290,177,139,21,RoomArt.BUTTON),room(1,187,290,178,139,21,RoomArt.BUTTON)))
    private val lights=mapOf(
        Size.Short to mapOf(room(0,5,5,76,98,22,RoomArt.FILL),room(2,86,5,89,48,24,RoomArt.STAT),room(3,86,55,89,48,24,RoomArt.STAT)),
        Size.Square to mapOf(room(0,5,5,82,170,28,RoomArt.FILL),room(2,92,6,83,54,24,RoomArt.STAT),room(3,92,63,83,54,24,RoomArt.STAT),room(1,92,120,83,54,24,RoomArt.STAT)),
        Size.Row to mapOf(room(0,5,5,105,98,26,RoomArt.FILL),room(2,114,5,82,98,26,RoomArt.STAT),room(3,197,5,78,98,26,RoomArt.STAT),room(1,277,5,86,98,26,RoomArt.STAT)),
        Size.Wide to mapOf(room(0,5,5,131,207,42,RoomArt.FILL),room(2,158,15,190,62,17,RoomArt.LINE_RULE),room(3,158,77,190,62,17,RoomArt.LINE_RULE),room(1,158,139,190,62,17,RoomArt.LINE)),
        Size.Large to mapOf(room(0,5,5,360,231,74,RoomArt.FILL),room(2,28,242,314,62,20,RoomArt.LINE_RULE),room(3,28,304,314,62,20,RoomArt.LINE_RULE),room(1,28,366,314,62,20,RoomArt.LINE)))

    // App shortcuts. Only the chosen apps take up space, so each layout is worked out for that many.
    private const val appPlaces=6
    private fun app(n:Int,x:Float,y:Float,width:Float,height:Float,size:Int,style:String)=
        nth("App shortcut",n+1) to Spot(x.toInt(),y+height/2,width.toInt(),size,"",height.toInt(),style,"")
    /** Splits an area into rows of [columns]. A last one on its own gets the whole row. */
    private fun cells(count:Int,columns:Int,x:Float,y:Float,width:Float,height:Float,gap:Float):List<FloatArray>{
        val rows=(count+columns-1)/columns;val h=(height-gap*(rows-1))/rows
        return (0 until count).map{i->
            val across=if(i/columns==rows-1)count-i/columns*columns else columns
            val w=(width-gap*(across-1))/across
            floatArrayOf(x+i%columns*(w+gap),y+i/columns*(h+gap),w,h)
        }
    }
    private fun appSpots(look:String,size:Size,chosen:Int):Map<String,Spot>{
        val w=size.width.toFloat();val h=size.height.toFloat()
        val most=when(size){Size.Short->if(look==APP_CARDS)2 else 3;Size.Square->4;Size.Row->if(look==APP_MAIN)5 else 4;Size.Wide->if(look==APP_MAIN)5 else 6;Size.Large->6}
        val count=chosen.coerceIn(1,most)
        if(look==APP_NAMES){
            val columns=if(size==Size.Row && count>2 || size==Size.Wide && count>3)2 else 1
            val rows=(count+columns-1)/columns
            val largest=when(size){Size.Short->26;Size.Square->30;Size.Row->if(columns==2)23 else 34;Size.Wide->if(columns==2)26 else 42;Size.Large->48}
            // Rows stay together in the middle when there are only a few.
            val step=minOf((h-if(size==Size.Square || size==Size.Wide || size==Size.Large)28 else 22)/rows,largest*if(size==Size.Wide)2.1f else 1.75f)
            val type=minOf(largest,(step*if(size==Size.Short || size==Size.Row).7f else .62f).toInt())
            return cells(count,columns,8f,(h-step*rows)/2,w-16,step*rows,0f).mapIndexed{i,b->app(i,b[0],b[1],b[2],b[3],type,AppPicks.NAME)}.toMap()
        }
        val type=when(size){Size.Short->16;Size.Square->15;Size.Row->16;Size.Wide->17;Size.Large->22}
        if(look==APP_CARDS){
            val columns=if(size==Size.Row && count>2 || size==Size.Wide && count>3)2 else 1
            return cells(count,columns,5f,5f,w-10,h-10,5f).mapIndexed{i,b->
                // A tall card has room for the icon above the name.
                val tall=b[3]>=80 && b[3]>b[2]*.36f
                app(i,b[0],b[1],b[2],b[3],if(tall)when(size){Size.Large->24;Size.Wide->22;else->17} else type,if(tall)AppPicks.MAIN else AppPicks.CARD)
            }.toMap()
        }
        val others=count-1
        fun main(width:Float,height:Float,size:Int)=app(0,5f,5f,width,height,size,AppPicks.MAIN)
        fun rest(columns:Int,x:Float,y:Float,width:Float,height:Float,type:Int,style:String)=
            cells(others,columns,x,y,width,height,0f).mapIndexed{i,b->app(i+1,b[0],b[1],b[2],b[3],type,style)}
        if(others==0)return mapOf(main(w-10,h-10,when(size){Size.Short->17;Size.Square->20;Size.Row->18;Size.Wide->24;Size.Large->30}))
        return when(size){
            Size.Short->mapOf(main(92f,98f,14))+rest(1,99f,5f,74f,98f,13,AppPicks.ICON)
            Size.Square->mapOf(main(170f,92f,15))+rest(others,7f,101f,166f,74f,13,AppPicks.ICON)
            Size.Row->{val two=others>2;mapOf(main(if(two)112f else 174f,98f,if(two)15 else 17))+(0 until others).associate{i->
                if(two)app(i+1,134f+i%2*118,9f+i/2*45,112f,45f,14,AppPicks.LINE) else app(i+1,196f,54f-others*22.5f+i*45,164f,45f,17,AppPicks.LINE)}}
            Size.Wide->mapOf(main(150f,207f,20))+rest(1,176f,108.5f-others*25.25f,182f,others*50.5f,18,AppPicks.LINE)
            Size.Large->{val tall=419f-others*50.5f;mapOf(main(360f,tall,24))+rest(1,26f,tall+7,318f,others*50.5f,20,AppPicks.LINE)}
        }
    }
    private const val gridPlaces=12
    /** Columns that keep cells close to square without leaving the last row short. */
    private fun columns(count:Int,width:Float,height:Float)=(1..minOf(count,6)).minBy{n->
        val rows=(count+n-1)/n
        kotlin.math.abs(kotlin.math.ln((width/n)/(height/rows)))+.5f*(rows*n-count)/n
    }
    private fun gridSpots(look:String,size:Size,chosen:Int):Map<String,Spot>{
        val w=size.width.toFloat();val h=size.height.toFloat()
        fun most(vararg n:Int)=chosen.coerceIn(1,n[size.ordinal])
        fun fill(from:Int,count:Int,x:Float,y:Float,width:Float,height:Float)=
            cells(count,columns(count,width,height),x,y,width,height,5f).mapIndexed{i,b->app(from+i,b[0],b[1],b[2],b[3],14,AppPicks.PAD)}
        if(look==GRID_LABELS){
            val count=most(3,6,5,8,12)
            val sides=if(size==Size.Large)14f else 6f
            val down=when(size){Size.Short,Size.Row->12f;Size.Large->14f;else->9f}
            val columns=if(size==Size.Row)count else columns(count,w-sides*2,h-down*2)
            val type=when(size){Size.Short->12;Size.Square->if(count>4)11 else 13;Size.Row->13;Size.Wide->14;Size.Large->if(count>6)15 else 18}
            return cells(count,columns,sides,down,w-sides*2,h-down*2,0f).mapIndexed{i,b->app(i,b[0],b[1],b[2],b[3],type,AppPicks.LABEL)}.toMap()
        }
        if(look==GRID_TILES)return fill(0,most(8,9,12,12,12),5f,5f,w-10,h-10).toMap()
        val count=most(5,6,9,10,9);val others=count-1
        fun main(width:Float,height:Float)=app(0,5f,5f,width,height,14,AppPicks.PAD)
        if(others==0)return mapOf(main(w-10,h-10))
        if(size==Size.Short || size==Size.Row || size==Size.Wide){
            val side=when(size){Size.Short->82f;Size.Row->118f;else->178f}
            return mapOf(main(side,h-10))+fill(1,others,side+10,5f,w-side-15,h-10)
        }
        if(others%3==2 && others>2){
            // Two beside the large one and the rest in rows of three under it.
            val rows=(others-2)/3+2;val cw=(w-20)/3;val ch=(h-10-5*(rows-1))/rows
            return mapOf(main(cw*2+5,ch*2+5),app(1,cw*2+15,5f,cw,ch,14,AppPicks.PAD),app(2,cw*2+15,ch+10,cw,ch,14,AppPicks.PAD))+
                cells(others-2,3,5f,ch*2+15,w-10,h-ch*2-20,5f).mapIndexed{i,b->app(i+3,b[0],b[1],b[2],b[3],14,AppPicks.PAD)}
        }
        val under=if(size==Size.Square)54f else if(others>3)206f else 136f
        return mapOf(main(w-10,h-under-15))+fill(1,others,5f,h-under-5,w-10,under)
    }
    /** Apps in the order they were chosen, by the place each one gets. */
    private fun placed(name:String,size:Size,current:Map<String,CanvasLayer>):Map<String,Spot>{
        val apps=current.filterValues{it.kind=="App shortcut"}
        val used=apps.filterValues(AppPicks::filled).ifEmpty{apps}.keys.toList()
        val spots=if(name in appGrids)gridSpots(name,size,used.size) else appSpots(name,size,used.size)
        return used.mapIndexedNotNull{i,key->spots[nth("App shortcut",i+1)]?.let{key to it}}.toMap()
    }

    private val factories=mutableMapOf<String,List<Map<String,CanvasLayer>>>()
    private fun sheet(name:String)=when(name){"Week"->week;"Column"->column;"Split"->split
        "Now"->now;"Hours"->hours;"Range"->range
        "Level"->level;"Ring"->ring;"Cells"->cells
        "Cover"->cover;"Record"->record;"Wave"->wave
        "Hands"->hands;"Orbit"->orbit;"Numbers"->numbers
        "Lines"->lines;"Rings"->rings;"Tanks"->tanks
        "Grid"->grid;"Today"->today;"Dots"->dots
        in countdowns->until(title(name));in photos->pictured(name)
        CLASSIC->deck;"Deck"->deck;"Sleeve"->slip;"Close-up"->close
        CITIES,"Home first"->homeFirst;CITY_DIALS->if(cityHands)cityDials else homeFirst;"Day lines"->dayLines
        in mosaics->Size.entries.associateWith{mapOf("Photo collage" to picture(0,0,it.width,it.height,MosaicArt.option(if(name==ALBUM)MosaicArt.GRID else name,it)))}
        SCREEN->mapOf(
            Size.Short to mapOf("Screen time" to type(18,35,146,40),"Text" to type(18,67,146,15),"Text 2" to type(18,87,146,13)),
            Size.Large to mapOf("Icon" to picture(18,101,44,44),"Screen time" to type(26,214,322,98),"Text" to type(28,290,314,28),"Text 2" to type(28,325,314,20)))
        CONTROLS->mapOf(Size.Large to (0..2).associate{button(it,28,79+it*96,314,84,27,ControlArt.BADGE)})
        ROOM->mapOf(
            Size.Short to (0..3).associate{room(it,14+it%2*80,11+it/2*45,74,41,16,RoomArt.BADGE_VALUE)},
            Size.Row to (0..3).associate{room(it,22+it%2*172,9+it/2*46,154,44,16,RoomArt.BADGE)},
            Size.Wide to (0..3).associate{room(it,22+it%2*172,29+it/2*84,158,75,18,RoomArt.BADGE)},
            Size.Large to (0..3).associate{room(it,28,37+it*92,314,84,25,RoomArt.BADGE)})
        APPS->mapOf(
            Size.Short to (0..3).associate{app(it,14f+it%2*78,8f+it/2*47,74f,45f,13,AppPicks.ICON)},
            Size.Row to (0..3).associate{app(it,22f+it%2*172,9f+it/2*46,158f,44f,17,AppPicks.BADGE)},
            Size.Wide to (0..3).associate{app(it,22f+it%2*172,29f+it/2*84,158f,75f,19,AppPicks.BADGE)},
            Size.Large to (0..3).associate{app(it,28f,37f+it*92,314f,84f,26,AppPicks.BADGE)})
        in texts->Size.entries.associateWith{mapOf("Text" to picture(0,0,it.width,it.height,TextArt.option(if(name==WORDS)TextArt.PLAIN else name,it)))}
        in appLists->Size.entries.associateWith{appSpots(name,it,appPlaces)}
        GRID_CLASSIC->mapOf(
            Size.Short to (0..9).associate{app(it,5f+it%5*34,8f+it/5*46,34f,46f,14,AppPicks.ICON)},
            Size.Large to (0..8).associate{app(it,20f+it%3*110,22f+it/3*130,110f,130f,14,AppPicks.ICON)})
        in appGrids->Size.entries.associateWith{gridSpots(name,it,gridPlaces)}
        ROOM_TILES->roomTiles;CLIMATE->climate;LIGHTS->lights
        BUTTONS->buttons;"Round"->rounds;MAIN->mains
        in usages->Size.entries.associateWith{mapOf("Screen time" to picture(0,0,it.width,it.height,UsageArt.option(if(name==SCREEN)"Total" else name,it)))}
        in lists->Size.entries.associateWith{mapOf("Checklist" to picture(0,0,it.width,it.height))}
        EVENTS->planned("List");in agendas->planned(name)
        DASH->tiles;"Tiles"->tiles;"Headline"->headline;MORNING->morning;else->null}
    @Synchronized private fun factory(name:String)=factories.getOrPut(name){
        // Two gallery players share their designs, so either set of saved positions counts as untouched.
        when(name){in clocks->listOf(FirstPage.time());in weathers->listOf(FirstPage.weather());in batteries->listOf(FirstPage.battery())
            in dials->listOf(FirstPage.orbit());in monitors->listOf(FirstPage.system());in months->listOf(FirstPage.month());in countdowns->listOf(FirstPage.countdown());in photos->listOf(FirstPage.photo());in vinyls->listOf(FirstPage.vinyl());in dashes->listOf(FirstPage.dashboard());in agendas->listOf(FirstPage.agenda());in lists->listOf(FirstPage.checklist());in mosaics->listOf(FirstPage.film());in usages->listOf(FirstPage.usage());in controls->listOf(FirstPage.controls());in rooms->listOf(FirstPage.room());in appLists->listOf(FirstPage.appList());in appGrids->listOf(FirstPage.appGrid());in texts->listOf(FirstPage.note());in worlds->listOf(FirstPage.world());in players->listOf(FirstPage.playing(),FirstPage.turntable());else->emptyList()}
            // Saving rounds very thin boxes up, which is not the same as moving them.
            .flatMap{listOf(it,Preset.parse(it.json()))}.map{keyed(it.layers)}
    }

    /** Names layers by kind and order, which survives edits to their content. */
    private fun keyed(layers:List<CanvasLayer>):Map<String,CanvasLayer> {
        val seen=mutableMapOf<String,Int>()
        return layers.associateBy{val n=(seen[it.kind]?:0)+1;seen[it.kind]=n;if(n==1)it.kind else it.kind+" "+n}
    }
    private fun near(a:Float,b:Float)=kotlin.math.abs(a-b)<.002f
    private fun same(a:CanvasLayer,b:CanvasLayer)=near(a.x,b.x) && near(a.y,b.y) && near(a.width,b.width) && near(a.height,b.height) &&
        a.rotation==0 && a.displayOn==b.displayOn && a.wideBox?.let{v->b.wideBox?.let{near(v.x,it.x) && near(v.y,it.y) && near(v.width,it.width) && near(v.height,it.height)}}==true

    /** Switches the design. The composed records turn on the home screen, which the original player leaves off. */
    fun choose(p:Preset,name:String):Preset{
        val home=p.kit.home
        val live=if(name !in vinyls || home.sizes==name)home.live else if(name==CLASSIC)false else home.live || home.sizes==CLASSIC
        // Weather and the next event only join in with the design that shows them, so nothing asks for access before that.
        val joins=name==MORNING
        val layers=if(name in controls)p.layers.map{if(it.displayOn==EXTRA && it.kind=="Settings shortcut")it.copy(hidden=name==CONTROLS) else it}
            else if(name in appLists || name in appGrids)p.layers.map{if(it.displayOn==EXTRA && it.kind=="App shortcut")it.copy(hidden=name in kept) else it}
            else if(name !in dashes || joins==(home.sizes==MORNING))p.layers
            else p.layers.map{if(it.displayOn==EXTRA && it.value in DashArt.pairs && it.kind in listOf("Weather","Agenda"))it.copy(hidden=!joins) else it}
        return p.copy(kit=p.kit.copy(home=home.copy(sizes=name,live=live)),layers=layers)
    }
    /** A hidden part of a design that is not in use. It needs no setup. */
    fun waiting(l:CanvasLayer)=l.hidden && l.displayOn==EXTRA

    /** False once someone has moved, added or reordered layers. */
    fun follows(p:Preset)=base(p)!=null

    /** The untouched layers this widget was made from, or null. */
    private fun base(p:Preset):Map<String,CanvasLayer>? {
        if(sheet(p.kit.home.sizes)==null)return null
        // The agenda views from the Content tab replace the month, so they use the whole card at every size.
        if(p.kit.home.sizes in months && p.layers.firstOrNull{it.kind=="Calendar"}?.option!="Sunday grid")return null
        // The countdown from Advanced is its own view of the next event.
        if(p.kit.home.sizes in agendas && p.layers.any{it.kind=="Agenda" && it.option=="Next countdown"})return null
        // Curved and fitted text are chosen in Advanced and keep their own drawing.
        if(p.kit.home.sizes in texts && p.layers.any{it.kind=="Text" && it.option.isNotEmpty()})return null
        val current=keyed(p.layers)
        return factory(p.kit.home.sizes).firstOrNull{base->current.all{(key,l)->base[key]?.let{same(l,it)}==true && l.showWhen=="Always"}}
    }

    /** Null when the design has no composed layouts, or its saved positions should win. */
    fun arrange(p:Preset,width:Int,height:Int,expanded:Boolean=false):Preset? {
        if(width<=0 || height<=0 || p.kit.home.sizes in kept && !redrawn(p.kit.home.sizes,size(width,height)))return null
        val base=base(p)?:return null
        val sheet=sheet(p.kit.home.sizes)?:return null
        val current=keyed(p.layers)
        val size=size(width,height)
        val spots=if((p.kit.home.sizes in appLists || p.kit.home.sizes in appGrids) && p.kit.home.sizes !in kept)placed(p.kit.home.sizes,size,current) else sheet.getValue(size)
        val fit=minOf(width.toFloat()/size.width,height.toFloat()/size.height)
        val layers=current.mapNotNull{(key,l)->
            if(l.option==WorldArt.FACE && WorldArt.city(p,l)?.hidden!=false)return@mapNotNull null
            if(p.kit.home.sizes==ALBUM && l.option=="Filmstrip")
                return@mapNotNull l.copy(x=6f/size.width,y=6f/size.height,width=1-12f/size.width,height=1-12f/size.height,displayOn="Both")
            val s=spots[key]?:return@mapNotNull if(l.kind=="Text" && p.kit.home.sizes in titled)l.copy(hidden=true,value=if(l.hidden)"" else l.value)
                else if(l.kind=="World clock" && p.kit.home.sizes in worlds)l.copy(hidden=true,displayOn=if(l.hidden)"Both" else UNPLACED) else null
            // Type keeps any enlargement chosen in the editor. Its box leaves room for accents and descenders.
            val scaled=if(s.type==0)l.size else (s.type*fit*l.size/base.getValue(key).size).toInt().coerceAtLeast(9)
            val tall=if(s.height>0)s.height.toFloat() else s.type*1.36f
            l.copy(x=s.x.toFloat()/size.width,y=(s.middle-tall/2)/size.height,width=s.width.toFloat()/size.width,height=tall/size.height,
                size=scaled,align=if(s.type==0 || l.align!=base.getValue(key).align)l.align else s.align,
                option=if(s.option.isEmpty() || l.kind !in listOf("Photo","Photo collage") && l.option!=base.getValue(key).option)l.option else s.option,shapeStyle=if(l.kind=="HA control" && l.shapeStyle==base.getValue(key).shapeStyle)s.value.ifEmpty{l.shapeStyle} else l.shapeStyle,
                value=if(s.value.isEmpty() || l.kind=="HA control" || l.value!=base.getValue(key).value)l.value else s.value,displayOn="Both").let{
                    // Names step back to gray where the number beside them leads, unless they were restyled.
                    if(s.quiet && l.opacity==base.getValue(key).opacity && l.weight==base.getValue(key).weight)it.copy(opacity=66,weight=400) else it
                }.let{
                    // The first line draws the whole card, so hiding it only empties its words.
                    if(l.kind=="Text" && l.hidden && TextArt.supports(it.option))it.copy(hidden=false,value="") else it
                }.let{
                    if(l.kind!="Album art")it
                    else if(expanded && p.kit.flipCover && l.action=="Toggle details")it.copy(option="Track details")
                    else it.copy(spin=false,mask=if(l.mask==base.getValue(key).mask)"Rounded" else l.mask)
                }
        }
        return p.copy(layout=p.layout.copy(horizontal=0,vertical=0,edge=false),layers=layers)
    }
}
