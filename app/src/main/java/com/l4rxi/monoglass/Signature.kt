package com.l4rxi.monoglass

/** Independent templates, so earlier gallery designs and existing widget instances stay intact. */
internal object Signature {
    private fun layer(kind:String,x:Float,y:Float,w:Float,h:Float,size:Int=16,
                      wide:LayerBox?=null,only:String="Both") =
        CanvasLayer.create(kind).copy(x=x,y=y,width=w,height=h,size=size,wideBox=wide,displayOn=only)

    private fun card(title:String,description:String,wide:Boolean=false,build:()->List<CanvasLayer>) =
        StudioLibrary.Design(title,description,"Signature",wide){
            val base=Preset(type="Custom",name=title,folder="Signature",radius=26,wideAt=360,layers=build())
            QuickStyles.apply(base,"Smoke").copy(border=27,highlight=32,innerShade=22,edgeGlow=8,opacity=86)
        }

    private fun scene(only:String="Both") =
        layer("Shape",0f,0f,1f,1f,only=only).copy(option="Moonrise",opacity=74)

    private fun player(vinyl:Boolean)=buildList {
        if(vinyl) {
            add(layer("Album art",.05f,.06f,.44f,.5f,wide=LayerBox(.04f,.1f,.38f,.8f))
                .copy(mask="Circle",spin=true,option="Groove"))
        } else add(layer("Album art",0f,0f,1f,1f).copy(radius=26,opacity=43,option="Sleeve"))
        val x=if(vinyl).52f else .075f
        val w=if(vinyl).43f else .85f
        fun line(kind:String,y:Float,h:Float,size:Int)=layer(kind,x,y,w,h,size,
            LayerBox(if(vinyl).46f else .075f,y,if(vinyl).49f else .85f,h)).copy(align="Left",shadow=2)
        add(line("Text",.075f,.09f,11).copy(value="NOW PLAYING",tracking=9))
        add(line("Track title",.17f,.155f,21))
        add(line("Artist",.325f,.105f,14).copy(opacity=85))
        add(line("Text",.44f,.09f,12).copy(value="{elapsed}   /   {remaining}"))
        add(layer("Music bars",.07f,.565f,.86f,.125f,wide=LayerBox(if(vinyl).46f else .075f,.56f,if(vinyl).47f else .85f,.12f))
            .copy(option="Mirror"))
        listOf("Previous","Play / pause","Next").forEachIndexed { i,kind ->
            add(layer(kind,.14f+i*.24f,.723f,.24f,.23f,22,
                LayerBox(if(vinyl).45f+i*.165f else .17f+i*.22f,.705f,if(vinyl).165f else .22f,.25f)))
        }
    }

    val designs=listOf(
        card("Time / summit","Moonrise clock with temperature and next alarm"){
            listOf(scene(),
                layer("Date",.1f,.1f,.8f,.14f,15),
                layer("Clock",.05f,.23f,.90f,.46f,91).copy(weight=300),
                layer("Weather",.05f,.76f,.36f,.16f,17).copy(align="Left"),
                layer("System info",.42f,.76f,.52f,.16f,14).copy(option="Next alarm",align="Right"))
        },
        card("Orbit / index","Live hands and a sixty-mark precision dial"){
            listOf(layer("Analog clock",.025f,.025f,.95f,.95f).copy(option="Index"))
        },
        card("Weather / hourly","Six-hour temperature curve and condition icons"){
            listOf(layer("Weather",.07f,.065f,.44f,.29f,46).copy(align="Left"),
                layer("Weather",.52f,.08f,.41f,.125f,16).copy(option="Condition",align="Center",value="Condition icon"),
                layer("Weather",.52f,.21f,.41f,.12f,13).copy(option="Today high / low",align="Right",opacity=79),
                layer("Weather",.045f,.37f,.91f,.56f).copy(option="Hourly",value="Curve"))
        },
        card("Turntable / groove","Grooved vinyl, waveform and playback controls"){player(true)},
        card("Sleeve / full bleed","Edge-to-edge album art and waveform"){player(false)},
        card("Month / paper","Monday-first month grid with a highlighted today"){
            listOf(layer("Calendar",.055f,.06f,.89f,.88f).copy(option="Paper"))
        },
        card("Power rings","Phone charge and selected Bluetooth accessory"){
            listOf(layer("Ring",.12f,.035f,.76f,.68f,48,LayerBox(.035f,.055f,.44f,.89f))
                    .copy(value="Precision",option="Battery",weight=300),
                layer("System info",.06f,.73f,.88f,.10f,14,LayerBox(.5f,.22f,.45f,.16f)).copy(option="Charging status"),
                layer("Text",.06f,.85f,.32f,.10f,12,LayerBox(.5f,.47f,.45f,.11f)).copy(value="Bluetooth",opacity=78),
                layer("System info",.39f,.85f,.55f,.1f,13,LayerBox(.5f,.6f,.45f,.16f)).copy(option="Bluetooth battery"))
        },
        card("Day view","Clock on cover, agenda and local weather when unfolded",true){
            listOf(scene("Cover"),
                layer("Date",.08f,.12f,.84f,.14f,15,LayerBox(.018f,.18f,.345f,.13f)),
                layer("Clock",.035f,.26f,.93f,.45f,82,LayerBox(.014f,.31f,.35f,.36f)).copy(weight=300),
                layer("System info",.08f,.74f,.84f,.13f,15,LayerBox(.025f,.69f,.33f,.12f)).copy(option="Next alarm"),
                layer("Text",.395f,.15f,.32f,.14f,12,only="Unfolded").copy(value="UP NEXT",align="Left",tracking=8),
                layer("Agenda",.395f,.31f,.345f,.53f,14,only="Unfolded").copy(option="Compact",value="Timeline"),
                layer("Weather",.75f,.24f,.22f,.32f,28,only="Unfolded"),
                layer("Weather",.75f,.56f,.22f,.2f,14,only="Unfolded").copy(option="Condition"))
        }
    )
}
