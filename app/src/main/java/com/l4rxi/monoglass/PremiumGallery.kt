package com.l4rxi.monoglass

internal object PremiumGallery {
    val groups=listOf("Stealth","Frost","Mechanical","Pixel","Minimal","Studio")

    // Each half uses local percentages. Stack on compact widgets and pair on wide ones.
    private class Panel(val group:String,val split:Int) {
        val layers=mutableListOf<CanvasLayer>()
        fun put(side:Int,kind:String,x:Int,y:Int,w:Int,h:Int,size:Int=18,opt:String="",value:String="",
                edit:(CanvasLayer)->CanvasLayer={it}){
            val base=CanvasLayer.create(kind)
            val span=if(side==0)split else 100-split
            val wide=LayerBox((if(side==0)0f else split/100f)+x*span/10000f,y/100f,w*span/10000f,h/100f)
            val layer=base.copy(x=x/100f,y=side*.5f+y/200f,width=w/100f,height=h/200f,
                wideBox=wide,size=size,option=opt.ifEmpty{base.option},value=value.ifEmpty{base.value},
                font=when(group){"Mechanical","Pixel","Studio","Dot matrix","Industrial"->"Mono";else->"Sans"},
                weight=when(group){"Minimal"->300;"Stealth"->600;else->400})
            layers+=edit(layer).fitted()
        }
        fun label(side:Int,t:String,y:Int=9)=put(side,"Text",5,y,90,20,14,value=t){
            // Keep a heading close to its reading when the panel has its full height.
            it.copy(tracking=8,color="#BDBDBD",weight=500,wideBox=it.wideBox?.let{b->if(y<=17)b.copy(y=.17f,height=.13f) else b})
        }
        fun time(face:String="",side:Int=0)=put(side,"Clock",4,12,92,76,64,face)
        fun date(side:Int,y:Int=10)=put(side,"Date",4,y,92,26,21)
        fun dial(side:Int,source:String)=put(side,"Ring",4,5,92,90,19,source,"Dial"){it.copy(stroke=4)}
        fun power(side:Int,y:Int=30)=put(side,"Battery",6,y,88,38,44)
        fun meter(side:Int,source:String,y:Int=75)=put(side,"Progress",9,y,82,13){
            it.copy(meter=source,progressStyle=if(group=="Minimal")"Rounded" else "Segments",stroke=if(group=="Minimal")2 else 5)
        }
        fun stat(side:Int,field:String,y:Int=34)=put(side,"System info",4,y,92,32,20,field)
        fun transport(side:Int,y:Int=50){
            listOf("Previous","Play / pause","Next").forEachIndexed{i,k->put(side,k,5+i*30,y,30,42,22,"Transport")}
        }
        fun art(disc:Boolean=false)=put(0,"Album art",6,6,88,88){
            it.copy(radius=13,mask=if(disc)"Circle" else "Rounded",spin=disc)
        }
        fun title(side:Int,y:Int=7)=put(side,"Track title",5,y,90,23,22){it.copy(weight=600)}
        fun artist(side:Int,y:Int=30)=put(side,"Artist",6,y,88,18,15,"Record"){it.copy(color="#BCBCBC")}
        fun countdown(side:Int)=put(side,"Countdown",5,33,90,50,38)
        fun tasks(side:Int)=put(side,"Checklist",5,5,90,90,18,value="[ ] Plan\n[ ] Make\n[ ] Review")
        fun weather(side:Int,field:String)=put(side,"Weather",5,33,90,49,40,field)
    }
    private fun card(group:String,name:String,info:String,split:Int=50,build:Panel.()->Unit)=
        StudioLibrary.Design(name,info,group,true){
            val base=Preset(type="Custom",folder=group,name=name,wideAt=360,layers=Panel(group,split).apply(build).layers)
            when(group){
                "Plexamp","Spotify" -> BlackSeries.finish(base,"OLED").copy(kit=Kit(player=group),smart=SmartRule(mode="Album artwork"))
                "Atelier" -> BlackSeries.finish(base,"Rim").copy(finish=GlassFinish(material="Brushed aluminum",bevel=66))
                "Ma" -> BlackSeries.finish(base,"OLED").copy(layers=base.layers.map{it.copy(font="Serif",weight=300)})
                "Blueprint" -> BlackSeries.finish(base,"Matte").copy(radius=2)
                "Fold desk" -> BlackSeries.finish(base,"Frost").copy(wideAt=340)
                "Type grid" -> BlackSeries.finish(base,"OLED").copy(radius=12,layers=base.layers.map{it.copy(font="Mono")})
                "Daybook" -> BlackSeries.finish(base,"Matte").copy(smart=SmartRule(mode="Daily light"))
                "OLED","Capsules" -> BlackSeries.finish(base,"OLED").copy(radius=48)
                "Galaxy Fold" -> BlackSeries.finish(base,"Rim").copy(wideAt=340,radius=24)
                "Voltage" -> BlackSeries.finish(base,"Matte").copy(radius=8)
                "Orbit" -> BlackSeries.finish(base,"Rim").copy(radius=40)
                "Frequency" -> BlackSeries.finish(base,"Frost").copy(radius=22)
                "Routine" -> BlackSeries.finish(base,"OLED").copy(radius=16)
                "Dot matrix" -> BlackSeries.finish(base,"OLED").copy(radius=10)
                "Industrial" -> base.copy(radius=12,opacity=100,highlight=26,
                    finish=GlassFinish(material="Brushed aluminum",relief="Recessed",bevel=86))
                "Glass Noir" -> base.copy(radius=32,opacity=82,highlight=38,innerShade=60,
                    finish=GlassFinish(material="Smoked glass",relief="Raised",bevel=65))
                "Minimalist" -> base.copy(borderWidth=0,opacity=95,layers=base.layers.map { it.copy(weight=200) })
                "Dashboard" -> base.copy(radius=22,opacity=100,finish=GlassFinish(material="Carbon fiber",texture=18))
                "Stealth"->BlackSeries.finish(base,"OLED").copy(radius=18)
                "Frost"->BlackSeries.finish(base,"Frost").copy(radius=30,gradientAngle=225,highlight=21)
                "Mechanical"->BlackSeries.finish(base,"Rim").copy(radius=15,border=32,edgeGlow=10)
                "Pixel"->BlackSeries.finish(base,"OLED").copy(radius=8)
                "Minimal"->BlackSeries.finish(base,"Matte").copy(radius=26,opacity=91,border=0,frost=0)
                else->BlackSeries.finish(base,"Matte").copy(radius=14,border=24,highlight=8)
            }
        }

