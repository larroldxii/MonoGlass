package com.l4rxi.monoglass

// Apply only when a gallery template is created. Saved and pinned instances stay as edited.
internal object GalleryFinish {
    private fun inset(b:LayerBox,margin:Float):LayerBox {
        val span=1f-2*margin
        return LayerBox(margin+b.x*span,margin+b.y*span,b.width*span,b.height*span)
    }

    // Give the original single-layout cards independent positions at launcher widths.
    private fun responsive(p:Preset):Preset {
        if(p.wideAt>0)return p
        return p.copy(wideAt=360,layers=p.layers.mapIndexed{i,l->
            val original=LayerBox(l.x,l.y,l.width,l.height)
            var wide=original
            val cover=when(p.name){
                "Now playing"->{
                    wide=when(i){
                        0->LayerBox(.025f,.07f,.39f,.86f)
                        1->LayerBox(.455f,.085f,.5f,.20f)
                        2->LayerBox(.455f,.29f,.5f,.13f)
                        3->LayerBox(.455f,.46f,.5f,.09f)
                        else->LayerBox(.45f+(i-4)*.17f,.60f,.17f,.33f)
                    }
                    when(i){
                        0->LayerBox(.235f,.02f,.53f,.46f)
                        1->LayerBox(.06f,.50f,.88f,.112f)
                        2->LayerBox(.06f,.62f,.88f,.083f)
                        3->LayerBox(.09f,.72f,.82f,.052f)
                        else->LayerBox(.095f+(i-4)*.27f,.78f,.27f,.19f)
                    }
                }
                "Room dashboard"->{
                    wide=LayerBox(.025f+.24f*i,.10f,.23f,.80f)
                    original
                }
                "Glass reflections"->when(i){
                    0->LayerBox(.06f,.12f,.88f,.48f)
                    1->LayerBox(.06f,.63f,.55f,.21f)
                    else->LayerBox(.64f,.63f,.30f,.21f)
                }
                "Orbit"->{
                    wide=if(i==0)LayerBox(.08f,.07f,.42f,.86f) else LayerBox(.54f,.25f,.36f,.50f)
                    original
                }
                "Photo frame"->LayerBox(0f,0f,1f,1f).also{wide=it}
                else->original
            }
            l.copy(x=cover.x,y=cover.y,width=cover.width,height=cover.height,wideBox=wide,
                align=if(p.name=="Now playing")"Center" else l.align)
        })
    }

    private fun surface(p:Preset,category:String):Preset = when(category){
        "OLED","Pure Black","Type grid","Stealth"->BlackSeries.finish(p,"OLED")
        "Frost","Glass Noir","Liquid Glass","Mist"->p.copy(
            borderWidth=1,border=14,highlight=19,innerShade=22,edgeGlow=5,
            frost=p.frost.coerceIn(6,18),opacity=p.opacity.coerceIn(72,88),radius=p.radius.coerceIn(22,32))
        "Industrial","Mechanical","Blueprint"->p.copy(radius=12,borderWidth=1,border=21,highlight=10,edgeGlow=0)
        "Minimal","Minimalist","Ma"->p.copy(borderWidth=0,edgeGlow=0,highlight=0,frost=0)
        "Plexamp"->p.copy(radius=18,borderWidth=1,border=18,highlight=11,innerShade=20)
        "Spotify"->p.copy(radius=32,borderWidth=0)
        "Dashboard","System Monitoring","Fold desk","Galaxy Fold"->p.copy(borderWidth=0,edgeGlow=0,radius=22)
        else->p.copy(borderWidth=p.borderWidth.coerceAtMost(1),edgeGlow=p.edgeGlow.coerceAtMost(18))
    }

