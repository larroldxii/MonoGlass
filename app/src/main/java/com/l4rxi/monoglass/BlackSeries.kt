package com.l4rxi.monoglass

internal object BlackSeries {
    fun finish(p:Preset,name:String):Preset {
        val base=p.copy(glassStyle="Glass",opacity=100,borderWidth=1,border=0,
            highlight=0,innerShade=0,frost=0,edgeGlow=0,glowColor="#FFFFFF",
            gradientStart="#000000",gradientEnd="#000000")
        return when(name){
            "OLED"->base.copy(glassStyle="Solid",borderWidth=0,finish=p.finish.copy(material="Plain",relief="Flat"))
            "Matte"->base.copy(frost=9,border=12)
            "Frost"->base.copy(opacity=69,frost=54,highlight=16,innerShade=18,border=20)
            "Rim"->base.copy(opacity=94,border=26,edgeGlow=24,highlight=6)
            else->p
        }
    }

    internal class Panel {
        val layers=mutableListOf<CanvasLayer>()
        fun add(kind:String,x:Int,y:Int,w:Int,h:Int,size:Int=18,option:String="",value:String="",
                edit:(CanvasLayer)->CanvasLayer={it}){
            val base=CanvasLayer.create(kind)
            layers+=edit(base.copy(x=x/100f,y=y/100f,width=w/100f,height=h/100f,size=size,
                option=option.ifEmpty{base.option},value=value.ifEmpty{base.value})).fitted()
        }
        fun caption(t:String,x:Int,y:Int,w:Int)=add("Text",x,y,w,14,12,value=t){
            it.copy(font="Mono",tracking=8,color="#BBBBBB")
        }
        fun wide(x:Int,y:Int,w:Int,h:Int){
            val i=layers.lastIndex
            layers[i]=layers[i].copy(wideBox=LayerBox(x/100f,y/100f,w/100f,h/100f))
        }
        fun transport(){
            listOf("Previous","Play / pause","Next").forEachIndexed{i,k->
                add(k,5+30*i,71,30,26,24,"Transport")
                wide(43+i*18,57,18,39)
            }
        }
    }

    private fun card(title:String,description:String,style:String,draw:Panel.()->Unit)=
        StudioLibrary.Design(title,description,"Black Series",true){
            val layers=Panel().apply(draw).layers.map{
                if(it.wideBox!=null)it else it.copy(wideBox=LayerBox(it.x,it.y,it.width,it.height))
            }
            finish(Preset(type="Custom",name=title,folder="Gallery",radius=22,wideAt=360,layers=layers),style)
        }

    val designs=listOf(
        card("Split flap","Flip clock · 24 hour with date","Matte"){
            for(i in 0..1){
                val x=5+i*46
                add("Shape",x,10,44,58,option="Flap"){it.copy(color="#171717",radius=14)}
                wide(x,7,44,65)
                add("Clock",x+3,11,38,56,90,if(i==0)"Hours" else "Minutes")
                wide(x+3,8,38,63)
            }
            add("Date",8,74,84,17,17)
            wide(8,75,84,20)
        },
        card("Needle drop","Vinyl record player with tonearm and artist","Rim"){
            add("Album art",16,4,68,41,option="Deck"){it.copy(mask="Circle",spin=true)}
            wide(2,6,40,88)
            add("Track title",6,46,88,12,21){it.copy(weight=700)}
            wide(47,7,46,22)
            add("Artist",7,58,86,7,14,"Record"){it.copy(color="#BBBBBB")}
            wide(47,29,46,16)
            add("Progress",10,66,80,5){it.copy(progressStyle="Dot",stroke=3)}
            wide(47,46,46,10)
            transport()
        },
        card("Tape A","Cassette player · reels follow track progress","Matte"){
            add("Progress",7,6,86,40,option="Tape")
            wide(3,12,38,76)
            add("Track title",6,48,88,12,20){it.copy(weight=700)}
            wide(46,12,48,22)
            add("Artist",7,60,86,10,14,"Record"){it.copy(color="#BBBBBB")}
            wide(46,35,48,17)
            transport()
        },
        card("Pixel desk","Dot matrix clock · live 24 hour digits","OLED"){
            add("Clock",6,17,88,47,108,"Matrix")
            wide(5,9,90,61)
            add("Date",7,66,86,18,17)
            wide(7,71,86,19)
        },
        card("Air report","Temperature and condition · set one location in Properties","Frost"){
            caption("OUTSIDE",8,8,84)
            wide(52,22,42,18)
            add("Weather",5,23,90,49,48,"Temperature","Forecast")
            wide(3,8,48,84)
            add("Date",6,76,88,15,15)
            wide(51,43,44,32)
        },
        card("Charge dial","Precision battery gauge with charging status","Rim"){
            add("Ring",10,5,80,69,26,"Battery","Dial"){it.copy(stroke=5,weight=600)}
            wide(4,6,43,88)
            add("System info",5,76,90,15,15,"Charging status")
            wide(50,26,45,24)
            add("System info",5,91,90,8,17,"Battery temperature"){it.copy(displayOn="Unfolded",color="#BBBBBB")}
            wide(50,51,45,22)
        },
        card("Quartz 24","Retro digital clock · seven segments with battery meter","Matte"){
            caption("QUARTZ",6,12,36)
            wide(6,5,28,15)
            add("Battery",62,12,32,14,13)
            wide(70,5,24,15)
            add("Clock",6,28,88,42,100,"Segments")
            wide(6,21,88,58)
            add("Progress",8,73,84,9){it.copy(progressStyle="Segments",meter="battery",stroke=6)}
            wide(7,82,86,9)
        },
        card("Dot grid","Matrix time with live battery dots","OLED"){
            add("Clock",6,7,88,42,76,"Matrix")
            wide(5,12,53,54)
            add("Battery",5,57,39,26,22){it.copy(font="Mono")}
            wide(6,67,51,22)
            add("Progress",47,51,46,38,option="Dots"){it.copy(meter="battery")}
            wide(63,13,32,74)
        }
    )
}
