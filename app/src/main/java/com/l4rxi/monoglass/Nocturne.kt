package com.l4rxi.monoglass

import com.l4rxi.monoglass.StudioLibrary.Design

/** One subject per card, a shared left edge and quiet supporting text. */
internal object Nocturne {
    const val group="Nocturne"

    class Sheet {
        val layers=mutableListOf<CanvasLayer>()
        /** Boxes are x, y, width and height in percent: square first, then wide. */
        fun put(kind:String,cover:List<Int>,wide:List<Int>,size:Int=14,option:String="",value:String="",
                align:String="Left",weight:Int=400,opacity:Int=100,edit:(CanvasLayer)->CanvasLayer={it}){
            fun box(v:List<Int>)=LayerBox(v[0]/100f,v[1]/100f,v[2]/100f,v[3]/100f)
            val base=CanvasLayer.create(kind)
            val a=box(cover)
            layers+=edit(base.copy(x=a.x,y=a.y,width=a.width,height=a.height,wideBox=box(wide),size=size,
                option=option.ifEmpty{base.option},value=value.ifEmpty{base.value},
                label=if(kind=="Text")value.take(80) else base.label,align=align,weight=weight,opacity=opacity))
        }
        fun meter(source:String,cover:List<Int>,wide:List<Int>)=put("Progress",cover,wide){it.copy(meter=source,stroke=3)}
    }

    fun sheet(name:String,folder:String,draw:Sheet.()->Unit)=
        QuickStyles.apply(Preset(type="Custom",name=name,folder=folder,wideAt=360,radius=28,
            layers=Sheet().apply(draw).layers,layout=LayoutStyle(adaptive=true)),NocturneArt.surface)

    private fun card(name:String,description:String,wide:Boolean=true,draw:Sheet.()->Unit)=
        Design(name,description,group,wide){ sheet(name,group,draw) }