    fun apply(source:Preset,category:String):Preset {
        // Nocturne layouts are composed as finished sheets with their own type scale.
        if(category==Nocturne.group)return BlackStyle.display(source)
        val base=surface(responsive(source),category)
        val p=base.copy(layout=base.layout.copy(adaptive=true,readable=true),wideLayout=base.wideLayout?.copy(adaptive=true,readable=true))
        val margin=when(category){
            "Signature"->0f
            "Photo","Photography"->0f
            "Home","Smart Home","Productivity","Fold Exclusive","Hi-Fi","Black Series"->.006f
            "Clock","Calendar","Minimal","Minimalist","Ma"->.018f
            "Dashboard","Galaxy Fold","Fold desk","System Monitoring"->.014f
            "Music","Plexamp","Spotify","Frequency"->.012f
            else->.014f
        }
        val layers=p.layers.map{l->
            val hero=l.kind in listOf("Photo","Album art","Slideshow") && l.width>=.95f && l.height>=.95f
            val box=inset(LayerBox(l.x,l.y,l.width,l.height),if(hero)0f else margin)
            val placed=l.copy(x=box.x,y=box.y,width=box.width,height=box.height,
                wideBox=l.wideBox?.let{inset(it,if(hero)0f else margin)})
            when(placed.kind){
                "Previous","Play / pause","Next"->placed.copy(option="Transport")
                "Track title"->placed.copy(weight=600,color="#FFFFFF",size=placed.size.coerceIn(17,22))
                "Clock"->when{
                    p.name=="Time / mono" || category=="Signature" || category=="Lumen" || category=="Live"->placed.copy(bold=false,weight=300)
                    placed.option in listOf("Matrix","Segments","Hours","Minutes")->placed
                    category in listOf("Ma","Minimal","Minimalist")->placed.copy(weight=300,size=placed.size.coerceAtMost(50))
                    else->placed.copy(size=placed.size.coerceAtMost(54))
                }
                "Progress"->if(placed.option.isBlank() && placed.meter.isBlank())placed.copy(stroke=3,progressStyle="Dot") else placed
                "App shortcut"->placed.copy(iconBackground=true,radius=14)
                "System info"->placed.copy(weight=500,size=placed.size.coerceIn(13,20))
                "Artist"->placed.copy(option="Record",weight=400,color="#DADADA",size=placed.size.coerceIn(13,16))
                "Settings shortcut"->placed.copy(value="Pictogram",align="Center")
                "Text"->if(placed.size<=14 && !placed.value.contains('{'))
                    placed.copy(tracking=if(placed.value.any{it.isLowerCase()})1 else 5,weight=500,color="#DFDFDF",size=placed.size.coerceAtLeast(12))
                    else placed
                "Date"->if(category=="Photography")placed.copy(color="#FFFFFF",shadow=4,weight=600)
                    else placed.copy(weight=500,color=if(category=="Minimal")"#E6E6E6" else "#DADADA")
                "Photo","Album art"->when{
                    p.name=="Turntable" && placed.spin->placed.copy(option="Groove")
                    p.name=="Photo frame"->placed.copy(radius=p.radius)
                    hero && p.layers.size>1->placed.copy(opacity=placed.opacity.coerceAtMost(40))
                    placed.radius>2 && placed.mask=="Rounded"->placed.copy(radius=placed.radius.coerceIn(12,18))
                    else->placed
                }
                "Ring"->if(placed.value.isEmpty() && category in listOf("System","Futuristic","System Monitoring"))
                    placed.copy(value="Dial",stroke=4) else placed
                "HA control","Switch","Checklist","Agenda"->placed.copy(weight=500)
                "Weather","Battery"->when{
                    p.name=="Weather station" || category=="Signature"->placed.copy(weight=400)
                    placed.size>=20 && category!="Minimal"->placed.copy(weight=600)
                    else->placed
                }
                else->placed
            }
        }
        val finished=when(p.name){
            "Weather station","System monitor","Orbit","Month at a glance","Upcoming agenda","Daily dashboard"->
                QuickStyles.apply(p,"Graphite").copy(layers=layers,borderWidth=1,border=19,opacity=90,highlight=37,innerShade=28)
            "Until then","Photo frame","Across the world"->QuickStyles.apply(p,"Smoke").copy(layers=layers,highlight=27,border=24)
            "Now playing","Vinyl player"->p.copy(layers=layers,kit=p.kit.copy(albumGlow=true),border=22,highlight=24)
            else->p.copy(layers=layers)
        }
        return BlackStyle.display(if(p.name=="Time / mono")
            QuickStyles.apply(finished,"Crystal").copy(opacity=48) else finished)
    }
}
