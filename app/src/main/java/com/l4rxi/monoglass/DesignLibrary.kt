package com.l4rxi.monoglass

// Positions use a 100-unit artboard. Most wide layouts pair the upper and lower
// sections as two columns. Individual cards can specify both rectangles.
internal object DesignLibrary {
    val groups=listOf("Pure Black","Liquid Glass","Music","Retro Digital","Futuristic","Photography","System Monitoring","Smart Home","Productivity","Fold Exclusive")
    private val titles=listOf(
        "Void|Thin Air|Orbit Black|Silent|Monolith|Eclipse",
        "Crystal|Obsidian|Frozen|Mercury|Prism|Smoke",
        "Vinyl|Cassette|MiniDisc|CD Player|Waveform|Cinema",
        "Dot Matrix|LCD|VFD|Amber|Terminal|Flip",
        "HUD|Neon|Cyber|Hologram|Vector|Satellite",
        "Polaroid|Gallery|Memory|Filmstrip|Collage|Wallpaper",
        "Power Cell|Dashboard|Thermal|Network|Activity|Charging Station",
        "Control Center|Room View|Light Studio|Climate|Scene Deck|Bedside",
        "Daily|Focus|Agenda|Countdown|Habit|Week",
        "Dual Panel|Command Center|Expandable|Desktop|Media Station|Everything")
    private val descriptions=listOf(
        "Floating digital clock|Fine time and date|Battery ring with time|Small date and clock|Stacked hours and minutes|Overlapping moon and power gauge",
        "Clear clock with lit edges|Black glass analog dial|Frosted calendar|Silver power bands|Edge-lit date and clock|Smoked world clocks",
        "Spinning record and transport|Twin reel player|Disc with metal display|Disc and remaining time|Animated bars and track|Wide art and transport",
        "Dotted clock panel|LCD time and power|Stereo meter|Time and temperature|Uptime terminal|Split flip clock",
        "Power and memory dials|Luminous clock|Segmented storage panel|Orbital time|Geometric analog dial|Orbiting system gauges",
        "Instant print with date|Rotating slideshow|Photo and date stamp|Three film frames|Asymmetric photo mosaic|Full photo with time",
        "Segmented battery level|RAM and disk gauges|Battery temperature|Connection and Wi-Fi shortcut|Screen usage and uptime|Charge state and power",
        "Lights, switch and scene|Two-room switches|Brightness and color|Temperature and humidity|Four scene shortcuts|Night scene and dimmer",
        "Calendar and upcoming events|Tap-to-complete tasks|Upcoming calendar events|Days until your event|Daily checklist resets by date|Seven-day date strip and agenda",
        "Clock beside playback|Device status and shortcuts|Tap Details for controls|Calendar and system panel|Player with 10-second seeking|Weather, tasks and playback")
    val designs=groups.flatMapIndexed{group,category->
        titles[group].split('|').mapIndexed{i,title->
            StudioLibrary.Design(title,descriptions[group].split('|')[i],category,group==9){
                Board(group,i,title,category).build()
            }
        }
    }
    private class Board(val group:Int,val i:Int,val name:String,val category:String){
        val layers=mutableListOf<CanvasLayer>()
        val ink=when(group){
            3->listOf("#FF7650","#172617","#60FFEB","#FFB344","#85FF88","#FFFFFF")[i]
            4->listOf("#AAFFBB","#FF85E7","#FCDB67","#78E7FF","#E5E5FF","#96B4FF")[i]
            6->listOf("#AAFFD0","#A0CEFF","#FF987D","#9AF0E1","#E7C0FF","#DBFF8C")[i]
            7->listOf("#C8D9FF","#FDD8BD","#FFA3F5","#81F6FA","#DCC2FF","#FFD597")[i]
            8->"#FFE7BF"
            else->"#FFFFFF"
        }
        fun box(x:Int,y:Int,w:Int,h:Int)=LayerBox(x/100f,y/100f,w/100f,h/100f)
        fun add(kind:String,x:Int,y:Int,w:Int,h:Int,size:Int=18,value:String="",opt:String="",wide:LayerBox?=null,style:(CanvasLayer)->CanvasLayer={it}){
            val base=CanvasLayer.create(kind)
            val other=wide?:when{
                y+h<=50->box(x/2,y*2,maxOf(6,w/2),h*2)
                y>=50->box(50+x/2,(y-50)*2,maxOf(6,w/2),h*2)
                else->box(x,y,w,h)
            }
            layers+=style(base.copy(x=x/100f,y=y/100f,width=w/100f,height=h/100f,
                wideBox=other,color=ink,size=size,value=if(kind=="HA control")"" else value.ifEmpty{base.value},
                option=opt.ifEmpty{base.option},font=if(group==3)"Mono" else "Sans")).fitted()
        }
        fun label(v:String,y:Int,x:Int=6,w:Int=88,size:Int=13)=add("Text",x,y,w,10,size,v){it.copy(weight=600,tracking=9)}
        fun clock(y:Int=12,size:Int=48)=add("Clock",5,y,90,30,size)
        fun date(y:Int=66)=add("Date",6,y,88,16,17)
        fun ring(x:Int,y:Int,w:Int,source:String="Battery")=add("Ring",x,y,w,w,16,opt=source){it.copy(stroke=5)}
        fun line(y:Int,meter:String="battery")=add("Progress",7,y,86,8){it.copy(progressStyle="Segments",meter=meter,stroke=8)}
        fun block(x:Int,y:Int,w:Int,h:Int,color:String,wide:LayerBox?=null,shape:String="Rounded")=
            add("Shape",x,y,w,h,wide=wide){it.copy(color=color,shapeStyle=shape,radius=8)}
        fun pair(){
            for(k in 0..1){
                val x=5+k*47
                val wide=box(5+k*47,9,43,82)
                if(i==5)add("Shape",x,17,43,66,opt="Flap",wide=wide){it.copy(color="#171717")}
                add("Clock",x,17,43,66,72,opt=if(k==0)"Hours" else "Minutes",wide=wide)
            }
        }
        fun player(){
            add("Track title",5,52,90,12,19){it.copy(weight=700)}
            add("Artist",5,64,90,9,13){it.copy(opacity=70)}
            add("Progress",7,73,86,6){it.copy(progressStyle="Dot",stroke=3)}
            listOf("Previous","Play / pause","Next").forEachIndexed{k,t->add(t,8+28*k,79,28,20,22)}
        }
        fun art(x:Int=29,w:Int=42,spin:Boolean=false)=add("Album art",x,4,w,42){it.copy(mask=if(spin)"Circle" else "Rounded",spin=spin)}
        fun tile(n:Int,title:String,option:String){
            add("HA control",4+n%2*47,4+n/2*50,45,42,16,opt=option){it.copy(label=title)}
        }
        fun tasks(y:Int,h:Int,daily:Boolean=false)=add("Checklist",7,y,86,h,16,
            if(daily)"[ ] Water\n[ ] Walk\n[ ] Read" else "[ ] First task\n[ ] Second task\n[ ] Third task",
            if(daily)"Daily habit" else "")
        fun build():Preset{
            var p=Preset(type="Custom",name=name,folder=category,wideAt=360,radius=24,
                glassStyle="Gradient",gradientStart="#242535",gradientEnd="#08090D",gradientAngle=130,opacity=94,
                color=ink,highlight=14,innerShade=24,edgeGlow=12,glowColor=ink)
            when(group){
                0->{
                    p=p.copy(gradientStart="#000000",gradientEnd="#000000",opacity=100,highlight=0,innerShade=0,edgeGlow=0,borderWidth=0)
                    when(i){
                        0->add("Clock",4,26,92,48,76,wide=box(8,10,84,80))
                        1->{add("Clock",5,10,90,36,48){it.copy(font="Serif",weight=200)};date()}
                        2->{ring(28,3,44);add("Clock",6,58,88,32,42)}
                        3->{add("Date",16,32,68,12,12);add("Clock",18,55,64,14,17)}
                        4->{add("Clock",10,2,80,46,82,opt="Hours");add("Clock",10,52,80,46,82,opt="Minutes"){it.copy(color="#AAAAAA")}}
                        5->{ring(29,4,42);block(41,3,39,39,"#000000",shape="Circle");label("POWER   {battery}%",68)}
                    }
                }
                1->{
                    p=GalleryLook.glass(p,i)
                    when(i){
                        0->{clock();date();label("CRYSTAL",84)}
                        1->{add("Analog clock",28,3,44,44);date(62);add("Battery",20,80,60,12)}
                        2->add("Calendar",6,5,88,90,wide=box(15,4,70,92))
                        3->{label("POWER",7);add("Battery",8,19,84,28,36);line(61);add("System info",6,74,88,15,opt="Charging status")}
                        4->{clock();add("Shape",7,54,86,6){it.copy(color="#80EBFF",fillEnd="#FF76CE")};date()}
                        5->{label("TOKYO",5);add("World clock",6,18,88,26,31,opt="Asia/Tokyo");label("LONDON",56);add("World clock",6,69,88,26,31,opt="Europe/London")}
                    }
                }
                2->{
                    p=p.copy(smart=SmartRule(mode="Album artwork"))
                    when(i){
                        0->art(spin=true)
                        1->add("Progress",5,3,90,44,opt="Tape")
                        2->{block(4,3,92,44,"#525560");art(8,40,true);add("Text",50,11,42,23,15,"MD · {remaining}"){it.copy(font="Mono")}}
                        3->{art(17,66,true);add("Text",67,26,30,15,13,"{remaining}")}
                        4->add("Music bars",6,6,88,39)
                        5->{add("Album art",0,0,100,100,wide=box(0,0,100,100)){it.copy(blur=12,opacity=32)};art(6,88)}
                    }
                    player()
                }
                3->{
                    p=p.copy(gradientStart=if(i==1)"#CBD4A7" else "#111215",gradientEnd=if(i==1)"#8D9F79" else "#030405",radius=10)
                    when(i){
                        0->{add("Clock",4,8,92,36,55,opt="Matrix");add("Progress",30,51,40,30,opt="Dots"){it.copy(meter="battery")};date(82)}
                        1->{label("DIGITAL",2);add("Clock",5,15,90,33,50,opt="Segments");line(55);add("Battery",6,69,88,22,21)}
                        2->{add("Music bars",6,5,88,29);label("STEREO",36);add("Clock",6,57,88,35,42)}
                        3->{clock();label("BATTERY TEMP",55);add("System info",6,68,88,20,22,opt="Battery temperature")}
                        4->{label("> SYSTEM.UPTIME",5);add("System info",6,20,88,24,21,opt="Uptime");label("> NETWORK",55);add("Network",6,70,88,20)}
                        5->pair()
                    }
                }
                4->{
                    p=p.copy(edgeGlow=56,highlight=22,gradientStart="#111B29")
                    when(i){
                        0->{ring(8,4,40);ring(52,4,40,"RAM used");label("PWR      /      RAM",56);line(75)}
                        1->{add("Shape",5,4,90,42){it.copy(color="#26152F",outline=2,outlineColor=ink,glow=12)};clock(10);date()}
                        2->{label("STORAGE",6);line(24,"storage");add("System info",5,57,90,22,opt="Storage used");label("DISK  /  01",82)}
                        3->{block(27,2,46,46,"#204868",shape="Circle");add("Analog clock",31,6,38,38);add("Clock",8,57,84,34,38)}
                        4->{block(27,2,46,46,"#353548",shape="Diamond");add("Analog clock",34,9,32,32);label("VECTOR",56);date(71)}
                        5->{ring(29,3,42);ring(10,55,36,"RAM used");ring(54,55,36,"Storage used")}
                    }
                }
                5->when(i){
                    0->{block(5,4,90,92,"#ECE7DC",box(5,4,90,92));add("Photo",10,9,80,64,wide=box(9,10,54,80));add("Date",10,77,80,12,15,wide=box(65,36,28,24)){it.copy(color="#171717")}}
                    1->add("Slideshow",2,2,96,96,wide=box(1,2,98,96)){it.copy(interval=15)}
                    2->{add("Photo",4,5,92,90,wide=box(2,5,96,90)){it.copy(opacity=56)};add("Date",8,74,84,15,16,wide=box(55,73,40,16)){it.copy(color="#FFBD66",font="Mono")}}
                    3->{for(k in 0..2)add("Photo",4+k*31,16,29,68,wide=box(4+k*31,9,29,82)){it.copy(radius=1)};for(k in 0..7)block(5+k*12,5,6,6,"#BBBBBB",box(5+k*12,1,6,6))}
                    4->{add("Photo",3,4,54,92,wide=box(3,4,58,92));for(k in 0..1)add("Photo",59,4+k*47,38,45,wide=box(63,4+k*47,34,45))}
                    5->{add("Photo",0,0,100,100,wide=box(0,0,100,100)){it.copy(opacity=65,radius=24)};clock();date()}
                }
                6->when(i){
                    0->{add("Battery",6,8,88,37,45);line(58);label("POWER CELL",77)}
                    1->{
                        // Each caption stays under its ring in both layouts.
                        for(k in 0..1){
                            add("Ring",7+k*45,4,41,41,16,opt=listOf("RAM used","Storage used")[k],wide=box(5+k*23,14,20,50)){it.copy(stroke=5)}
                            add("Text",7+k*45,52,41,11,12,listOf("RAM","STORAGE")[k],wide=box(3+k*23,70,24,16)){it.copy(weight=600,tracking=2)}
                        }
                        add("Progress",7,71,86,8,wide=box(56,30,38,14)){it.copy(progressStyle="Segments",meter="battery",stroke=8)}
                        add("Text",6,83,88,10,13,"BATTERY   {battery}%",wide=box(54,54,42,16)){it.copy(weight=600,tracking=9)}
                    }
                    2->{label("BATTERY TEMP",6);add("System info",6,21,88,24,30,opt="Battery temperature");add("System info",6,62,88,22,opt="Charging status")}
                    3->{label("CONNECTION",6);add("Network",6,21,88,25,25);add("Settings shortcut",8,60,84,30,opt="Wi-Fi")}
                    4->{label("SCREEN TIME",6);add("Screen time",6,21,88,24,24);label("UPTIME",56);add("System info",6,70,88,21,opt="Uptime")}
                    5->{ring(28,3,44);add("System info",6,54,88,17,opt="Charging status");add("System info",6,74,88,15,opt="Battery temperature")}
                }
                7->when(i){
                    0->{tile(0,"Light","Toggle light");tile(1,"Outlet","Toggle switch");tile(2,"Dim","Brightness");tile(3,"Scene","Activate scene")}
                    1->{tile(0,"Office","Toggle light");tile(1,"Living","Toggle light");tile(2,"Desk","Toggle switch");tile(3,"Fan","Toggle switch")}
                    2->{add("HA control",5,5,90,40,opt="Brightness"){it.copy(label="Brightness")};add("HA control",5,55,90,40,opt="Light color"){it.copy(label="Color")}}
                    3->{add("HA control",6,6,88,38,22,opt="Temperature"){it.copy(label="Temperature")};add("HA control",6,56,88,38,22,opt="Humidity"){it.copy(label="Humidity")}}
                    4->listOf("Morning","Work","Movie","Night").forEachIndexed{n,v->tile(n,v,"Activate scene")}
                    5->{clock();tile(2,"Night","Activate scene");tile(3,"Dim","Brightness")}
                }
                8->when(i){
                    0->{date(5);add("Clock",6,23,88,22,32);add("Agenda",5,53,90,43,14)}
                    1->{label("FOCUS",6);add("Switch",9,27,82,19,wide=box(4,46,45,28)){it.copy(label="Quiet time")};tasks(53,43)}
                    2->{date(5);add("Agenda",6,25,88,70,18,wide=box(50,5,47,90));add("Clock",6,27,88,18,30,wide=box(4,41,42,35)){it.copy(displayOn="Unfolded")}}
                    3->{label("UNTIL",6);add("Countdown",5,19,90,27,32);add("Calendar",6,53,88,44)}
                    4->{label("TODAY’S HABITS",7);date(28);tasks(51,45,true)}
                    5->{add("Calendar",5,6,90,38,opt="Week");add("Agenda",5,53,90,43,14)}
                }
                9->when(i){
                    0->{clock();player()}
                    1->{add("Battery",5,4,42,20,23);add("Network",48,4,47,20);line(31);add("Settings shortcut",5,57,43,32,opt="Wi-Fi");add("Settings shortcut",51,57,44,32,opt="Bluetooth")}
                    2->{clock();add("Button",6,55,88,17,15,"Details ↕"){it.copy(action="Toggle details")};add("Battery",6,75,88,20){it.copy(showWhen="Collapsed")};listOf("Previous","Play / pause","Next").forEachIndexed{k,v->add(v,5+30*k,75,30,22){it.copy(showWhen="Expanded")}}}
                    3->{add("Calendar",4,3,92,44);label("SYSTEM",55);add("System info",6,67,88,15,opt="RAM used");add("Battery",6,83,88,13)}
                    4->{art();player();add("Button",2,12,24,25,13,"−10s"){it.copy(action="Back 10s")};add("Button",74,12,24,25,13,"+10s"){it.copy(action="Forward 10s")}}
                    5->{add("Clock",4,4,55,18,25);add("Weather",60,4,36,18,17);tasks(23,25);player()}
                }
            }
            return p.copy(layers=layers)
        }
    }
}
