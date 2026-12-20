package com.l4rxi.monoglass

internal object BlackSeries {
    fun finish(p:Preset,name:String):Preset {
        val base=p.copy(glassStyle="Glass",opacity=100,borderWidth=1,border=0,
            highlight=0,innerShade=0,frost=0,edgeGlow=0,glowColor="#FFFFFF",
            gradientStart="#000000",gradientEnd="#000000")
        return when(name){
            "OLED"->base.copy(glassStyle="Solid",borderWidth=0)
            "Matte"->base.copy(frost=9,border=12)
            "Frost"->base.copy(opacity=69,frost=54,highlight=16,innerShade=18,border=20)
            "Rim"->base.copy(opacity=94,border=26,edgeGlow=24,highlight=6)
            else->p
        }
    }

    private class Panel {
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
        fun plate(x:Int,y:Int,w:Int,h:Int,color:String,round:Boolean=false)=add("Shape",x,y,w,h){
            it.copy(color=color,shapeStyle=if(round)"Circle" else "Rounded",radius=9)
        }
        fun transport(x:Int,w:Int){
            listOf("Previous","Play / pause","Next").forEachIndexed{i,k->add(k,x+i*w,63,w,32,23)}
        }
    }
    private fun card(title:String,description:String,style:String,wide:Boolean=true,draw:Panel.()->Unit)=
        StudioLibrary.Design(title,description,"Black Series",wide){
            finish(Preset(type="Custom",name=title,folder="Gallery",radius=22,layers=Panel().apply(draw).layers),style)
        }

    val designs=listOf(
        card("Split flap","Flip clock · 24 hour with date","Matte"){
            for(i in 0..1){
                val x=4+i*48
                plate(x,7,44,65,"#171717")
                plate(x,7,44,33,"#252525")
                for(edge in listOf(x,x+38))plate(edge,36,6,8,"#000000")
                add("Clock",x+4,8,36,62,74,if(i==0)"Hours" else "Minutes")
            }
            add("Date",8,76,84,18,15)
        },
        card("Needle drop","Vinyl record player with track and artist","Rim"){
            add("Album art",3,7,40,86){it.copy(mask="Circle",spin=true)}
            add("Track title",46,10,50,24,20){it.copy(bold=true)}
            add("Artist",46,34,50,17,14){it.copy(color="#BBBBBB")}
            add("Progress",48,52,46,8){it.copy(progressStyle="Dot",stroke=3)}
            transport(44,18)
        },
        card("Tape A","Cassette player with twin reels and playback progress","Matte"){
            plate(6,6,88,53,"#272727")
            add("Track title",11,8,78,17,16){it.copy(font="Mono")}
            plate(11,26,78,29,"#050505")
            for(x in listOf(13,69)){
                plate(x,28,18,25,"#404040",true)
                plate(x+3,32,12,17,"#080808",true)
                plate(x+6,37,6,7,"#404040",true)
            }
            add("Progress",33,35,34,11){it.copy(progressStyle="Segments",stroke=7)}
            transport(14,24)
        },
        card("Pixel desk","Dot matrix clock · live 24 hour digits","OLED"){
            add("Clock",5,7,90,64,92,"Matrix")
            add("Date",7,72,86,20,16)
        },
        card("Air report","Minimal weather card · set location in Properties","Frost",false){
            caption("OUTSIDE",8,10,84)
            add("Weather",5,26,90,49,40,"Temperature")
            add("Date",6,76,88,15,13)
        },
        card("Charge dial","Circular battery gauge with charging status","Rim",false){
            add("Ring",12,5,76,70,23,"Battery"){it.copy(stroke=8)}
            add("System info",5,77,90,16,14,"Charging status")
        },
        card("Quartz 24","Retro digital clock · seven segments with battery meter","Matte"){
            caption("QUARTZ",5,6,32)
            add("Battery",69,6,26,14,13)
            add("Clock",6,21,88,58,86,"Segments")
            add("Progress",7,82,86,9){it.copy(progressStyle="Segments",meter="battery",stroke=6)}
        },
        card("Dot grid","Minimal dotted system panel · time and power","OLED"){
            add("Clock",4,8,55,58,56,"Matrix")
            add("Battery",6,68,51,22,19){it.copy(font="Mono")}
            for(row in 0..4)for(col in 0..3){
                plate(63+col*8,12+row*16,6,12,if(row+col<4)"#404040" else "#171717",true)
            }
        }
    )
}
