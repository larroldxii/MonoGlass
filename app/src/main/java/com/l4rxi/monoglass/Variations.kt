package com.l4rxi.monoglass

import com.l4rxi.monoglass.StudioLibrary.Design

/** Three alternative layouts for each widget that leads the gallery. They keep the widget's subject and change its composition. */
internal object Variations {
    private const val light="Frost"
    private const val oled="Pure OLED"
    private val transport=listOf("Previous","Play / pause","Next")
    private fun b(vararg v:Int)=v.toList()

    private fun look(of:String,name:String,summary:String,surface:String=NocturneArt.surface,draw:Nocturne.Sheet.()->Unit)=of to
        Design(of+" · "+name,summary,"Variations",true){
            QuickStyles.apply(Nocturne.sheet(of+" · "+name,"Gallery",draw),surface)
        }

    /** Three playback buttons inside one box per layout. */
    private fun Nocturne.Sheet.keys(cover:List<Int>,wide:List<Int>){
        transport.forEachIndexed{i,kind->
            fun cell(v:List<Int>)=b(v[0]+i*v[2]/3,v[1],v[2]/3,v[3])
            put(kind,cell(cover),cell(wide),option="Transport",align="Center")
        }
    }
    private fun Nocturne.Sheet.track(cover:List<Int>,wide:List<Int>,size:Int=21,align:String="Left")=put("Track title",cover,wide,size,weight=600,align=align)
    private fun Nocturne.Sheet.artist(cover:List<Int>,wide:List<Int>,align:String="Left")=put("Artist",cover,wide,14,"Record",opacity=72,align=align)
    private fun Nocturne.Sheet.bar(cover:List<Int>,wide:List<Int>)=put("Progress",cover,wide){it.copy(stroke=3)}
    private fun Nocturne.Sheet.panel(cover:List<Int>,wide:List<Int>,radius:Int=16)=put("Shape",cover,wide){it.copy(color="#262626",radius=radius)}

