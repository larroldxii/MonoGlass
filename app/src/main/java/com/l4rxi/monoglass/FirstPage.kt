package com.l4rxi.monoglass

/** Layouts for the original templates that open the gallery. Titles stay stable for favorites and history. */
internal object FirstPage {
    private fun sheet(name:String,draw:Nocturne.Sheet.()->Unit)=Nocturne.sheet(name,"Gallery",draw)
    private val transport=listOf("Previous","Play / pause","Next")

    fun time()=sheet("Time / mono"){
        put("Clock",listOf(4,12,92,50),listOf(3,12,60,76),100,align="Center",weight=300)
        put("Date",listOf(6,66,88,14),listOf(64,29,32,20),21,"Weekday",align="Center",weight=500)
        put("Date",listOf(6,80,88,12),listOf(64,50,32,17),17,"Month day",align="Center",opacity=66)
    }

    fun orbit()=sheet("Orbit"){
        put("Analog clock",listOf(13,4,74,74),listOf(4,7,42,86),option="Index")
        put("Battery",listOf(8,81,22,13),listOf(54,24,42,36),14,weight=500){it.copy(displayOn="Cover")}
        put("Progress",listOf(32,84,60,7),listOf(55,66,37,6)){it.copy(meter="battery",stroke=4)}
        put("Battery",listOf(8,81,22,13),listOf(54,22,42,38),62,weight=300){it.copy(displayOn="Unfolded")}
    }

    fun playing()=sheet("Now playing"){
        put("Album art",listOf(7,6,42,42),listOf(3,7,40,86),align="Center"){it.copy(radius=16)}
        put("Text",listOf(56,8,37,10),listOf(74,82,22,10),13,value="{remaining}",align="Right",opacity=66){it.copy(displayOn="Cover")}
        put("Track title",listOf(7,51,86,13),listOf(48,10,48,18),21,weight=600)
        put("Artist",listOf(7,63,86,10),listOf(48,28,48,13),15,"Record",opacity=72)
        put("Progress",listOf(8,73,84,5),listOf(48,45,47,6)){it.copy(stroke=3)}
        transport.forEachIndexed{i,kind->
            put(kind,listOf(10+i*27,79,26,18),listOf(47+i*17,58,16,34),option="Transport",align="Center")
        }
    }

    fun system()=sheet("System monitor"){
        listOf("Battery" to "Battery","RAM used" to "Memory","Storage used" to "Storage").forEachIndexed{i,(source,name)->
            val y=4+i*31
            val x=3+i*32
            put("Ring",listOf(6,y,31,30),listOf(x,8,30,66),17,source,"Gauge","Center")
            put("Text",listOf(40,y,53,30),listOf(x,77,30,14),17,value=name,align="Center",weight=500,opacity=82)
        }
    }

    fun month()=sheet("Month at a glance"){
        put("Calendar",listOf(5,4,90,91),listOf(4,5,92,90),option="Sunday grid")
    }

    fun countdown()=sheet("Until then"){
        val today=java.time.LocalDate.now()
        put("Countdown",listOf(4,4,92,92),listOf(4,5,92,90),36,"Deadline",today.plusDays(7).toString(),"Center"){
            it.copy(countdownStart=today.toString())
        }
    }

    // The sun path sits below the readings on square cards and to their right on wide ones.
    fun weather()=sheet("Weather station"){
        put("Weather",listOf(5,6,60,30),listOf(4,8,40,46),66,"Temperature","Daylight","Center",300)
        put("Weather",listOf(66,7,28,30),listOf(9,55,30,36),16,"Condition","Sky","Center")
        put("Weather",listOf(8,40,40,13),listOf(47,10,23,18),15,"Humidity",opacity=76)
        put("Weather",listOf(52,40,40,13),listOf(71,10,23,18),15,"Wind",align="Right",opacity=76)
    }

    fun photo()=sheet("Photo frame"){
        put("Photo",listOf(0,0,100,100),listOf(0,0,100,100),20,"Print",java.time.LocalDate.now().toString(),"Center")
    }

    fun vinyl()=sheet("Vinyl player"){
        put("Album art",listOf(5,5,50,50),listOf(3,7,40,86),option="Tonearm",align="Center"){it.copy(mask="Circle",spin=true)}
        put("Track title",listOf(58,13,38,16),listOf(47,10,49,18),20,weight=600)
        put("Artist",listOf(58,29,38,12),listOf(47,28,49,13),14,"Record",opacity=72)
        put("Music bars",listOf(8,58,84,14),listOf(47,43,48,15),option="Mirror",value="Position")
        transport.forEachIndexed{i,kind->
            put(kind,listOf(10+i*27,75,26,20),listOf(46+i*17,61,16,32),option="Transport",align="Center")
        }
    }

