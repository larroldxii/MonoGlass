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
                font=when(group){"Mechanical","Pixel","Studio"->"Mono";else->"Sans"},
                weight=when(group){"Minimal"->300;"Stealth"->600;else->400})
            layers+=edit(layer).fitted()
        }
        fun label(side:Int,t:String,y:Int=9)=put(side,"Text",5,y,90,20,12,value=t){
            it.copy(tracking=8,color="#BDBDBD",weight=500)
        }
        fun time(face:String="",side:Int=0)=put(side,"Clock",4,12,92,76,64,face)
        fun date(side:Int,y:Int=10)=put(side,"Date",4,y,92,26,16)
        fun dial(side:Int,source:String)=put(side,"Ring",4,5,92,90,19,source,"Dial"){it.copy(stroke=4)}
        fun power(side:Int,y:Int=30)=put(side,"Battery",6,y,88,38,30)
        fun meter(side:Int,source:String,y:Int=75)=put(side,"Progress",9,y,82,13){
            it.copy(meter=source,progressStyle=if(group=="Minimal")"Rounded" else "Segments",stroke=if(group=="Minimal")2 else 5)
        }
        fun stat(side:Int,field:String,y:Int=34)=put(side,"System info",4,y,92,32,18,field)
        fun transport(side:Int,y:Int=50){
            listOf("Previous","Play / pause","Next").forEachIndexed{i,k->put(side,k,5+i*30,y,30,42,22,"Transport")}
        }
        fun art(disc:Boolean=false)=put(0,"Album art",6,6,88,88){
            it.copy(radius=13,mask=if(disc)"Circle" else "Rounded",spin=disc)
        }
        fun title(side:Int,y:Int=7)=put(side,"Track title",5,y,90,23,18){it.copy(weight=600)}
        fun artist(side:Int,y:Int=30)=put(side,"Artist",6,y,88,18,13,"Record"){it.copy(color="#BCBCBC")}
        fun countdown(side:Int)=put(side,"Countdown",5,33,90,50,28)
        fun tasks(side:Int)=put(side,"Checklist",5,5,90,90,16,value="[ ] Plan\n[ ] Make\n[ ] Review")
        fun weather(side:Int,field:String)=put(side,"Weather",5,33,90,49,29,field)
    }
    private fun card(group:String,name:String,info:String,split:Int=50,build:Panel.()->Unit)=
        StudioLibrary.Design(name,info,group,true){
            val base=Preset(type="Custom",folder=group,name=name,wideAt=360,layers=Panel(group,split).apply(build).layers)
            when(group){
                "Stealth"->BlackSeries.finish(base,"OLED").copy(radius=18)
                "Frost"->BlackSeries.finish(base,"Frost").copy(radius=30,gradientAngle=225,highlight=21)
                "Mechanical"->BlackSeries.finish(base,"Rim").copy(radius=15,border=32,edgeGlow=10)
                "Pixel"->BlackSeries.finish(base,"OLED").copy(radius=8)
                "Minimal"->BlackSeries.finish(base,"Matte").copy(radius=26,opacity=91,border=0,frost=0)
                else->BlackSeries.finish(base,"Matte").copy(radius=14,border=24,highlight=8)
            }
        }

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
