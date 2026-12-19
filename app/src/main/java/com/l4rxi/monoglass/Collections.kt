package com.l4rxi.monoglass

import com.l4rxi.monoglass.StudioLibrary.Design

internal object CollectionsGallery {
    private fun item(kind:String,x:Int,y:Int,w:Int,h:Int,size:Int=16,text:String="",option:String="",align:String="Left"):CanvasLayer {
        val l=CanvasLayer.create(kind)
        return l.copy(x=x/100f,y=y/100f,width=w/100f,height=h/100f,size=size,
            value=text.ifBlank{l.value},option=option.ifBlank{l.option},align=align,
            weight=if(size>=22)600 else 400, label=text.substringBefore('\n').ifBlank{kind}.take(50)).fitted()
    }
    private fun caption(value:String,x:Int=6,y:Int=6,w:Int=88)=item("Text",x,y,w,14,11,value).copy(font="Mono",opacity=76)
    private fun ring(x:Int,source:String)=item("Ring",x,25,27,49,13,option=source)
    private fun controls(x:Int,y:Int,w:Int,h:Int)=listOf("Previous","Play / pause","Next").mapIndexed{i,k->
        item(k,x+i*w/3,y,w/3,h,18,align="Center")
    }
    private fun panel(x:Int,y:Int,w:Int,h:Int)=item("Shape",x,y,w,h).copy(color="#363B48",fillEnd="#191C25",fillAngle=115,opacity=72,radius=18)
    private fun card(series:String,name:String,description:String,wide:Boolean=true,rule:String="Off",
                     layers:()->List<CanvasLayer>)=Design(name,description,series,wide){
        val frost=series=="Mist"
        val ember=series=="Ember"
        val fold=name in listOf("Command deck","Day book","Work bench")
        Preset(name=name,type="Custom",wideAt=if(fold)360 else 0,folder=series,radius=if(ember)16 else 26,
            glassStyle="Gradient",gradientStart=if(ember)"#392421" else if(frost)"#253341" else "#1A1B20",
            gradientEnd="#08090D",gradientAngle=125,opacity=if(frost)76 else 94,
            border=if(frost)32 else 14,highlight=if(frost)35 else 12,frost=if(frost)24 else 0,
            glowColor=if(ember)"#FFAC76" else "#ABDAFA",edgeGlow=if(ember)22 else 6,
            canvasWidth=if(wide)440 else 260,canvasHeight=if(wide)200 else 260,
            smart=SmartRule(mode=rule),layers=layers().map{l->
                if(l.kind=="Shape")l else l.copy(color=if(ember)"#FFD4B1" else if(frost)"#D1E9FF" else "#F5F5F8")
            }.map{l->
                if(!fold)l else {
                    val right=l.x>=.45f
                    val cut=if(name=="Day book").48f else .45f
                    val width=if(right)1f-cut else cut
                    l.copy(wideBox=LayerBox(l.x,l.y,l.width,l.height),
                        x=(l.x-(if(right)cut else 0f))/width,
                        y=(if(right).5f else 0f)+l.y*.5f,width=l.width/width,height=l.height*.5f).fitted()
                }
            })
    }
    val items=listOf(
        card("Carbon","Night shift","Music · art, transport and progress",rule="Album artwork"){
            listOf(item("Album art",4,9,36,82).copy(radius=14),item("Track title",45,9,51,19,19),
                item("Artist",45,28,50,15,13).copy(opacity=75),item("Progress",45,46,50,9).copy(stroke=3))+controls(43,59,54,33)
        },
        card("Carbon","Index","Digital clock · date and power"){
            listOf(item("Date",6,8,60,20,14),item("Battery",67,8,27,20,14,align="Right"),item("Clock",5,30,90,62,50,align="Center"))
        },
        card("Carbon","Dial","Analog clock · daily essentials",false){
            listOf(item("Analog clock",16,4,68,68),item("Date",6,75,88,18,16,align="Center"))
        },
        card("Carbon","Vitals","System · power, memory and storage",rule="Battery colors"){
            listOf(caption("DEVICE   /   LIVE"),ring(5,"Battery"),ring(36,"RAM used"),ring(67,"Storage used"))+
                listOf("POWER","RAM","DISK").mapIndexed{i,k->caption(k,10+i*31,76,24)}
        },
        card("Carbon","Today in focus","Planner · editable checklist and date",false){
            listOf(item("Date",7,5,86,17,20),item("Checklist",5,25,90,70,16,"[ ] Set priorities\n[ ] Focus block\n[ ] Review notes"))
        },
        card("Carbon","Command deck","Fold wide · clock, music and shortcuts"){
            listOf(panel(3,6,41,88),item("Clock",6,17,35,34,27,align="Center"),item("Date",6,54,35,23,13,align="Center"),
                item("Track title",48,8,47,20),item("Settings shortcut",48,68,22,23,12,option="Wi-Fi"),
                item("Settings shortcut",71,68,25,23,12,option="Bluetooth"))+controls(46,30,51,34)
        },
        card("Mist","Forecast","Weather · temperature, wind and humidity"){
            listOf(item("Weather",6,9,40,52,32,option="Temperature"),item("Weather",6,61,40,28,16,option="Condition"),
                caption("WIND",52,11,38),item("Weather",52,25,44,22,17,option="Wind"),caption("HUMIDITY",52,52,40),item("Weather",52,66,44,23,17,option="Humidity"))
        },
        card("Mist","Rain check","Weather · rain chance and feels-like",false){
            listOf(caption("RAIN CHANCE"),item("Weather",6,21,88,36,38,option="Rain chance"),caption("FEELS LIKE",6,59),item("Weather",6,72,88,22,23,option="Feels like"))
        },
        card("Mist","First light","Digital clock · automatic day and night",rule="Day and night"){
            listOf(item("Clock",5,14,54,68,36),item("Date",60,19,36,25,13),item("Weather",60,47,36,31,20,option="Temperature"))
        },
        card("Mist","Listening room","Music · square album player",false,rule="Album artwork"){
            listOf(item("Album art",23,4,54,54).copy(radius=16),item("Track title",6,59,88,14,16,align="Center"),
                item("Progress",10,73,80,6).copy(stroke=3))+controls(11,79,78,20)
        },
        card("Mist","Day book","Fold wide · calendar and agenda"){
            listOf(item("Calendar",3,6,43,88,12),caption("UP NEXT",50,7,44),item("Agenda",50,23,46,69,13))
        },
        card("Mist","Signal","System · network and uptime",rule="Wallpaper"){
            listOf(caption("NETWORK"),item("Network",6,20,88,25,18),caption("UPTIME",6,51),item("System info",6,67,88,23,18,option="Uptime"))
        },
        card("Ember","Side A","Music · vinyl artwork and playback"){
            listOf(item("Album art",4,9,37,82).copy(mask="Circle",spin=true),item("Track title",46,8,49,23,18),
                item("Music bars",46,34,48,20))+controls(44,58,51,36)
        },
        card("Ember","Reserve","Battery · charge and temperature",rule="Battery colors"){
            listOf(item("Ring",4,9,37,82,21,option="Battery"),caption("POWER",47,11,46),
                item("System info",47,29,48,24,17,option="Charging status"),item("System info",47,57,48,25,17,option="Battery temperature"))
        },
        card("Ember","Rituals","Planner · independent habit switches",false){
            listOf(caption("DAILY RITUALS"))+listOf("Water","Walk","Read").mapIndexed{i,k->item("Switch",7,22+24*i,86,21,15).copy(label=k)}
        },
        card("Ember","Desk clock","Analog clock · digital time and date"){
            listOf(item("Analog clock",4,9,37,82),item("Clock",45,18,51,39,29),item("Date",45,59,51,21,14))
        },
        card("Ember","Outlook","Weather · daily range and conditions"){
            listOf(caption("TODAY"),item("Weather",6,22,88,39,25,option="Today high / low"),item("Weather",6,62,88,28,17,option="Condition"))
        },
        card("Ember","Work bench","Fold wide · tasks, date and focus switch"){
            listOf(item("Date",5,9,37,22,14),item("Clock",5,33,38,27,24),item("Switch",5,65,37,24,14).copy(label="Focus"),
                item("Checklist",46,7,51,86,14,"[ ] Plan\n[ ] Build\n[ ] Test"))
        }
    )
}