    fun dashboard()=sheet("Daily dashboard"){
        put("Battery",listOf(6,5,60,30),listOf(4,20,40,44),70,weight=300)
        put("Progress",listOf(8,37,84,5),listOf(5,68,34,6)){it.copy(meter="battery",stroke=4)}
        listOf("Temp" to "Battery temperature","Memory" to "RAM used").forEachIndexed{i,(name,source)->
            val y=47+i*16
            val wide=16+i*24
            put("Text",listOf(8,y,44,14),listOf(50,wide,20,20),13,value=name,opacity=66)
            put("System info",listOf(42,y,50,14),listOf(68,wide,27,20),15,source,align="Right",weight=500)
        }
        put("Network",listOf(8,80,84,13),listOf(50,64,45,20),14,opacity=82)
    }

    fun agenda()=sheet("Upcoming agenda"){
        put("Text",listOf(8,7,84,16),listOf(5,64,30,14),20,value="Up next",weight=600){it.copy(displayOn="Cover")}
        put("Date",listOf(8,7,84,16),listOf(4,9,28,53),100,"Day",weight=300){it.copy(displayOn="Unfolded")}
        put("Date",listOf(8,7,84,16),listOf(5,65,28,14),18,"Weekday",weight=500){it.copy(displayOn="Unfolded")}
        put("Date",listOf(8,7,84,16),listOf(5,78,28,12),15,"Month",opacity=62){it.copy(displayOn="Unfolded")}
        put("Agenda",listOf(8,28,86,66),listOf(37,11,59,78),15,"Calendar","Timeline")
    }

    fun checklist()=sheet("Today's checklist"){
        put("Text",listOf(8,7,50,16),listOf(5,14,30,18),21,value="To do",weight=600)
        put("Date",listOf(56,7,36,16),listOf(5,32,30,14),15,"Month day",align="Right",opacity=62){it.copy(displayOn="Cover")}
        put("Date",listOf(56,7,36,16),listOf(5,32,30,14),15,"Month day",opacity=62){it.copy(displayOn="Unfolded")}
        put("Checklist",listOf(7,28,86,66),listOf(39,11,57,78),18,value="[ ] First task\n[ ] Second task\n[ ] Third task",weight=500)
    }

    fun world()=sheet("Across the world"){
        val cities=listOf("America/Chicago","Europe/London","Asia/Tokyo")
        cities.indices.forEach{i->
            put("Shape",listOf(5,5+i*31,48,28),listOf(3+i*32,9,30,38),option="Zone label",value=i.toString())
        }
        cities.forEachIndexed{i,zone->
            put("World clock",listOf(53,5+i*31,42,28),listOf(3+i*32,49,30,40),38,zone,align="Center",weight=300)
        }
    }

    fun film()=sheet("Photo mosaic"){
        put("Photo collage",listOf(2,3,96,94),listOf(1,3,98,94),option="Filmstrip")
    }

    fun usage()=sheet("Usage today"){
        put("Text",listOf(8,8,84,14),listOf(5,12,60,16),17,value="Screen time",weight=500)
        put("Text",listOf(8,21,84,11),listOf(5,27,60,13),14,value="Today",opacity=62)
        // Leave room for a two-digit hour.
        put("Screen time",listOf(7,48,86,44),listOf(4,42,92,50),36,weight=400){it.copy(displayOn="Cover")}
        put("Screen time",listOf(7,48,86,44),listOf(4,42,92,50),64,weight=300){it.copy(displayOn="Unfolded")}
    }

    fun controls()=sheet("Quick controls"){
        listOf("Wi-Fi","Bluetooth","Display").forEachIndexed{i,name->
            put("Settings shortcut",listOf(2+i*32,26,32,48),listOf(3+i*32,16,30,68),14,name,"Pictogram","Center"){
                it.copy(label=name)
            }
        }
    }

    fun room()=sheet("Room dashboard"){
        listOf("Lights" to "Brightness","Scene" to "Activate scene","Temperature" to "Temperature","Humidity" to "Humidity")
            .forEachIndexed{i,(name,option)->
                put("HA control",listOf(5+i%2*46,5+i/2*46,44,44),listOf(3+i*24,8,22,84),15,option,align="Center",weight=500){
                    it.copy(value="",label=name,shapeStyle="Room tile")
                }
            }
    }
}
