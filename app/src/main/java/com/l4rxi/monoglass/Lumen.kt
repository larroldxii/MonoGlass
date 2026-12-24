package com.l4rxi.monoglass

import com.l4rxi.monoglass.StudioLibrary.Design

internal object Lumen {
    // The original keys stay stable for favorites, history and existing collections.
    val classics=listOf("Time / mono","Weather station","Now playing","Reserve",
        "Month at a glance","System monitor","Photo frame","Daily dashboard")

    private fun card(index:Int,description:String,wide:Boolean=true,content:()->List<CanvasLayer>):Design{
        val title=classics[index]+" · Lumen"
        return Design(title,description,"Lumen",wide){
            QuickStyles.apply(Preset(type="Custom",name=title,folder="Lumen",wideAt=360,
                layers=content()),"Graphite").copy(radius=26,border=23,borderWidth=1,
                opacity=94,innerShade=32,highlight=26,edgeGlow=7,frost=6)
        }
    }

    // Both sets of bounds use a 100-unit artboard. Keep touch targets with their artwork.
    private fun part(kind:String,x:Int,y:Int,w:Int,h:Int,a:Int,b:Int,u:Int,v:Int,
                     size:Int=16,option:String="",value:String="",align:String="Center")=
        CanvasLayer.create(kind).copy(x=x/100f,y=y/100f,width=w/100f,height=h/100f,
            wideBox=LayerBox(a/100f,b/100f,u/100f,v/100f),size=size,option=option,value=value,align=align)

    val designs=listOf(
        card(0,"Light numerals with a split weekday and date"){
            listOf(
                part("Clock",3,20,94,55,2,10,62,80,94).copy(weight=300),
                part("Date",8,5,84,15,65,28,33,18,18,"Weekday"),
                part("Date",8,76,84,16,65,52,33,20,19,"Month day"))
        },
        card(1,"Current conditions and a six-hour forecast"){
            listOf(
                part("Weather",4,6,53,48,3,8,31,84,58,"Temperature","Forecast"),
                part("Weather",58,7,37,43,35,15,18,68,16,"Condition","Lumen sky"),
                part("Weather",3,58,94,36,54,14,44,72,13,"Hourly","Lumen hours"))
        },
        card(2,"Full-height sleeve, track information and playback"){
            listOf(
                part("Album art",3,4,43,54,2,4,41,92).copy(radius=17),
                part("Track title",49,14,49,19,47,9,50,20,22,align="Left"),
                part("Artist",49,34,49,14,47,30,50,14,14,align="Left"),
                part("Progress",6,60,88,8,47,46,49,9).copy(stroke=3)
            )+listOf("Previous","Play / pause","Next").mapIndexed{i,k->
                part(k,11+i*26,69,26,28,46+i*17,57,17,39,24,value="Lumen")
            }
        },
        card(3,"Segmented battery dial with charging state and temperature",false){
            listOf(
                part("Ring",13,3,74,66,3,5,44,90,26,"Battery","Segments"),
                part("System info",8,70,84,14,50,22,46,24,20,"Charging status"),
                part("System info",10,85,80,11,50,52,46,20,15,"Battery temperature").copy(opacity=73))
        },
        card(4,"Today in the month and your upcoming events",false){
            listOf(
                part("Calendar",4,2,92,61,2,4,46,92,16,"Sunday grid"),
                part("Agenda",6,66,88,31,52,12,45,76,15,"Compact","Timeline").copy(action="Open settings"))
        },
        card(5,"Battery, memory and storage with independent dials"){
            listOf("Battery","RAM used","Storage used").flatMapIndexed{i,metric->
                val x=2+32*i
                listOf(
                    part("Ring",x,15,32,46,x,7,32,65,17,metric,"Halo"),
                    part("Text",x,63,32,16,x,75,32,16,12,value=listOf("POWER","RAM","STORAGE")[i]))
            }
        },
        card(6,"A floating glass mount with a light-catching rim",false){
            listOf(part("Photo",1,1,98,98,1,1,98,98,16,"Floating").copy(radius=16))
        },
        card(7,"Power, battery temperature, memory and network"){
            listOf(
                part("Ring",3,5,49,49,2,7,36,86,20,"Battery","Segments"),
                part("System info",53,4,44,25,40,5,57,27,18,"Battery temperature","Metric"),
                part("System info",53,31,44,25,40,35,57,27,16,"RAM used","Metric"),
                part("Network",4,61,92,32,40,65,57,28,17))
        }
    )
}