    val newGroups = listOf("Dot matrix","Industrial","Glass Noir","Minimalist","Dashboard")
    val studioGroups=listOf("Galaxy Fold","Orbit","Frequency","Routine","Capsules","Voltage")
    val editionGroups=listOf("Type grid","Atelier","Ma","Blueprint","Plexamp","Spotify","Daybook","Fold desk")
    val collections = groups + newGroups + studioGroups + editionGroups

    private fun Panel.shortcutRow(side:Int) {
        repeat(3) { i ->
            put(side,"App shortcut",5+i*31,22,28,56) { 
                // Square targets, even when the panel has its full height.
                it.copy(label="Launch ${i+1}",iconBackground=true,wideBox=it.wideBox?.copy(y=.34f,height=.32f)) }
        }
    }
    private fun Panel.player() {
        put(0,"Album art",0,0,100,100) {
            it.copy(height=1f,wideBox=LayerBox(0f,0f,1f,1f),opacity=32,blur=8,mask="Rectangle")
        }
        title(0,20)
        artist(0,48)
        transport(1,26)
    }
    private fun Panel.nextEvent(side:Int) = put(side,"Agenda",5,12,90,76,18,"Next countdown")
    private fun Panel.moon(side:Int) = stat(side,"Moon phase")
    private fun Panel.solar(side:Int,field:String) {
        label(side,field.uppercase())
        weather(side,field)
    }

