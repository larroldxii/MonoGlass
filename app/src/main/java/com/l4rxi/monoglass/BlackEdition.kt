package com.l4rxi.monoglass

internal object BlackEdition {
    val groups=listOf("Meridian","Playback")
    private fun card(name:String,summary:String,finish:String,group:Int=0,draw:BlackSeries.Panel.()->Unit)=
        StudioLibrary.Design(name,summary,groups[group],true){
            val layers=BlackSeries.Panel().apply(draw).layers.map{
                if(it.wideBox!=null)it else it.copy(wideBox=LayerBox(it.x,it.y,it.width,it.height))
            }
            BlackSeries.finish(Preset(type="Custom",name=name,folder=groups[group],radius=24,wideAt=360,layers=layers),finish)
        }
    private fun watch(name:String,steel:Boolean)=card(name,"Live analog watch · engraved minute track",if(steel)"Rim" else "OLED"){
        add("Shape",6,3,88,72,option=if(steel)"Steel bezel" else "Black bezel")
        wide(3,4,44,92)
        add("Analog clock",14,10,72,60)
        wide(7,12,36,76)
        caption(if(steel)"MERIDIAN" else "NOCTURNE",7,76,86)
        wide(49,21,46,16)
        add("Date",7,91,86,8,13)
        wide(49,38,46,22)
        add("Battery",49,64,46,18,15){it.copy(displayOn="Unfolded",font="Mono")}
    }
    private fun dashboard(name:String,dials:Boolean)=card(name,"Battery, memory and storage · "+if(dials)"three gauges" else "level meters",if(dials)"Rim" else "Matte",1){
        listOf("Battery","RAM used","Storage used").forEachIndexed{i,source->
            val y=5+i*31
            val x=3+i*32
            caption(listOf("POWER","RAM","DISK")[i],if(dials)40 else 4,y+3,if(dials)54 else 38)
            wide(x,76,30,16)
            if(dials){
                add("Ring",5,y,31,28,13,source,"Dial"){it.copy(stroke=3)}
                wide(x,9,30,62)
                add("System info",40,y+17,54,10,12,if(i==0)"Charging status" else source){it.copy(displayOn="Cover")}
            }else{
                add("Text",52,y+3,43,14,15,value=listOf("{battery}%","{ram}%","{storage}%")[i]){it.copy(font="Mono")}
                wide(x,14,30,34)
                add("Progress",6,y+19,88,8){it.copy(meter=listOf("battery","ram","storage")[i],progressStyle="Segments",stroke=6)}
                wide(x+1,50,28,18)
            }
        }
    }
    private fun deck(name:String,tape:Boolean)=card(name,if(tape)"Cassette counter and controls" else "Record sleeve with live progress","Matte",1){
        if(tape)add("Progress",6,5,88,42,option="Tape")
        else add("Album art",6,5,88,42,option="Deck"){it.copy(spin=true,mask="Circle")}
        wide(2,5,40,73)
        add("Text",5,48,31,9,12,value="{elapsed}"){it.copy(font="Mono")}
        wide(3,79,18,14)
        add("Text",64,48,31,9,12,value="{remaining}"){it.copy(font="Mono")}
        wide(23,79,18,14)
        add("Progress",36,48,28,9){it.copy(progressStyle="Dot",stroke=2)}
        wide(46,43,48,10)
        add("Track title",6,58,88,12,19)
        wide(45,5,50,20)
        add("Artist",45,26,50,15,14){it.copy(displayOn="Unfolded")}
        transport()
    }
    val designs=listOf(
        card("Minute marks","Dot matrix desk clock · power rail","OLED"){
            add("Clock",6,12,88,42,96,"Matrix")
            wide(4,12,57,72)
            add("Progress",10,56,80,8){it.copy(meter="battery",stroke=3)}
            wide(66,49,29,9)
            add("Date",7,68,86,19,17)
            wide(63,24,34,22)
            add("Battery",65,61,30,17,14){it.copy(displayOn="Unfolded")}
        },
        card("Counter 24","Mechanical flip panels · stacked to horizontal","Matte"){
            for(i in 0..1){
                add("Shape",16,4+i*47,68,45,option="Flap"){it.copy(radius=16,color="#1B1B1B")}
                wide(4+i*47,9,45,82)
                add("Clock",19,6+i*47,62,41,96,if(i==0)"Hours" else "Minutes")
                wide(7+i*47,11,39,78)
            }
        },
        card("Night shift 24","Seven segments with a recessed display","Rim"){
            add("Shape",4,23,92,51){it.copy(color="#101010",fillEnd="#222222",radius=12)}
            wide(3,6,63,88)
            add("Clock",7,25,86,47,96,"Segments")
            wide(5,10,59,80)
            caption("QUARTZ / 24 H",7,6,86)
            wide(68,25,30,16)
            add("Date",6,77,88,16,15)
            wide(68,50,30,20)
        },
        watch("Brushed steel",true),watch("Nocturne dial",false),
        card("Ledger clock","Precision time and system uptime","OLED"){
            add("Clock",6,8,88,42,79)
            wide(3,9,54,82)
            caption("UPTIME",6,55,88)
            wide(59,22,38,18)
            add("System info",6,70,88,18,17,"Uptime")
            wide(59,45,38,30)
        },
        card("Needle strip","Compact cover art and playback controls","OLED",1){
            add("Album art",5,7,32,48){it.copy(radius=10)}
            wide(3,10,23,80)
            add("Track title",40,9,56,24,18){it.copy(align="Left")}
            wide(29,17,35,30)
            add("Artist",40,34,56,19,14){it.copy(align="Left")}
            wide(29,49,35,26)
            listOf("Previous","Play / pause","Next").forEachIndexed{i,k->
                add(k,5+i*30,59,30,36,22)
                wide(65+i*11,15,11,70)
            }
        },
        card("Signal strip","Minimal player with waveform and time left","Rim",1){
            add("Music bars",6,6,88,26)
            wide(4,13,35,44)
            add("Track title",5,36,90,17,19)
            wide(43,8,54,22)
            add("Text",5,54,90,14,13,value="{elapsed}   /   {remaining}"){it.copy(font="Mono")}
            wide(4,60,35,25)
            transport()
        },
        deck("Side B counter",true),deck("Runout groove",false),
        dashboard("Triple reserve",true),dashboard("Level rack",false)
    )
}
