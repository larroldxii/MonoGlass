package com.l4rxi.monoglass

// Apply only when a gallery template is created. Saved and pinned instances stay as edited.
internal object GalleryFinish {
    private fun inset(b:LayerBox,margin:Float):LayerBox {
        val span=1f-2*margin
        return LayerBox(margin+b.x*span,margin+b.y*span,b.width*span,b.height*span)
    }

    fun apply(p:Preset,category:String):Preset {
        val margin=when(category){
            "Photo","Photography"->0f
            "Home","Smart Home","Productivity","Fold Exclusive","Hi-Fi","Black Series"->.006f
            "Clock","Calendar","Minimal"->.024f
            else->.014f
        }
        val layers=p.layers.map{l->
            val hero=l.kind in listOf("Photo","Album art","Slideshow") && l.width>=.95f && l.height>=.95f
            val box=inset(LayerBox(l.x,l.y,l.width,l.height),if(hero)0f else margin)
            val placed=l.copy(x=box.x,y=box.y,width=box.width,height=box.height,
                wideBox=l.wideBox?.let{inset(it,if(hero)0f else margin)})
            when(placed.kind){
                "Previous","Play / pause","Next"->placed.copy(option="Transport")
                "Track title"->placed.copy(weight=600,color="#FFFFFF")
                "Artist"->placed.copy(option="Record",weight=400,color="#C8C8C8")
                "Settings shortcut"->placed.copy(value="Pictogram",align="Center")
                "Text"->if(placed.size<=14 && !placed.value.contains('{'))
                    placed.copy(tracking=placed.tracking.coerceIn(3,6),weight=500,color="#CACACA")
                    else placed
                "Date"->placed.copy(color=if(category=="Minimal")"#DDDDDD" else "#CDCDCD")
                "Photo","Album art"->if(!hero && placed.radius>2 && placed.mask=="Rounded")
                    placed.copy(radius=placed.radius.coerceIn(12,18)) else placed
                "Ring"->if(placed.value.isEmpty() && category in listOf("System","Futuristic","System Monitoring"))
                    placed.copy(value="Dial",stroke=4) else placed
                "HA control","Switch","Checklist","Agenda"->placed.copy(weight=500)
                "Weather","Battery","System info"->if(placed.size>=20 && category!="Minimal")placed.copy(weight=600) else placed
                else->placed
            }
        }
        return BlackStyle.display(p.copy(layers=layers))
    }
}