    val designs=listOf(
        card("Nocturne time","Light numerals, the date and a fine charge line"){
            put("Clock",listOf(4,25,92,48),listOf(4,14,56,72),100,align="Center",weight=300)
            put("Date",listOf(8,9,48,13),listOf(66,22,30,17),20,"Weekday",weight=500)
            put("Date",listOf(56,9,36,13),listOf(66,39,30,14),16,"Month day",align="Right",opacity=62){it.copy(displayOn="Cover")}
            put("Date",listOf(56,9,36,13),listOf(66,39,30,14),16,"Month day",opacity=62){it.copy(displayOn="Unfolded")}
            meter("battery",listOf(9,82,59,6),listOf(67,63,27,6))
            put("Battery",listOf(70,79,22,12),listOf(66,70,28,12),13,align="Right",opacity=80){it.copy(displayOn="Cover")}
            put("Battery",listOf(70,79,22,12),listOf(66,70,28,12),13,opacity=80){it.copy(displayOn="Unfolded")}
        },
        card("Nocturne player","Edge to edge artwork that melts into the glass"){
            put("Album art",listOf(0,0,100,100),listOf(0,0,52,100),option="Bleed")
            put("Track title",listOf(7,43,86,14),listOf(54,12,41,18),21,weight=600)
            put("Artist",listOf(7,56,86,10),listOf(54,30,41,12),14,"Record",opacity=72)
            put("Progress",listOf(8,67,84,6),listOf(54,47,41,6)){it.copy(stroke=3)}
            put("Text",listOf(8,71,20,8),listOf(54,54,18,10),11,value="{elapsed}",opacity=66){it.copy(displayOn="Unfolded")}
            put("Text",listOf(70,71,20,8),listOf(77,54,18,10),11,value="{remaining}",align="Right",opacity=66){it.copy(displayOn="Unfolded")}
            put("Previous",listOf(8,76,26,18),listOf(53,68,13,24),option="Transport",align="Center")
            put("Play / pause",listOf(37,75,26,20),listOf(68,65,13,30),value="Lumen",align="Center")
            put("Next",listOf(66,76,26,18),listOf(83,68,13,24),option="Transport",align="Center")
        },
        card("Nocturne weather","Temperature first, then the next six hours"){
            put("Weather",listOf(6,5,62,33),listOf(4,9,31,40),64,"Temperature",weight=300)
            put("Weather",listOf(70,9,24,24),listOf(38,16,10,26),option="Condition",value="Lumen sky",align="Center")
            put("Weather",listOf(7,39,86,12),listOf(5,54,42,14),17,"Condition",weight=500)
            put("Weather",listOf(7,50,86,10),listOf(5,69,42,12),14,"Today high / low",opacity=62)
            put("Weather",listOf(4,66,92,28),listOf(52,10,44,80),option="Hourly",value="Nocturne hours",align="Center")
        },
        card("Nocturne power","The whole card fills with your charge"){
            put("Progress",listOf(0,0,100,100),listOf(0,0,100,100),option="Fill"){it.copy(meter="battery")}
            put("System info",listOf(8,8,84,13),listOf(5,11,55,14),16,"Charging status",weight=500)
            put("Battery",listOf(6,49,88,44),listOf(4,40,60,54),100,weight=200)
            put("System info",listOf(8,20,84,11),listOf(5,25,55,12),14,"Battery temperature",opacity=68)
        },
        card("Nocturne vitals","Battery, memory and storage on one scale"){
            listOf("Battery" to "battery","Memory" to "ram","Storage" to "storage").forEachIndexed{i,(name,source)->
                val y=10+i*29
                val x=5+i*32
                put("Text",listOf(8,y,48,13),listOf(x,18,26,13),15,value=name,opacity=66)
                put("Text",listOf(56,y,36,13),listOf(x,32,26,34),46,value="{$source}%",align="Right",weight=300){it.copy(displayOn="Cover",weight=600)}
                put("Text",listOf(56,y,36,13),listOf(x,32,26,34),46,value="{$source}%",weight=300){it.copy(displayOn="Unfolded")}
                meter(source,listOf(9,y+14,82,6),listOf(x,73,26,6))
            }
        },
        card("Nocturne month","A large date beside the days ahead",false){
            put("Date",listOf(7,6,40,31),listOf(4,9,38,53),100,"Day",weight=300)
            put("Date",listOf(46,10,46,13),listOf(5,65,36,14),18,"Weekday",align="Right",weight=500){it.copy(displayOn="Cover")}
            put("Date",listOf(46,22,46,11),listOf(5,78,36,12),15,"Month",align="Right",opacity=62){it.copy(displayOn="Cover")}
            put("Date",listOf(46,10,46,13),listOf(5,65,36,14),18,"Weekday",weight=500){it.copy(displayOn="Unfolded")}
            put("Date",listOf(46,22,46,11),listOf(5,78,36,12),15,"Month",opacity=62){it.copy(displayOn="Unfolded")}
            put("Calendar",listOf(4,41,92,55),listOf(46,8,50,84),option="Dates")
        },
        card("Nocturne agenda","Your next event with the rest of the day beside it",false){
            put("Date",listOf(8,8,50,14),listOf(5,12,24,13),19,"Weekday",weight=600)
            put("Date",listOf(56,8,36,14),listOf(27,12,16,13),15,"Month day",align="Right",opacity=62)
            put("Agenda",listOf(8,30,84,40),listOf(5,44,38,44),22,"Next countdown",weight=500){it.copy(displayOn="Unfolded")}
            put("Agenda",listOf(8,29,86,62),listOf(50,12,46,76),17,value="Timeline")
        },
        card("Nocturne hands","A full-size analog face with the date and charge",false){
            put("Analog clock",listOf(6,6,88,88),listOf(4,7,42,86),option="Index")
            val space=listOf(8,40,40,14)
            put("Date",space,listOf(55,24,40,17),23,"Weekday",weight=500){it.copy(displayOn="Unfolded")}
            put("Date",space,listOf(55,41,40,14),16,"Month day",opacity=62){it.copy(displayOn="Unfolded")}
            put("Progress",space,listOf(55,63,29,6)){it.copy(meter="battery",stroke=3,displayOn="Unfolded")}
            put("Battery",space,listOf(85,60,11,12),13,align="Right",opacity=80){it.copy(displayOn="Unfolded")}
        }
    )
}