    private val all:List<Pair<String,Design>> = listOf(
        look("Time / mono","Stacked","Hours above minutes with the date beside them"){
            put("Clock",b(7,3,56,48),b(5,8,31,84),100,"Hours",weight=500)
            put("Clock",b(7,49,56,48),b(36,8,31,84),100,"Minutes",weight=300,opacity=66)
            put("Date",b(64,9,30,24),b(71,20,25,34),40,"Day",weight=300)
            put("Date",b(58,34,38,12),b(71,58,25,16),15,"Month",opacity=66)
        },
        look("Time / mono","Ring","The time inside a ring that follows your charge"){
            put("Ring",b(4,4,92,92),b(3,5,43,90),20,"Battery","Halo","Center"){it.copy(showValue=false)}
            put("Clock",b(17,33,66,34),b(9,32,31,36),60,weight=300,align="Center")
            put("Date",b(54,24,40,18),b(54,24,40,18),24,"Weekday",weight=500){it.copy(displayOn="Unfolded")}
            put("Date",b(54,42,40,14),b(54,42,40,14),17,"Month day",opacity=66){it.copy(displayOn="Unfolded")}
            put("Battery",b(38,68,24,11),b(54,62,40,14),15,align="Center",opacity=80){it.copy(displayOn="Cover")}
            put("Battery",b(38,68,24,11),b(54,62,40,14),17,opacity=80){it.copy(displayOn="Unfolded")}
        },
        look("Time / mono","Daylight","Dark type on a light card, day first",light){
            put("Date",b(8,8,84,22),b(5,10,50,24),32,"Weekday",weight=600)
            put("Date",b(8,30,84,13),b(5,33,34,15),17,"Month day",opacity=70)
            put("Clock",b(7,56,86,38),b(40,40,56,54),84,weight=300)
        },

        look("Orbit","Charge ring","Watch hands inside your battery level"){
            put("Ring",b(4,4,92,92),b(3,5,43,90),20,"Battery","Halo","Center"){it.copy(showValue=false)}
            put("Analog clock",b(16,16,68,68),b(9,18,31,64),option="Index")
            put("Battery",b(54,22,40,36),b(54,22,40,36),56,weight=300){it.copy(displayOn="Unfolded")}
            put("System info",b(54,60,40,14),b(54,60,40,14),15,"Charging status",opacity=70){it.copy(displayOn="Unfolded")}
        },
        look("Orbit","Bare hands","Only the hands and hour marks, on pure black",oled){
            put("Analog clock",b(5,5,90,90),b(29,4,42,92))
            put("Date",b(5,40,20,20),b(5,40,22,20),17,"Weekday"){it.copy(displayOn="Unfolded")}
            put("Battery",b(74,40,20,20),b(73,40,22,20),17,align="Right"){it.copy(displayOn="Unfolded")}
        },
        look("Orbit","Twin","Analog and digital time together",light){
            put("Analog clock",b(7,6,50,50),b(4,8,41,84),option="Index")
            put("Battery",b(60,9,33,16),b(53,66,42,16),17,weight=500,align="Right"){it.copy(displayOn="Cover")}
            put("Battery",b(60,9,33,16),b(53,68,42,16),17,opacity=72){it.copy(displayOn="Unfolded")}
            put("Clock",b(7,60,86,34),b(52,18,45,46),64,weight=400)
        },

        look("Now playing","Poster","Full-size artwork with the title over it"){
            put("Album art",b(0,0,100,100),b(0,0,100,100)){it.copy(opacity=46,radius=28)}
            track(b(8,48,84,17),b(5,42,58,22),25)
            artist(b(8,64,84,11),b(5,64,58,14))
            bar(b(8,82,60,6),b(5,82,58,6))
            put("Play / pause",b(72,73,22,22),b(76,28,19,44),value="Lumen",align="Center")
        },
        look("Now playing","Compact disc","A disc cut from the album cover"){
            put("Album art",b(20,4,60,54),b(3,6,41,88),option="CD",align="Center"){it.copy(mask="Circle",spin=true)}
            track(b(6,59,88,13),b(48,12,48,18),19,"Center")
            keys(b(11,75,78,20),b(48,56,48,32))
            put("Artist",b(48,31,48,14),b(48,31,48,14),14,"Record",opacity=72,align="Center"){it.copy(displayOn="Unfolded")}
        },
        look("Now playing","Waveform","No artwork, just the sound and the song",light){
            track(b(8,8,84,16),b(5,12,54,20),24)
            artist(b(8,24,84,11),b(5,32,54,14))
            put("Music bars",b(8,40,84,28),b(5,52,54,36),option="Bars",value="Position")
            keys(b(8,74,84,20),b(63,30,34,40))
        },

        look("Turntable","B-side","The record on the right, the song on the left"){
            put("Album art",b(34,4,62,62),b(52,4,44,92),option="Groove",align="Center"){it.copy(mask="Circle",spin=true)}
            track(b(7,68,64,14),b(5,14,44,20),21)
            artist(b(7,82,64,11),b(5,34,44,14))
            put("Play / pause",b(74,72,20,22),b(5,58,13,30),value="Lumen",align="Center")
            put("Text",b(7,8,26,11),b(21,64,28,16),13,value="{remaining}",opacity=66)
        },
        look("Turntable","Sleeve","The album cover beside its record",oled){
            put("Album art",b(36,8,56,50),b(20,10,37,80),option="Groove"){it.copy(mask="Circle",spin=true)}
            put("Album art",b(7,8,50,50),b(4,10,36,80)){it.copy(radius=8)}
            track(b(7,63,86,14),b(59,14,38,20),19)
            keys(b(12,78,76,18),b(59,54,37,34))
            put("Artist",b(59,34,38,14),b(59,34,38,14),14,"Record",opacity=72){it.copy(displayOn="Unfolded")}
        },
        look("Turntable","Studio deck","A turntable seen from above with its tonearm",light){
            put("Album art",b(6,5,88,54),b(3,8,46,84),option="Tonearm",align="Center"){it.copy(mask="Circle",spin=true)}
            track(b(7,61,86,13),b(53,14,43,20),19,"Center")
            keys(b(12,77,76,18),b(53,55,43,32))
            put("Artist",b(53,34,43,14),b(53,34,43,14),14,"Record",opacity=72,align="Center"){it.copy(displayOn="Unfolded")}
        },

        look("System monitor","Dot columns","Three grids of dots that fill with use",oled){
            listOf("battery" to "Battery","ram" to "Memory","storage" to "Storage").forEachIndexed{i,(source,name)->
                put("Progress",b(5+i*31,10,28,52),b(5+i*32,8,26,60),option="Dots"){it.copy(meter=source)}
                put("Text",b(3+i*31,64,32,14),b(4+i*32,69,28,14),17,value="{$source}%",align="Center",weight=500)
                put("Text",b(3+i*31,79,32,11),b(4+i*32,82,28,11),12,value=name,align="Center",opacity=66)
            }
        },
        look("System monitor","Levels","Segmented bars with exact figures"){
            listOf("battery" to "Battery","ram" to "Memory","storage" to "Storage").forEachIndexed{i,(source,name)->
                val y=8+i*30
                put("Text",b(7,y,50,12),b(5,y+2,26,18),15,value=name,opacity=76)
                put("Text",b(60,y,33,12),b(82,y+2,13,18),15,value="{$source}%",align="Right",weight=600)
                put("Progress",b(7,y+14,86,9),b(33,y+4,46,14)){it.copy(meter=source,progressStyle="Segments",stroke=9)}
            }
        },
        look("System monitor","Battery first","A large charge reading with memory and storage below",light){
            put("Battery",b(7,6,86,42),b(5,14,44,56),84,weight=300)
            put("System info",b(8,46,84,11),b(6,70,42,14),14,"Charging status",opacity=70)
            listOf("RAM used" to "Memory","Storage used" to "Storage").forEachIndexed{i,(source,name)->
                put("Ring",b(7+i*45,62,30,30),b(54+i*22,12,20,56),13,source,"Halo","Center")
                put("Text",b(54+i*22,72,20,14),b(54+i*22,72,20,14),13,value=name,align="Center",opacity=76){it.copy(displayOn="Unfolded")}
            }
        },

        look("Month at a glance","Big day","Today as a poster",light){
            put("Date",b(8,7,84,15),b(56,24,40,20),22,"Weekday",weight=600)
            put("Date",b(4,20,92,60),b(4,6,48,88),100,"Day",weight=300,align="Center")
            put("Date",b(8,80,84,13),b(56,44,40,16),18,"Month",opacity=72)
        },
        look("Month at a glance","Week ahead","This week with the events that follow"){
            put("Date",b(8,6,84,15),b(5,10,36,18),20,"Month",weight=600)
            put("Calendar",b(5,22,90,28),b(4,32,48,46),option="Week dates")
            put("Agenda",b(8,54,86,40),b(56,12,41,76),14,value="Timeline")
        },
        look("Month at a glance","Split","The day on a panel beside the full month",oled){
            panel(b(4,4,92,35),b(3,6,33,88))
            put("Date",b(9,6,34,31),b(6,12,27,50),76,"Day",weight=300,align="Center")
            put("Date",b(46,13,46,16),b(6,66,27,16),18,"Weekday",weight=500,align="Center")
            put("Calendar",b(5,42,90,54),b(40,8,56,84),option="Dates")
        },

        look("Until then","Big number","The days left, as large as they fit"){
            put("Text",b(8,8,84,14),b(5,14,90,16),18,value="Until then",weight=500,opacity=80)
            put("Countdown",b(6,34,88,50),b(4,34,92,54),84,align="Left",value=java.time.LocalDate.now().plusDays(7).toString(),weight=300)
        },
        look("Until then","Postcard","Your photo behind the countdown"){
            put("Photo",b(0,0,100,100),b(0,0,100,100)){it.copy(opacity=58,radius=28)}
            put("Countdown",b(8,54,84,26),b(5,42,80,36),46,align="Left",value=java.time.LocalDate.now().plusDays(7).toString(),weight=600)
            put("Text",b(8,80,84,12),b(5,76,80,15),15,value="Until then",weight=500)
        },
        look("Until then","Today and then","Today's date facing the days left",light){
            put("Date",b(8,6,84,34),b(5,12,40,52),80,"Day",weight=300)
            panel(b(6,56,88,38),b(50,10,46,80))
            put("Text",b(10,60,80,11),b(54,20,38,15),14,value="Until then",align="Center",opacity=80)
            put("Countdown",b(10,71,80,20),b(54,38,38,34),36,align="Center",value=java.time.LocalDate.now().plusDays(7).toString(),weight=600)
            put("Date",b(8,40,84,11),b(5,68,40,16),16,"Month",opacity=72)
        },

        look("Weather station","Big sky","A large sky symbol with the temperature under it"){
            put("Weather",b(22,4,56,46),b(4,10,40,80),option="Condition",value="Lumen sky",align="Center")
            put("Weather",b(8,49,84,30),b(48,12,48,46),64,"Temperature",align="Center",weight=300)
            put("Weather",b(8,80,84,13),b(48,64,48,16),16,"Today high / low",align="Center",opacity=72)
        },
        look("Weather station","Hour by hour","The next six hours lead",light){
            put("Weather",b(8,7,50,24),b(5,10,26,32),44,"Temperature",weight=400)
            put("Weather",b(58,8,34,12),b(5,46,26,14),16,"Condition",align="Right",weight=500){it.copy(displayOn="Cover")}
            put("Weather",b(58,8,34,12),b(5,46,26,14),16,"Condition",weight=500){it.copy(displayOn="Unfolded")}
            put("Weather",b(50,20,42,11),b(5,64,28,14),13,"Today high / low",align="Right",opacity=72){it.copy(displayOn="Cover")}
            put("Weather",b(50,20,42,11),b(5,64,28,14),14,"Today high / low",opacity=72){it.copy(displayOn="Unfolded")}
            put("Weather",b(4,38,92,57),b(35,8,62,84),option="Hourly",value="Curve",align="Center")
        },
        look("Weather station","Conditions","Temperature with humidity and wind on their own tiles"){
            put("Weather",b(7,6,58,32),b(4,10,38,46),64,"Temperature",weight=300)
            put("Weather",b(68,9,25,25),b(6,58,14,32),option="Condition",value="Lumen sky",align="Center")
            put("Weather",b(8,38,84,12),b(22,64,24,18),16,"Condition",weight=500)
            put("Weather",b(6,56,43,38),b(48,10,23,80),20,"Humidity","Metric","Center",500)
            put("Weather",b(51,56,43,38),b(73,10,23,80),20,"Wind","Metric","Center",500)
        },

        look("Photo frame","Edge to edge","One photo with today's date in the corner"){
            put("Photo",b(0,0,100,100),b(0,0,100,100)){it.copy(radius=28)}
            put("Date",b(8,78,84,14),b(5,74,60,17),18,"Weekday",weight=600){it.copy(shadow=6)}
        },
        look("Photo frame","Round","A circular portrait with the time",light){
            put("Photo",b(18,5,64,64),b(4,8,39,84)){it.copy(mask="Circle")}
            put("Clock",b(8,71,84,24),b(48,20,48,44),44,weight=300,align="Center")
            put("Date",b(48,65,48,15),b(48,65,48,15),16,"Month day",align="Center",opacity=72){it.copy(displayOn="Unfolded")}
        },
        look("Photo frame","Postage","A framed print with the date underneath",oled){
            put("Photo",b(8,7,84,64),b(4,8,58,84)){it.copy(radius=6)}
            put("Date",b(8,75,50,16),b(67,24,30,20),21,"Weekday",weight=600)
            put("Date",b(58,75,34,16),b(67,46,30,16),15,"Month day",align="Right",opacity=66){it.copy(displayOn="Cover")}
            put("Date",b(58,75,34,16),b(67,46,30,16),15,"Month day",opacity=66){it.copy(displayOn="Unfolded")}
        },

        look("Vinyl player","Cassette","Tape reels that wind with the track"){
            put("Progress",b(6,5,88,46),b(3,9,46,82),option="Tape")
            track(b(7,54,86,14),b(53,12,43,20),20,"Center")
            keys(b(11,74,78,20),b(53,56,43,32))
            put("Artist",b(53,32,43,14),b(53,32,43,14),14,"Record",opacity=72,align="Center"){it.copy(displayOn="Unfolded")}
        },
        look("Vinyl player","Record deck","A full deck with elapsed and remaining time",oled){
            put("Album art",b(6,5,88,46),b(3,8,46,70),option="Deck",align="Center"){it.copy(mask="Circle",spin=true)}
            put("Text",b(7,53,30,9),b(4,80,20,12),12,value="{elapsed}",opacity=70)
            put("Text",b(63,53,30,9),b(28,80,20,12),12,value="{remaining}",align="Right",opacity=70)
            track(b(7,62,86,13),b(53,12,43,20),19)
            keys(b(11,77,78,19),b(53,58,43,30))
            put("Artist",b(53,32,43,14),b(53,32,43,14),14,"Record",opacity=72){it.copy(displayOn="Unfolded")}
        },
        look("Vinyl player","Big record","One large record. Tap the button to play or pause",light){
            put("Album art",b(5,5,90,90),b(3,5,43,90),option="Groove",align="Center"){it.copy(mask="Circle",spin=true)}
            put("Play / pause",b(73,73,23,23),b(53,56,16,34),value="Lumen",align="Center")
            put("Track title",b(53,14,43,20),b(53,14,43,20),21,weight=600){it.copy(displayOn="Unfolded")}
            put("Artist",b(53,34,43,14),b(53,34,43,14),14,"Record",opacity=72){it.copy(displayOn="Unfolded")}
        },

        look("Daily dashboard","Tiles","Four readings on equal tiles"){
            listOf("Battery temperature","RAM used","Storage used","Uptime").forEachIndexed{i,source->
                put("System info",b(5+i%2*46,5+i/2*46,44,44),b(3+i%2*48,6+i/2*46,46,42),16,source,"Metric","Center",500)
            }
        },
        look("Daily dashboard","Morning","Time, weather, charge and your next event",light){
            put("Clock",b(7,6,86,34),b(4,10,48,56),76,weight=300)
            put("Date",b(8,40,50,12),b(5,68,46,16),16,"Weekday",weight=500)
            put("Weather",b(60,40,32,12),b(58,12,18,18),16,"Temperature",align="Right",weight=500){it.copy(displayOn="Cover")}
            put("Weather",b(60,40,32,12),b(58,12,18,18),18,"Temperature",weight=500){it.copy(displayOn="Unfolded")}
            put("Battery",b(78,12,18,18),b(78,12,18,18),18,align="Right",opacity=80){it.copy(displayOn="Unfolded")}
            put("Agenda",b(7,58,86,36),b(57,38,40,50),14,option="Compact",value="Timeline")
        },
        look("Daily dashboard","Fuel gauge","The card fills with your charge behind the details",oled){
            put("Progress",b(0,0,100,100),b(0,0,100,100),option="Fill"){it.copy(meter="battery")}
            put("Battery",b(7,6,86,38),b(5,12,46,52),76,weight=300)
            put("System info",b(8,44,84,11),b(5,68,46,15),15,"Charging status",opacity=80)
            put("Text",b(8,66,84,12),b(52,26,34,18),15,value="Memory {ram}%",weight=500)
            put("Text",b(8,80,84,12),b(52,52,34,18),15,value="Storage {storage}%",weight=500)
        },

        look("Upcoming agenda","Next up","Only the next event, large"){
            put("Text",b(8,8,84,13),b(5,14,60,15),15,value="Next up",weight=500,opacity=70)
            put("Agenda",b(8,26,84,46),b(5,32,60,54),26,"Next countdown",weight=600)
            put("Date",b(8,79,84,12),b(68,14,27,15),14,"Month day",opacity=66)
        },
        look("Upcoming agenda","Day sheet","A light page with the date as its heading",light){
            put("Date",b(7,5,30,27),b(4,8,24,48),60,"Day",weight=600)
            put("Date",b(40,8,52,12),b(5,58,26,15),17,"Weekday",weight=600)
            put("Date",b(40,20,52,11),b(5,73,26,14),14,"Month",opacity=72)
            put("Agenda",b(7,38,87,56),b(34,10,62,80),15,value="Timeline")
        },
        look("Upcoming agenda","Clock and plan","The time with what comes after it",oled){
            put("Clock",b(6,5,88,36),b(3,14,46,58),84,weight=300)
            put("Date",b(8,41,84,11),b(5,72,44,14),15,"Weekday",opacity=70)
            put("Agenda",b(7,57,87,37),b(54,14,43,72),15,option="Compact",value="Timeline")
        },

        look("Today's checklist","Progress ring","Daily habits with a ring that closes as you go"){
            put("Ring",b(7,6,34,34),b(4,10,36,80),18,"Habits","Halo","Center")
            put("Text",b(46,10,46,13),b(46,10,46,13),18,value="Today",weight=600){it.copy(displayOn="Cover")}
            put("Date",b(46,23,46,11),b(46,23,46,11),14,"Month day",opacity=66){it.copy(displayOn="Cover")}
            put("Checklist",b(7,45,86,50),b(46,11,50,78),17,"Daily habit","[ ] Stretch\n[ ] Read\n[ ] Walk",weight=500)
        },
        look("Today's checklist","Note","A plain light note",light){
            put("Checklist",b(7,7,86,86),b(5,9,90,82),19,value="[ ] First task\n[ ] Second task\n[ ] Third task",weight=500)
        },
        look("Today's checklist","Clock and list","The time above your tasks",oled){
            put("Clock",b(6,5,88,36),b(3,14,46,58),84,weight=300)
            put("Date",b(5,72,44,14),b(5,72,44,14),15,"Weekday",opacity=70){it.copy(displayOn="Unfolded")}
            put("Checklist",b(7,46,86,49),b(54,11,42,78),17,value="[ ] First task\n[ ] Second task\n[ ] Third task",weight=500)
        },

        look("Across the world","Home first","Your own time large, two cities below"){
            put("Clock",b(6,5,88,42),b(3,14,46,58),84,weight=300)
            put("Date",b(5,72,44,14),b(5,72,44,14),15,"Weekday",opacity=70){it.copy(displayOn="Unfolded")}
            listOf("Europe/London","Asia/Tokyo").forEachIndexed{i,zone->
                put("World clock",b(48,54+i*21,46,18),b(74,18+i*36,22,28),22,zone,align="Right",weight=500)
                put("Text",b(7,54+i*21,40,18),b(54,18+i*36,20,28),15,value=zone.substringAfter('/'),opacity=76)
            }
        },
        look("Across the world","Night and day","Two cities on facing panels",oled){
            listOf("America/New_York","Asia/Tokyo").forEachIndexed{i,zone->
                panel(b(5,5+i*46,90,44),b(3+i*48,7,46,86))
                put("World clock",b(9,8+i*46,82,24),b(6+i*48,18,40,40),38,zone,align="Center",weight=300)
                put("Text",b(9,33+i*46,82,12),b(6+i*48,62,40,16),15,value=zone.substringAfter('/').replace('_',' '),align="Center",opacity=76)
            }
        },
        look("Across the world","Departures","Four cities listed like a departure board",light){
            listOf("America/Los_Angeles","America/New_York","Europe/London","Asia/Tokyo").forEachIndexed{i,zone->
                put("Text",b(7,6+i*23,50,20),b(5+i%2*48,12+i/2*40,22,34),14,value=zone.substringAfter('/').replace('_',' '),weight=500,opacity=80)
                put("World clock",b(55,6+i*23,39,20),b(26+i%2*48,12+i/2*40,21,34),19,zone,align="Right",weight=500)
            }
        },

        look("Photo mosaic","Grid","Up to six photos in an even grid",oled){
            put("Photo collage",b(3,3,94,94),b(2,4,96,92))
        },
        look("Photo mosaic","Slideshow","One photo at a time with the day below"){
            put("Slideshow",b(0,0,100,100),b(0,0,100,100)){it.copy(radius=28,interval=15)}
            put("Date",b(8,78,84,14),b(5,74,60,17),18,"Weekday",weight=600){it.copy(shadow=6)}
        },
        look("Photo mosaic","Contact sheet","A filmstrip over the time and date",light){
            put("Photo collage",b(4,5,92,48),b(2,6,60,88),option="Filmstrip")
            put("Clock",b(7,56,86,26),b(65,18,32,34),44,weight=300)
            put("Date",b(8,82,84,11),b(65,56,32,16),15,"Month day",opacity=72)
        },

        look("Usage today","Centered","Just the number"){
            put("Screen time",b(5,28,90,36),b(4,18,92,50),60,weight=300,align="Center")
            put("Text",b(8,66,84,12),b(5,70,90,15),15,value="on screen today",align="Center",opacity=70)
        },
        look("Usage today","Balance","Screen time against your remaining charge",light){
            put("Text",b(8,8,84,11),b(5,14,42,14),14,value="Screen time",opacity=72)
            put("Screen time",b(7,19,86,25),b(4,28,44,46),42,weight=400)
            put("Text",b(8,54,84,11),b(55,14,40,14),14,value="Battery left",opacity=72)
            put("Battery",b(7,65,86,20),b(54,28,42,40),42,weight=400)
            put("Progress",b(8,88,84,6),b(55,76,40,6)){it.copy(meter="battery",stroke=4)}
        },
        look("Usage today","Day log","Usage, uptime and the next alarm in one list",oled){
            put("Text",b(7,10,40,18),b(5,14,34,20),14,value="Screen",opacity=66)
            put("Screen time",b(44,10,49,18),b(48,14,47,20),19,align="Right",weight=500)
            listOf("Uptime" to "Uptime","Alarm" to "Next alarm").forEachIndexed{i,(name,source)->
                put("Text",b(7,41+i*31,40,18),b(5,40+i*26,34,20),14,value=name,opacity=66)
                put("System info",b(36,41+i*31,57,18),b(48,40+i*26,47,20),17,source,align="Right",weight=500)
            }
        },

        look("Quick controls","Tiles","Large buttons on soft panels"){
            listOf("Wi-Fi","Bluetooth","Display").forEachIndexed{i,name->
                val cover=if(i<2)b(5+i*46,5,44,44) else b(5,51,90,44)
                panel(cover,b(3+i*32,10,30,80))
                put("Settings shortcut",cover,b(3+i*32,14,30,72),14,name,"Pictogram","Center"){it.copy(label=name)}
            }
        },
        look("Quick controls","Clock bar","The time with controls underneath",light){
            put("Clock",b(6,6,88,46),b(3,14,48,72),84,weight=300,align="Center")
            listOf("Wi-Fi","Bluetooth","Display").forEachIndexed{i,name->
                put("Settings shortcut",b(6+i*30,60,28,32),b(53+i*15,26,14,48),12,name,"Pictogram","Center"){it.copy(label=name)}
            }
        },
        look("Quick controls","List","Named rows for easy tapping",oled){
            listOf("Wi-Fi","Bluetooth","Display").forEachIndexed{i,name->
                panel(b(5,5+i*31,90,28),b(3,5+i*31,94,28),14)
                put("Settings shortcut",b(11,5+i*31,78,28),b(6,5+i*31,88,28),18,name,align="Center",weight=500){it.copy(label=name)}
            }
        },

        look("Room dashboard","Rows","Full-width rows, one device each"){
            listOf("Lights" to "Brightness","Scene" to "Activate scene","Climate" to "Temperature").forEachIndexed{i,(name,option)->
                put("HA control",b(5,5+i*31,90,28),b(3,5+i*31,94,28),15,option,align="Center",weight=500){it.copy(value="",label=name,radius=14)}
            }
        },
        look("Room dashboard","Climate","The room's temperature and humidity with one light",light){
            listOf("Temperature" to "Temperature","Humidity" to "Humidity","Lights" to "Brightness").forEachIndexed{i,(name,option)->
                put("HA control",if(i<2)b(5+i*46,5,44,44) else b(5,51,90,44),if(i<2)b(3+i*24,8,22,84) else b(51,8,46,84),15,option,align="Center",weight=500){
                    it.copy(value="",label=name,shapeStyle="Room tile")
                }
            }
        },
        look("Room dashboard","Bedside","A clock with two controls for the evening",oled){
            put("Clock",b(6,5,88,42),b(3,14,46,72),84,weight=300,align="Center")
            listOf("Lights" to "Brightness","Scene" to "Activate scene").forEachIndexed{i,(name,option)->
                put("HA control",b(5+i*46,51,44,44),b(52+i*23,8,22,84),15,option,align="Center",weight=500){
                    it.copy(value="",label=name,shapeStyle="Room tile")
                }
            }
        }
    )
    private val byWidget=all.groupBy({it.first},{it.second})
    fun of(title:String):List<Design> =byWidget[title].orEmpty()
    val widgets get()=byWidget.keys
}