    private fun Panel.month(i:Int)=put(i,"Calendar",4,4,92,92,14)
    private fun Panel.analog(i:Int)=put(i,"Analog clock",5,5,90,90)
    private fun Panel.agenda(i:Int)=put(i,"Agenda",5,5,90,90,14)
    private fun Panel.routine(i:Int,items:String="[ ] Water\n[ ] Walk\n[ ] Read") =
        put(i,"Checklist",5,5,90,90,18,"Daily habit",items)
    private fun Panel.spectrum(i:Int,style:String="")=put(i,"Music bars",6,12,88,76,opt=style)
    private fun Panel.charge(i:Int)=put(i,"Battery",7,10,86,80,42,"Charging bar")
    private fun Panel.capsule(i:Int) {
        put(i,"Weather",5,8,90,84,19,"Live capsule"){it.copy(action="Toggle details",showWhen="Collapsed")}
        put(i,"Clock",5,5,90,58,38,"Matrix"){it.copy(action="Toggle details",showWhen="Expanded")}
        put(i,"Button",8,67,84,26,12,value="Back to status"){it.copy(action="Toggle details",showWhen="Expanded")}
    }
    private fun Panel.alarm(i:Int){
        label(i,"NEXT ALARM")
        stat(i,"Next alarm")
    }
    private fun Panel.watch(i:Int){
        put(i,"Shape",3,3,94,94,opt="Steel bezel")
        put(i,"Analog clock",14,14,72,72)
    }
    private fun Panel.arc(i:Int,s:String)=put(i,"Text",4,4,92,92,16,"Circle",s){it.copy(tracking=10)}
    private fun Panel.structure(i:Int)=put(i,"Shape",2,2,96,96){it.copy(shapeStyle="Rectangle",outline=1,opacity=48,color="#161616")}
    private fun Panel.expand(i:Int){
        put(i,"Agenda",5,5,90,56,16,"Next countdown"){it.copy(showWhen="Collapsed")}
        put(i,"Button",5,65,90,30,13,value="Open shortcuts"){it.copy(action="Toggle details",showWhen="Collapsed")}
        repeat(3){n->put(i,"App shortcut",5+31*n,5,28,54){it.copy(showWhen="Expanded")}}
        put(i,"Button",5,65,90,30,13,value="Back to agenda"){it.copy(action="Toggle details",showWhen="Expanded")}
    }
    private fun Panel.deck(style:String){
        when(style){
            "Vinyl" -> art(true)
            "Compact disc" -> put(0,"Album art",5,5,90,90,opt="CD"){it.copy(mask="Circle",spin=true)}
            "Cassette" -> put(0,"Progress",4,6,92,88,opt="Tape")
            "Spectrum" -> spectrum(0,"Steps")
            "Sleeve" -> art()
            else -> {
                label(0,"PLAYBACK")
                listOf("Favorite","Shuffle").forEachIndexed{i,action->
                    put(0,"Button",4+i*47,35,45,42,14,value=action){it.copy(action=action)}
                }
            }
        }
        if(group=="Plexamp"){
            put(1,"Track title",6,4,88,22,18){it.copy(align="Left",weight=600)}
            put(1,"Progress",6,32,56,12){it.copy(stroke=4,progressStyle="Segments",option="Ticks")}
            put(1,"Text",64,27,32,22,12,value="{remaining}"){it.copy(font="Mono")}
            transport(1)
        }else{
            title(1,4)
            transport(1,30)
            put(1,"Progress",7,78,59,12){it.copy(stroke=3)}
            put(1,"Text",68,73,29,22,12,value="{remaining}"){it.copy(font="Mono")}
        }
    }
    val edition = listOf(
        card("Type grid","Grid wake","Matrix time and next alarm",50) { time("Matrix");alarm(1) },
        card("Type grid","Grid sky","Weather and matrix time",50) { weather(0,"Condition");time("Matrix",1) },
        card("Type grid","Grid month","Date grid and segment clock",50) { month(0);time("Segments",1) },
        card("Type grid","Grid beat","Dotted spectrum and matrix time",50) { spectrum(0,"Dots");time("Matrix",1) },
        card("Type grid","Grid day","Daily completion and matrix time",50) { time("Matrix");routine(1) },
        card("Type grid","Grid lens","Matrix time and dot gauge",50) { time("Matrix");power(1);put(1,"Progress",8,72,84,14,opt="Dots"){it.copy(meter="battery")} },
        card("Atelier","Ivory index","Minute ticks and date",50) { watch(0);date(1,36) },
        card("Atelier","Carbon crown","Analog time with a battery dial",50) { watch(0);dial(1,"Battery") },
        card("Atelier","Night regulator","Two time zones",50) { watch(0);label(1,"TOKYO");put(1,"World clock",5,32,90,50,26,"Asia/Tokyo") },
        card("Atelier","Steel calendar","Analog time and month",50) { watch(0);month(1) },
        card("Atelier","Minute reserve","Alarm and mechanical dial",50) { alarm(0);watch(1) },
        card("Atelier","Moon register","Analog time and lunar phase",50) { watch(0);moon(1) },
        card("Ma","Asa","Morning light and date",50) { solar(0,"Sunrise");date(1,38) },
        card("Ma","Kage","Quiet time and alarm",50) { time();alarm(1) },
        card("Ma","Sora","Weather and day of the month",50) { weather(0,"Condition");date(1,39) },
        card("Ma","Mizu","Lunar phase and daylight",50) { moon(0);solar(1,"Sunrise") },
        card("Ma","Yoru","Sunset and bedtime alarm",50) { solar(0,"Sunset");alarm(1) },
        card("Ma","Nagi","Month and empty space for a note",50) { month(0);put(1,"Text",10,20,80,60,20,value="One thing") },
        card("Blueprint","Section A","Architectural clock and charge",50) { structure(0);time();power(1);meter(1,"battery") },
        card("Blueprint","Facade","Ruled date and weather",50) { structure(0);date(0,37);weather(1,"Temperature") },
        card("Blueprint","Column line","Outlined time and storage",50) { structure(0);time("Segments");dial(1,"Storage used") },
        card("Blueprint","Floor plan","Outlined shortcuts and network",50) { structure(0);shortcutRow(0);put(1,"Network",8,16,84,68) },
        card("Blueprint","Elevation","Framed countdown and date",50) { structure(0);countdown(0);date(1,36) },
        card("Blueprint","Cross section","Framed tasks and alarm",50) { structure(0);routine(0);alarm(1) },
        card("Daybook","First call","Alarm and next event",50) { alarm(0);nextEvent(1) },
        card("Daybook","Clear morning","Alarm and forecast",50) { alarm(0);weather(1,"Condition") },
        card("Daybook","Work list","Agenda and habit list",50) { agenda(0);routine(1) },
        card("Daybook","Evening hours","Expandable status and sunset",50) { capsule(0);solar(1,"Sunset") },
        card("Daybook","Nightfall dial","Sleep clock and moon phase",50) { time("Segments");moon(1) },
        card("Daybook","Tomorrow desk","Alarm and daily checklist",50) { alarm(0);routine(1) },
        card("Fold desk","Split commute","Expandable agenda and weather",42) { expand(0);weather(1,"Temperature") },
        card("Fold desk","Split control","Expandable shortcuts and time",42) { expand(0);time("Matrix",1) },
        card("Fold desk","Split agenda","Calendar and next appointment",42) { month(0);nextEvent(1) },
        card("Fold desk","Split studio","Player and expandable controls",42) { title(0);transport(0);expand(1) },
        card("Fold desk","Split power","Expandable dashboard and charge",42) { expand(0);charge(1) },
        card("Fold desk","Split planner","Daily routine and expandable status",42) { routine(0);expand(1) },
        card("OLED","Arc hours","Circular lettering around a dial",50) { watch(0);arc(1,"MONO  /  HOURS  /  ") },
        card("OLED","Arc lunar","Curved lettering and moon phase",50) { arc(0,"NIGHT  /  SKY  /  ");moon(1) }
    ) + listOf("Plexamp","Spotify").flatMap { player ->
        listOf("Vinyl","Compact disc","Cassette","Spectrum","Sleeve","Controls").map { style ->
            card(player,"$player / $style","$style with transport, progress and remaining time",
                if(player=="Plexamp")48 else 43){deck(style)}
        }
    }
    val studio = listOf(
        card("Galaxy Fold","Hinge planner","Matrix time and the next appointment",43) { time("Matrix");nextEvent(1) },
        card("Galaxy Fold","Hinge audio","Record and audio spectrum",43) { art(true);spectrum(1) },
        card("Galaxy Fold","Hinge station","Daylight and daily habits",43) { solar(0,"Sunrise");routine(1) },
        card("Galaxy Fold","Hinge index","Calendar and launch strip",43) { month(0);shortcutRow(1) },
        card("Galaxy Fold","Hinge status","Expandable status and power",43) { capsule(0);charge(1) },
        card("Galaxy Fold","Hinge agenda","Daily list and upcoming calendar",43) { routine(0);agenda(1) },
        card("Orbit","Orbital focus","Habit completion dial and daily list",50) { dial(0,"Habits");routine(1) },
        card("Orbit","Tidal lock","Analog clock with moon phase",50) { analog(0);moon(1) },
        card("Orbit","Perigee","Playback progress and artist",50) { dial(0,"Music");title(1);artist(1);transport(1) },
        card("Orbit","Outer ring","Storage gauge and memory use",50) { dial(0,"Storage used");stat(1,"RAM used");meter(1,"ram") },
        card("Orbit","Meridian arc","Battery dial and sunset",50) { dial(0,"Battery");solar(1,"Sunset") },
        card("Orbit","Two bodies","RAM and storage gauges",50) { dial(0,"RAM used");dial(1,"Storage used") },
        card("Frequency","Studio needles","Record and stepped spectrum",50) { art(true);spectrum(1,"Steps") },
        card("Frequency","Stereo field","Waveform and controls",50) { spectrum(0,"Wave");title(1);transport(1) },
        card("Frequency","Cue display","Matrix time beside playback",50) { time("Matrix");title(1);artist(1);transport(1) },
        card("Frequency","Side two","Rotating vinyl and track progress",50) { art(true);dial(1,"Music") },
        card("Frequency","Sound booth","Cover and stepped bars with transport",50) { art();put(1,"Music bars",5,6,90,38,opt="Steps");transport(1) },
        card("Frequency","Loop station","Dot spectrum over shortcuts",50) { spectrum(0,"Dots");shortcutRow(1) },
        card("Routine","Day mark","Calendar and daily habits",50) { month(0);routine(1) },
        card("Routine","Early shift","Sunrise and event countdown",50) { solar(0,"Sunrise");nextEvent(1) },
        card("Routine","Daily sweep","Analog face with daily habits",50) { analog(0);routine(1) },
        card("Routine","Last call","Sunset beside a countdown",50) { solar(0,"Sunset");countdown(1) },
        card("Routine","Small wins","Completion ring and two habits",50) { dial(0,"Habits");routine(1,"[ ] Stretch\n[ ] Read") },
        card("Routine","Check in","Daily routine with a forecast",50) { routine(0);label(1,"TODAY");weather(1,"Condition") },
        card("Capsules","Pocket pulse","Tap status to reveal a clock",50) { capsule(0);date(1,35) },
        card("Capsules","Pocket queue","Live status and controls",50) { capsule(0);transport(1,29) },
        card("Capsules","Pocket agenda","Context and appointments",50) { capsule(0);nextEvent(1) },
        card("Capsules","Pocket keys","Live status and launcher",50) { capsule(0);shortcutRow(1) },
        card("Capsules","Pocket sun","Live status with daylight",50) { capsule(0);solar(1,"Sunset") },
        card("Capsules","Pocket wave","Live status and waveform",50) { capsule(0);spectrum(1,"Wave") },
        card("Voltage","Current draw","Charging bar and device temperature",50) { charge(0);stat(1,"Battery temperature") },
        card("Voltage","Cell pair","Phone and accessory charge",50) { charge(0);label(1,"ACCESSORY");stat(1,"Bluetooth battery") },
        card("Voltage","Line voltage","Clock and charging bar",50) { time("Segments");charge(1) },
        card("Voltage","Power calendar","Month and charging readout",50) { month(0);charge(1) },
        card("Voltage","Power strip","Charging readout and launchers",50) { charge(0);shortcutRow(1) },
        card("Voltage","Power track","Charging and playback",50) { charge(0);title(1);transport(1) },
        card("OLED","Eclipse desk","Segment time and habits",50) { time("Segments");routine(1) },
        card("OLED","Eclipse light","Analog face with sunrise",50) { analog(0);solar(1,"Sunrise") },
        card("OLED","Eclipse play","Rotating artwork and transport",50) { art(true);transport(1,28) },
        card("OLED","Eclipse air","Network and charging",50) { put(0,"Network",6,20,88,60);charge(1) }
    )
    val additions = listOf(
        card("Dot matrix","Point zero","Matrix clock with a segmented charge strip") {
            time("Matrix"); label(1,"POWER"); power(1); meter(1,"battery")
        },
        card("Dot matrix","Grid disc","Album sleeve and dotted track progress") {
            art(true); title(1); artist(1); put(1,"Progress",7,63,86,23,opt="Dots")
        },
        card("Dot matrix","Pixel launch","Three assignable app shortcuts under a matrix clock") {
            time("Matrix"); shortcutRow(1)
        },
        card("Dot matrix","Pulse train","Dot visualizer with playback controls") {
            put(0,"Music bars",5,10,90,80,opt="Dots"); title(1); transport(1)
        },
        card("Dot matrix","Radio check","Connection type and paired accessory charge") {
            put(0,"Network",6,23,88,54); label(1,"ACCESSORY"); stat(1,"Bluetooth battery")
        },
        card("Dot matrix","Day counter","Calendar and pixel time") {
            put(0,"Calendar",5,6,90,88); time("Matrix",1)
        },
        card("Industrial","Rotor assembly","Analog hands and an instrument-style power gauge") {
            put(0,"Analog clock",6,4,88,92); dial(1,"Battery")
        },
        card("Industrial","Twin load","Memory and storage gauges") {
            dial(0,"RAM used"); dial(1,"Storage used")
        },
        card("Industrial","Thermal block","Battery temperature, charging and charge level") {
            label(0,"CELL TEMP"); stat(0,"Battery temperature"); stat(1,"Charging status"); meter(1,"battery")
        },
        card("Industrial","Shift change","Segmented time and next event countdown") {
            time("Segments"); nextEvent(1)
        },
        card("Industrial","Aux meter","Bluetooth accessory and phone battery") {
            label(0,"BLUETOOTH"); stat(0,"Bluetooth battery"); dial(1,"Battery")
        },
        card("Industrial","Machine hours","Uptime with a segmented clock") {
            label(0,"UPTIME"); stat(0,"Uptime"); time("Segments",1)
        },
        card("Glass Noir","Noir session","Full-bleed album artwork and playback controls") { player() },
        card("Glass Noir","Last light","Local sunset and moon phase") { solar(0,"Sunset"); moon(1) },
        card("Glass Noir","Daybreak glass","Sunrise and the current temperature") {
            solar(0,"Sunrise"); label(1,"OUTSIDE"); weather(1,"Temperature")
        },
        card("Glass Noir","Darkroom","A photo beside a clock and date") {
            put(0,"Photo",4,6,92,88); put(1,"Clock",5,8,90,49,36); date(1,63)
        },
        card("Glass Noir","Rain lens","Conditions and precipitation probability") {
            label(0,"SKY"); weather(0,"Condition"); label(1,"RAIN"); weather(1,"Rain chance")
        },
        card("Glass Noir","Midnight dial","Analog time with shortcuts") {
            put(0,"Analog clock",5,5,90,90); shortcutRow(1)
        },
        card("Minimalist","Thin air","Time and date on a borderless surface") { time(); date(1,37) },
        card("Minimalist","Lunar line","Date and approximate lunar phase") { date(0,37); moon(1) },
        card("Minimalist","First and last","Local sunrise and sunset") { solar(0,"Sunrise"); solar(1,"Sunset") },
        card("Minimalist","In a moment","Next timed event and current time") { nextEvent(0); time("",1) },
        card("Minimalist","Soft cut","Album title and playback controls") { title(0,22); artist(0,51); transport(1,28) },
        card("Minimalist","Single charge","Battery percentage and a slim meter") { power(0); meter(1,"battery",43) },
        card("Dashboard","Morning brief","Clock, date, conditions and temperature") {
            put(0,"Clock",6,6,88,52,40); date(0,63); put(1,"Weather",5,6,90,33,15,"Condition"); put(1,"Weather",5,43,90,48,26,"Temperature")
        },
        card("Dashboard","Commute desk","Next event and transport controls") { nextEvent(0); title(1); transport(1) },
        card("Dashboard","Control center","Battery gauge and three quick launch targets") { dial(0,"Battery"); shortcutRow(1) },
        card("Dashboard","Pocket studio","Artwork, playback controls and battery") {
            art(); title(1); put(1,"Battery",6,32,88,16,12); transport(1)
        },
        card("Dashboard","Day planner","Month view and agenda") {
            put(0,"Calendar",5,4,90,92); put(1,"Agenda",5,8,90,84,14)
        },
        card("Dashboard","All day","Date, charge, temperature and current track") {
            date(0); power(0,45); put(1,"Weather",5,8,90,35,24,"Temperature"); title(1,58)
        }
    )

    val designs=listOf(
        card("Stealth","Night line","Clock with date and fine power readout",60){
            time();date(1,20);put(1,"Battery",8,48,84,24,15);meter(1,"battery",73)
        },
        card("Stealth","Blackout","Large battery number and network"){
            power(0,31);meter(0,"battery")
            label(1,"CONNECTION",20);put(1,"Network",5,42,90,34,19)
        },
        card("Stealth","Silent queue","Text-only music player with remaining time",56){
            title(0,24);artist(0,50);label(1,"{remaining}",19);transport(1,43)
        },
        card("Stealth","After hours","Chicago and Tokyo world clocks"){
            listOf("America/Chicago","Asia/Tokyo").forEachIndexed{i,zone->
                label(i,zone.substringAfter('/').uppercase(),13);put(i,"World clock",5,35,90,47,34,zone)
            }
        },
        card("Stealth","Night list","Dark checklist with date",40){
            date(0,25);label(0,"TO DO",54);tasks(1)
        },
        card("Stealth","Off grid","Uptime and three system shortcuts",45){
            label(0,"UPTIME",16);stat(0,"Uptime",39)
            listOf("Wi-Fi","Bluetooth","Display").forEachIndexed{i,v->put(1,"Settings shortcut",2+32*i,19,32,62,12,v)}
        },
        card("Frost","Cold front","Temperature, condition and date"){
            put(0,"Weather",5,9,90,82,38,"Temperature","Forecast")
            date(1,23);put(1,"Clock",6,50,88,33,25)
        },
        card("Frost","Drizzle","Rain chance and next events",43){
            label(0,"RAIN");weather(0,"Rain chance");put(1,"Agenda",6,8,88,84,15)
        },
        card("Frost","Fog bank","Soft portrait and live clock",42){
            put(0,"Photo",7,7,86,86){it.copy(radius=26)};time(side=1)
        },
        card("Frost","Snow day","Day countdown and date"){
            label(0,"DAYS LEFT");countdown(0);date(1,24);label(1,"{battery}% POWER",56)
        },
        card("Frost","Ice shelf","Weekly calendar and checklist"){
            put(0,"Calendar",6,9,88,82,14,"Week");tasks(1)
        },
        card("Frost","Low cloud","Album art with soft corners and music bars",40){
            art();title(1);put(1,"Music bars",9,31,82,16);transport(1)
        },
        card("Mechanical","Regulator","Analog dial and battery gauge"){
            put(0,"Analog clock",5,6,90,88);dial(1,"Battery")
        },
        card("Mechanical","Load test","RAM dial and storage meter",46){
            dial(0,"RAM used");label(1,"DISK");stat(1,"Storage used");meter(1,"storage")
        },
        card("Mechanical","Volt meter","Battery dial with a 24 hour clock",43){
            dial(0,"Battery");time("Segments",1)
        },
        card("Mechanical","Thermal bench","Temperature and charging instruments"){
            label(0,"CELL TEMP");stat(0,"Battery temperature");meter(0,"battery")
            label(1,"INPUT");stat(1,"Charging status");put(1,"Battery",5,68,90,21,15)
        },
        card("Mechanical","Time lock","Analog clock and event countdown",44){
            put(0,"Analog clock",6,5,88,90);label(1,"UNTIL");countdown(1)
        },
        card("Mechanical","Disk drive","Storage dial and uptime"){
            dial(0,"Storage used");label(1,"UPTIME",16);stat(1,"Uptime",43)
        },
        card("Pixel","Bit shift","Matrix clock with checklist",53){
            time("Matrix");tasks(1)
        },
        card("Pixel","Memory map","RAM dot grid and memory readout",44){
            put(0,"Progress",7,8,86,84,opt="Dots"){it.copy(meter="ram")}
            label(1,"RAM USED",17);stat(1,"RAM used",42)
        },
        card("Pixel","Half tone","Matrix time and weather",58){
            time("Matrix");label(1,"OUTSIDE");weather(1,"Temperature")
        },
        card("Pixel","Digital dusk","Segment clock and miniature player",55){
            time("Segments");title(1,18);transport(1,43)
        },
        card("Pixel","Block party","Storage dots and battery segments"){
            put(0,"Progress",8,7,84,86,opt="Dots"){it.copy(meter="storage")}
            label(1,"BATTERY");power(1);meter(1,"battery")
        },
        card("Pixel","Terminal 24","Matrix clock, uptime and network",55){
            time("Matrix");stat(1,"Uptime",15);put(1,"Network",5,53,90,29,15)
        },
        card("Minimal","Fine print","Date and upcoming events",42){
            date(0,36);put(1,"Agenda",4,7,92,86,15)
        },
        card("Minimal","Pale moon","Analog dial and network connection",45){
            put(0,"Analog clock",8,8,84,84);put(1,"Network",6,31,88,38,21)
        },
        card("Minimal","White space","Large time with a single daily switch",60){
            time();put(1,"Switch",8,31,84,38,15){it.copy(label="Focus")}
        },
        card("Minimal","Paper trail","Photograph and editable checklist",43){
            put(0,"Photo",6,6,88,88){it.copy(radius=10)};tasks(1)
        },
        card("Minimal","Single line","Power and free-form note",40){
            power(0);meter(0,"battery");put(1,"Text",6,26,88,48,19,value="One thing at a time"){it.copy(font="Serif")}
        },
        card("Minimal","Horizon line","High and low temperatures with a calendar",46){
            label(0,"HIGH / LOW");weather(0,"Today high / low");put(1,"Calendar",6,6,88,88,13)
        },
        card("Studio","Master tape","Cassette deck with track timer and transport",54){
            put(0,"Progress",6,5,88,90,opt="Tape");title(1,5);label(1,"SIDE A   {remaining}",30);transport(1,53)
        },
        card("Studio","Cue point","Vinyl and elapsed track ring",45){
            art(true);put(1,"Ring",6,3,88,48,12,"Music"){it.copy(stroke=3)};transport(1,52)
        },
        card("Studio","Line level","Music bars, title and artist"){
            put(0,"Music bars",6,15,88,48);title(0,66);artist(1,19);transport(1,43)
        },
        card("Studio","Listening booth","Album sleeve and track credits",43){
            art();title(1,18);artist(1,44);put(1,"Progress",8,70,84,12){it.copy(progressStyle="Dot",stroke=3)}
        },
        card("Studio","Patch bay","Track title, seek buttons and transport",48){
            title(0,22);artist(0,51)
            for(i in 0..1)put(1,"Button",6+i*46,9,42,34,15,value=if(i==0)"−10s" else "+10s"){
                it.copy(action=if(i==0)"Back 10s" else "Forward 10s")
            }
            transport(1)
        },
        card("Studio","Control room","Track progress dial with time remaining",44){
            dial(0,"Music");title(1,5);label(1,"{remaining}",30);transport(1,53)
        }
    )
}
