package com.l4rxi.monoglass

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class StudioRegressionTest {
    @Test fun clockHasALayoutForEachSize(){
        val sizes=mapOf((180 to 108) to SizeForms.Size.Short,(230 to 139) to SizeForms.Size.Short,(180 to 50) to SizeForms.Size.Short,
            (180 to 180) to SizeForms.Size.Square,(230 to 230) to SizeForms.Size.Square,(370 to 108) to SizeForms.Size.Row,
            (460 to 139) to SizeForms.Size.Row,(370 to 217) to SizeForms.Size.Wide,(460 to 278) to SizeForms.Size.Wide,
            (370 to 434) to SizeForms.Size.Large,(460 to 556) to SizeForms.Size.Large)
        val p=Preset.parse(StudioLibrary.designs.first{it.title=="Time / mono"}.build().json())
        for((box,size) in sizes){
            assertEquals(size,SizeForms.size(box.first,box.second))
            val shown=StudioParts.forSize(p,box.first,box.second).layers
            assertTrue(shown.any{it.kind=="Calendar"})
            // Each look falls back to Week where it has no layout, so every size is covered.
            for(look in SizeForms.clocks)assertTrue(StudioParts.forSize(p.copy(kit=p.kit.copy(home=p.kit.home.copy(sizes=look))),box.first,box.second).layers.any{it.kind=="Clock"})
            assertTrue(shown.all{it.x>=0 && it.y>=0 && it.x+it.width<=1.001f && it.y+it.height<=1.001f})
        }
        // Edits to content carry over. A moved layer brings back the saved positions.
        val red=p.copy(layers=p.layers.map{if(it.kind=="Clock")it.copy(color="#FF0000") else it})
        assertEquals("#FF0000",StudioParts.forSize(red,370,434).layers.first{it.kind=="Clock"}.color)
        val moved=p.copy(layers=p.layers.map{if(it.kind=="Clock")it.copy(x=it.x+.05f) else it})
        assertNull(SizeForms.arrange(moved,370,434))
        assertTrue(StudioParts.forSize(moved,180,180).layers.none{it.displayOn==SizeForms.EXTRA})
    }

    @Test fun playersHaveALayoutForEachSize(){
        for(title in listOf("Now playing","Turntable")){
            val p=Preset.parse(StudioLibrary.designs.first{it.title==title}.build().json())
            assertTrue(p.kit.home.live)
            // Either widget can take any of the designs and go back.
            for(look in SizeForms.players)for((w,h) in listOf(180 to 108,180 to 180,370 to 108,370 to 217,370 to 434)){
                val styled=p.copy(kit=p.kit.copy(home=p.kit.home.copy(sizes=look)))
                assertTrue(SizeForms.follows(styled))
                val shown=StudioParts.forSize(styled,w,h).layers
                assertEquals(1,shown.count{it.kind=="Play / pause" && it.action=="Play / pause"})
                assertTrue(shown.any{it.kind=="Track title"})
                assertEquals("$title $look",look!="Cover",shown.any(PlayerParts::moving))
                assertTrue(shown.all{it.x>=0 && it.y>=0 && it.x+it.width<=1.001f && it.y+it.height<=1.001f})
                // No control covers another.
                val keys=shown.filter{it.action in listOf("Previous","Play / pause","Next")}.sortedBy{it.x}
                keys.zipWithNext().forEach{(a,b)->assertTrue("$look $w x$h",a.x+a.width<=b.x+.002f)}
            }
            val flipped=PlaybackStyle.flip(p,true)
            assertEquals("Track details",StudioParts.forSize(flipped,180,180,true).layers.first{it.kind=="Album art"}.option)
        }
    }

    @Test fun analogClockHasALayoutForEachSize(){
        val p=Preset.parse(StudioLibrary.designs.first{it.title=="Orbit"}.build().json())
        for(look in SizeForms.dials)for((w,h) in listOf(180 to 108,180 to 180,370 to 108,370 to 217,370 to 434)){
            val shown=StudioParts.forSize(p.copy(kit=p.kit.copy(home=p.kit.home.copy(sizes=look))),w,h).layers
            val dial=shown.single{it.kind=="Analog clock"}
            assertTrue(dial.option in ClockFaces.faces)
            // The hands are drawn by Android and need the box to be square to stay centered on the face.
            assertEquals(dial.width*w,dial.height*h,.5f)
            assertTrue(shown.all{it.x>=0 && it.y>=0 && it.x+it.width<=1.001f && it.y+it.height<=1.001f})
        }
    }

    @Test fun vinylPlayerKeepsItsLookAndOffersMore(){
        val p=Preset.parse(StudioLibrary.designs.first{it.title=="Vinyl player"}.build().json())
        assertFalse(p.kit.home.live)
        for((w,h) in listOf(180 to 108,180 to 180,370 to 108,370 to 217,370 to 434)){
            assertEquals(StudioParts.forSize(p.copy(kit=p.kit.copy(home=p.kit.home.copy(sizes=""))),w,h).layers,StudioParts.forSize(p,w,h).layers)
            for(look in SizeForms.vinyls-SizeForms.CLASSIC){
                val styled=SizeForms.choose(p,look)
                assertTrue(styled.kit.home.live)
                val shown=StudioParts.forSize(styled,w,h).layers
                assertTrue(look,shown.single{it.kind=="Album art"}.option in PlayerParts.records)
                assertEquals(look!="Sleeve",shown.any(PlayerParts::moving))
                assertTrue(shown.all{it.x>=0 && it.y>=0 && it.x+it.width<=1.001f && it.y+it.height<=1.001f})
                val keys=shown.filter{it.action in listOf("Previous","Play / pause","Next")}.sortedBy{it.x}
                keys.zipWithNext().forEach{(a,b)->assertTrue("$look $w x$h",a.x+a.width<=b.x+.002f)}
            }
        }
        // Going back to the original turns its motion off again. A choice made in between is kept.
        val deck=SizeForms.choose(p,"Deck")
        assertEquals(p,SizeForms.choose(deck,SizeForms.CLASSIC))
        val still=deck.copy(kit=deck.kit.copy(home=deck.kit.home.copy(live=false)))
        assertFalse(SizeForms.choose(still,"Close-up").kit.home.live)
    }

    @Test fun dashboardKeepsItsLookAndOffersMore(){
        val p=Preset.parse(StudioLibrary.designs.first{it.title=="Daily dashboard"}.build().json())
        assertFalse(LiveSources.calendar(p))
        for((w,h) in listOf(180 to 108,180 to 180,370 to 108,370 to 217,370 to 434)){
            assertEquals(StudioParts.forSize(p.copy(kit=p.kit.copy(home=p.kit.home.copy(sizes=""))),w,h).layers,StudioParts.forSize(p,w,h).layers)
            for(look in SizeForms.dashes-SizeForms.DASH){
                val styled=SizeForms.choose(p,look)
                assertTrue(SizeForms.follows(styled))
                val shown=StudioParts.forSize(styled,w,h).layers.filterNot{it.hidden}
                assertTrue(shown.all{it.x>=0 && it.y>=0 && it.x+it.width<=1.001f && it.y+it.height<=1.001f})
                val readings=shown.filter{it.kind=="System info"}
                if(look==SizeForms.MORNING){
                    assertEquals(listOf("Battery"),readings.map{it.option})
                    assertEquals(1,shown.count{it.kind=="Weather" && it.action=="Refresh"})
                    assertEquals(w==370 && h>200,shown.any{it.kind=="Agenda"})
                }else{
                    assertEquals(listOf("Battery","RAM used","Storage used","Battery temperature"),readings.map{it.option})
                    assertTrue(shown.none{it.kind=="Weather" || it.kind=="Agenda"})
                }
                // Parts never cover each other.
                val parts=shown.filter{it.kind!="Shape" && it.kind!="Date"}
                parts.forEachIndexed{i,a->parts.drop(i+1).forEach{b->assertTrue("$look $w x$h ${a.label} ${b.label}",
                    a.x+a.width<=b.x+.002f || b.x+b.width<=a.x+.002f || a.y+a.height<=b.y+.002f || b.y+b.height<=a.y+.002f)}}
            }
        }
        // Only Morning reads the calendar and weather, and leaving it puts them away again.
        val morning=SizeForms.choose(p,SizeForms.MORNING)
        assertTrue(LiveSources.calendar(morning))
        assertEquals(p,SizeForms.choose(SizeForms.choose(morning,"Tiles"),SizeForms.DASH))
    }

    @Test fun agendaKeepsItsLookAndOffersMore(){
        val p=Preset.parse(StudioLibrary.designs.first{it.title=="Upcoming agenda"}.build().json())
        for((w,h) in listOf(180 to 108,180 to 180,370 to 108,370 to 217,370 to 434)){
            assertEquals(StudioParts.forSize(p.copy(kit=p.kit.copy(home=p.kit.home.copy(sizes=""))),w,h).layers,StudioParts.forSize(p,w,h).layers)
            for(look in SizeForms.agendas-SizeForms.EVENTS){
                val only=StudioParts.forSize(SizeForms.choose(p,look),w,h).layers.single()
                assertTrue(look,AgendaArt.supports(only.value))
                assertEquals(TapTargets.CALENDAR,TapTargets.subject(only))
            }
        }
        assertEquals(p,SizeForms.choose(SizeForms.choose(p,"List"),SizeForms.EVENTS))
    }

    @Test fun checklistKeepsItsLookAndOffersMore(){
        val p=Preset.parse(StudioLibrary.designs.first{it.title=="Today's checklist"}.build().json())
        val tasks="[x] A\n[ ] B\n\n[x] C\n[ ] D\n[ ] E\n[ ] F\n[ ] G\n[ ] H"
        fun filled(value:String)=p.copy(layers=p.layers.map{if(it.kind=="Checklist")it.copy(value=value) else it})
        assertEquals(p,SizeForms.choose(SizeForms.choose(p,ListArt.ONE),SizeForms.TASKS))
        for((w,h) in listOf(180 to 108,180 to 180,370 to 108,370 to 217,370 to 434)){
            assertEquals(StudioParts.forSize(p.copy(kit=p.kit.copy(home=p.kit.home.copy(sizes=""))),w,h).layers,StudioParts.forSize(p,w,h).layers)
            assertNull(StudioParts.forSize(p,w,h).let{s->s.layers.firstNotNullOfOrNull{ListArt.look(s,it)}})
            for(look in SizeForms.lists-SizeForms.TASKS)for(list in listOf(tasks,"[ ] Only one","[x] Done","")){
                val shown=StudioParts.forSize(SizeForms.choose(filled(list),look),w,h)
                val layer=shown.layers.single()
                assertEquals(look,ListArt.look(shown,layer))
                val spots=ListArt.spots(look,list,w*2f,h*2f,2f)
                spots.forEachIndexed{i,a->
                    assertTrue("$look $w x$h",a.box.left>=0 && a.box.top>=0 && a.box.right<=w*2f+1 && a.box.bottom<=h*2f+1)
                    spots.drop(i+1).forEach{b->assertFalse("$look $w x$h",a.box.left<b.box.right-.5f && b.box.left<a.box.right-.5f && a.box.top<b.box.bottom-.5f && b.box.top<a.box.bottom-.5f)}
                    // A tap changes the task it is on, counted the way the saved list counts.
                    val after=WidgetInteraction.applyTap(shown,"task:"+layer.id+":"+a.task.index+":"+a.task.label.hashCode())!!.layers.single().value
                    assertEquals(!a.task.done,ListArt.tasks(after)[a.task.index].done)
                }
            }
        }
        // Open tasks come first when there is no room for all, and one thing leads with the first of them.
        assertEquals(listOf("B","D","E","F"),ListArt.pick(ListArt.tasks(tasks),4).map{it.label})
        assertEquals("B",ListArt.spots(ListArt.ONE,tasks,360f,360f,2f).single().task.label)
        assertEquals(8,ListArt.spots("Big list",tasks,740f,868f,2f).size)
        assertEquals("2 of 8 tasks done",ListArt.speech(tasks))
    }

    @Test fun worldClocksKeepTheirLookAndOfferMore(){
        val made=Preset.parse(StudioLibrary.designs.first{it.title=="Across the world"}.build().json())
        // A city chosen in the editor follows into every design.
        val p=WorldCities.set(made,made.layers.last{it.kind=="World clock"}.id,"Asia/Kolkata","Mumbai")
        assertEquals(p,SizeForms.choose(SizeForms.choose(p,"Dials"),SizeForms.CITIES))
        assertTrue(WidgetHealth.periodic(SizeForms.choose(p,"Day lines")))
        for((w,h) in listOf(180 to 108,180 to 180,370 to 108,370 to 217,370 to 434)){
            assertEquals(StudioParts.forSize(p.copy(kit=p.kit.copy(home=p.kit.home.copy(sizes=""))),w,h).layers,StudioParts.forSize(p,w,h).layers)
            for(look in SizeForms.worlds-SizeForms.CITIES){
                val shown=StudioParts.forSize(SizeForms.choose(p,look),w,h)
                val plate=shown.layers.single{it.kind=="Shape"}
                assertEquals(look,plate.option.substringBeforeLast(' '))
                assertTrue(shown.layers.all{it.x>=0 && it.y>=0 && it.x+it.width<=1.001f && it.y+it.height<=1.001f})
                val faces=shown.layers.filter{it.kind=="Analog clock"}
                val cities=if(h==108 && w==180 && look!="Home first")2 else 3
                assertEquals("$look $w x$h",if(look=="Dials")cities else 0,faces.size)
                assertEquals("$look $w x$h",if(look!="Dials")cities else if(w==370 && h==217)3 else 0,WorldArt.cities(shown).count{!it.hidden})
                assertEquals("Mumbai",WorldCities.name(WorldArt.cities(shown).last()))
            }
        }
    }

    @Test fun photoMosaicSpacesPhotosEvenly(){
        val made=Preset.parse(StudioLibrary.designs.first{it.title=="Photo mosaic"}.build().json())
        // A filmstrip chosen earlier is still there after trying the other design.
        val film=made.copy(layers=made.layers.map{it.copy(option="Filmstrip")})
        assertEquals(film,SizeForms.choose(SizeForms.choose(film,"Lead"),SizeForms.ALBUM))
        for((w,h) in listOf(180 to 108,180 to 180,180 to 217,370 to 108,370 to 217,370 to 434)){
            assertEquals("Filmstrip",StudioParts.forSize(film,w,h).layers.single().option)
            for(look in SizeForms.mosaics){
                val option=StudioParts.forSize(SizeForms.choose(made,look),w,h).layers.single().option
                assertTrue(MosaicArt.supports(option))
                for(count in 1..6){
                    val boxes=MosaicArt.boxes(option,w.toFloat(),h.toFloat(),count)
                    val name="$option $w x$h with $count"
                    // The grid shows every photo. Lead keeps its small ones large enough to see.
                    assertTrue(name,boxes.size==count || look=="Lead" && boxes.size>=3)
                    assertEquals(name,MosaicArt.gap,boxes.minOf{it.left},.01f);assertEquals(name,MosaicArt.gap,boxes.minOf{it.top},.01f)
                    assertEquals(name,w-MosaicArt.gap,boxes.maxOf{it.right},.01f);assertEquals(name,h-MosaicArt.gap,boxes.maxOf{it.bottom},.01f)
                    for(b in boxes)assertTrue(name,b.width>=40 && b.height>=40 && (count==1 || b.width/b.height in .4f..2.2f))
                    for(a in boxes)for(b in boxes)if(a!==b)assertTrue(name,a.right<b.left || b.right<a.left || a.bottom<b.top || b.bottom<a.top)
                    if(look=="Lead" && count>1)assertTrue(name,boxes.drop(1).all{it.width*it.height<boxes[0].width*boxes[0].height})
                }
            }
        }
    }

    @Test fun usageKeepsItsLookAndOffersMore(){
        val p=Preset.parse(StudioLibrary.designs.first{it.title=="Usage today"}.build().json())
        assertEquals(p,SizeForms.choose(SizeForms.choose(p,"Apps"),SizeForms.SCREEN))
        for((w,h) in listOf(180 to 108,180 to 180,370 to 108,370 to 217,370 to 434)){
            val classic=StudioParts.forSize(p,w,h)
            // One row and the tallest size were redrawn so that the parts fit and stay together.
            if(w==180 && h==108 || h==434){
                val reading=classic.layers.filter{it.kind!="Icon"}.sortedBy{it.y}
                assertEquals(listOf("Screen time","Text","Text"),reading.map{it.kind})
                assertTrue(reading.zipWithNext().all{(a,b)->(b.y+b.height/2-a.y-a.height/2)*h<h*.32f})
                assertTrue(classic.layers.all{it.x>=0 && it.y>=0 && it.x+it.width<=1 && it.y+it.height<=1})
            }else assertEquals(StudioParts.forSize(p.copy(kit=p.kit.copy(home=p.kit.home.copy(sizes=""))),w,h).layers,classic.layers)
            for(look in SizeForms.usages-SizeForms.SCREEN){
                val shown=StudioParts.forSize(SizeForms.choose(p,look),w,h).layers.single{!it.hidden}
                assertTrue(UsageArt.supports(shown.option));assertTrue(shown.option.startsWith(look))
            }
        }
    }

    @Test fun controlsKeepTheirLookAndOfferMore(){
        val p=Preset.parse(StudioLibrary.designs.first{it.title=="Quick controls"}.build().json())
        assertEquals(p,SizeForms.choose(SizeForms.choose(p,"Round"),SizeForms.CONTROLS))
        // Classic asks about its three buttons only.
        assertEquals(3,p.layers.count{!SizeForms.waiting(it)});assertEquals(6,SizeForms.choose(p,"Main").layers.count{!SizeForms.waiting(it)})
        for((w,h) in listOf(180 to 108,180 to 180,370 to 108,370 to 217,370 to 434)){
            if(h==434)assertTrue(StudioParts.forSize(p,w,h).layers.filterNot{it.hidden}.all{it.value==ControlArt.BADGE})
            else assertEquals(StudioParts.forSize(p.copy(kit=p.kit.copy(home=p.kit.home.copy(sizes=""))),w,h).layers,StudioParts.forSize(p,w,h).layers)
            assertEquals(3,StudioParts.forSize(p,w,h).layers.count{!it.hidden})
            for(look in SizeForms.controls-SizeForms.CONTROLS){
                val shown=StudioParts.forSize(SizeForms.choose(p,look),w,h).layers.filterNot{it.hidden}
                val name="$look $w x$h"
                assertTrue(name,shown.size>=3 && shown.all{it.value in ControlArt.styles})
                assertEquals(name,UtilityElements.shortcuts.size,(UtilityElements.shortcuts+shown.map{it.option}).distinct().size)
                // Every button is its own tap target, large enough for a finger.
                assertTrue(name,shown.all{it.x>=0 && it.y>=0 && it.x+it.width<=1.001f && it.y+it.height<=1.001f && it.width*w>=46 && it.height*h>=39})
                for(a in shown)for(b in shown)if(a!==b)assertTrue(name,a.x+a.width<=b.x+.001f || b.x+b.width<=a.x+.001f || a.y+a.height<=b.y+.001f || b.y+b.height<=a.y+.001f)
            }
        }
    }

    @Test fun appListKeepsItsLookAndOffersMore(){
        var p=Preset.parse(StudioLibrary.designs.first{it.title=="App list"}.build().json())
        assertEquals(p,SizeForms.choose(SizeForms.choose(p,"Names"),SizeForms.APPS))
        assertEquals(4,AppPicks.places(p).size)
        for(app in listOf("a","b","c","d","e"))p=AppPicks.toggle(p,app)
        assertEquals(listOf("a","b","c","d"),AppPicks.chosen(p))
        val sizes=listOf(180 to 108,180 to 180,370 to 108,370 to 217,370 to 434)
        for((w,h) in sizes){
            val shown=StudioParts.forSize(p,w,h).layers.filterNot{it.hidden}
            assertEquals(listOf("a","b","c","d"),shown.map{it.app})
            if(w==h)assertEquals(StudioParts.forSize(p.copy(kit=p.kit.copy(home=p.kit.home.copy(sizes=""))),w,h).layers,StudioParts.forSize(p,w,h).layers)
            else assertTrue(shown.all(AppPicks::sized))
        }
        // Six places, kept while Classic shows four. Choosing one of the kept apps again moves it instead of doubling it.
        var six=SizeForms.choose(p,"Names")
        for(app in listOf("e","f"))six=AppPicks.toggle(six,app)
        assertEquals(6,AppPicks.chosen(six).size)
        val back=SizeForms.choose(six,SizeForms.APPS)
        assertEquals(6,AppPicks.chosen(SizeForms.choose(back,"Cards")).size)
        val moved=AppPicks.toggle(AppPicks.toggle(back,"a"),"f")
        assertEquals(listOf("f","b","c","d","e"),AppPicks.chosen(SizeForms.choose(moved,"Cards")))
        for(look in SizeForms.appLists-SizeForms.APPS)for((w,h) in sizes)for(count in 0..6){
            var q=SizeForms.choose(Preset.parse(StudioLibrary.designs.first{it.title=="App list"}.build().json()),look)
            val apps=listOf("a","b","c","d","e","f")
            apps.forEach{q=AppPicks.toggle(q,it)}
            // Removing the first ones leaves gaps that the layout closes.
            apps.drop(count).let{gone->if(count==0)gone else apps.take(6-count)}.forEach{q=AppPicks.toggle(q,it)}
            val shown=StudioParts.forSize(q,w,h).layers
            val name="$look $w x$h with $count"
            val left=if(count==0)List(6){""} else apps.takeLast(count)
            assertEquals(name,left.take(shown.size),shown.map{it.app})
            assertTrue(name,shown.size==left.size || shown.size>=2)
            assertTrue(name,shown.all{AppPicks.sized(it) && it.value=="" && it.x>=0 && it.y>=0 && it.x+it.width<=1.001f && it.y+it.height<=1.001f && it.width*w>=40 && it.height*h>=24})
            for(a in shown)for(b in shown)if(a!==b)assertTrue(name,a.x+a.width<=b.x+.004f || b.x+b.width<=a.x+.004f || a.y+a.height<=b.y+.004f || b.y+b.height<=a.y+.004f)
        }
    }

    @Test fun appGridKeepsItsLookAndOffersMore(){
        val made=Preset.parse(StudioLibrary.designs.first{it.title=="App grid"}.build().json())
        assertEquals(made,SizeForms.choose(SizeForms.choose(made,"Labels"),SizeForms.GRID_CLASSIC))
        assertEquals(10,AppPicks.places(made).size)
        for((w,h) in listOf(180 to 108,180 to 180,370 to 108,370 to 217,370 to 434)){
            val shown=StudioParts.forSize(made,w,h).layers.filterNot{it.hidden}
            if(w==180 && h==108 || h==434)assertTrue(shown.size>=9 && shown.all(AppPicks::sized))
            else assertEquals(StudioParts.forSize(made.copy(kit=made.kit.copy(home=made.kit.home.copy(sizes=""))),w,h).layers,StudioParts.forSize(made,w,h).layers)
        }
        val apps=('a'..'l').map{it.toString()}
        for(look in SizeForms.appGrids-SizeForms.GRID_CLASSIC)for((w,h) in listOf(180 to 108,180 to 180,370 to 108,370 to 217,370 to 434)){
            var most=0
            for(count in 0..12){
                var q=SizeForms.choose(made,look)
                apps.take(count).forEach{q=AppPicks.toggle(q,it)}
                val shown=StudioParts.forSize(q,w,h).layers
                val name="$look $w x$h with $count"
                val all=if(count==0)List(12){""} else apps.take(count)
                assertEquals(name,all.take(shown.size),shown.map{it.app})
                if(count==0)most=shown.size else assertEquals(name,minOf(count,most),shown.size)
                assertTrue(name,shown.all{AppPicks.sized(it) && it.x>=0 && it.y>=0 && it.x+it.width<=1.003f && it.y+it.height<=1.003f && it.width*w>=36 && it.height*h>=42})
                for(a in shown)for(b in shown)if(a!==b)assertTrue(name,a.x+a.width<=b.x+.006f || b.x+b.width<=a.x+.006f || a.y+a.height<=b.y+.006f || b.y+b.height<=a.y+.006f)
            }
        }
    }

    @Test fun textKeepsItsLookAndOffersMore(){
        val made=Starters.all.first{it.name=="Text"}.build().let{Preset.parse(it.json())}
        val p=made.copy(layers=made.layers.mapIndexed{i,l->l.copy(value=if(i==0)"Big words" else "Small line")})
        assertEquals(p,SizeForms.choose(SizeForms.choose(p,"Bar"),SizeForms.WORDS))
        for((w,h) in listOf(180 to 108,180 to 180,370 to 108,370 to 217,370 to 434)){
            for(look in SizeForms.texts){
                val view=StudioParts.forSize(SizeForms.choose(p,look),w,h)
                val main=view.layers.single{!it.hidden}
                assertTrue(TextArt.supports(main.option) && main.width==1f && main.height==1f)
                assertEquals("Big words" to "Small line",main.value to TextArt.under(view,main)?.value)
                // Hiding either line leaves the other.
                for(n in 0..1){
                    val one=StudioParts.forSize(SizeForms.choose(p.copy(layers=p.layers.mapIndexed{i,l->l.copy(hidden=i==n)}),look),w,h)
                    val shown=one.layers.single{!it.hidden}
                    assertEquals(if(n==0)"" to "Small line" else "Big words" to null,shown.value to TextArt.under(one,shown)?.value)
                }
            }
        }
        assertNull(SizeForms.looks(p.copy(layers=p.layers.map{it.copy(option="Arc")})))
    }

    @Test fun roomKeepsItsLookAndOffersMore(){
        val made=Preset.parse(StudioLibrary.designs.first{it.title=="Room dashboard"}.build().json())
        // Chosen entities and names carry into every design.
        val p=made.copy(layers=made.layers.mapIndexed{i,l->if(i==0)l.copy(value="light.desk",label="Desk",option="Toggle light") else l})
        assertEquals(p,SizeForms.choose(SizeForms.choose(p,"Climate"),SizeForms.ROOM))
        for((w,h) in listOf(180 to 108,180 to 180,370 to 108,370 to 217,370 to 434)){
            // 2x2 keeps the original drawing; the other sizes are laid out again.
            if(w!=h)StudioParts.forSize(p,w,h).layers.let{shown->
                assertEquals("$w x $h",4,shown.size)
                assertTrue("$w x $h",shown.all{it.shapeStyle in RoomArt.styles})
            }
            else assertEquals(StudioParts.forSize(p.copy(kit=p.kit.copy(home=p.kit.home.copy(sizes=""))),w,h).layers,StudioParts.forSize(p,w,h).layers)
            for(look in SizeForms.rooms-SizeForms.ROOM){
                val shown=StudioParts.forSize(SizeForms.choose(p,look),w,h).layers
                val name="$look $w x$h"
                assertTrue(name,shown.size>=2 && shown.all{it.shapeStyle in RoomArt.styles})
                val light=shown.single{it.label=="Desk"}
                assertEquals(name,"light.desk" to "Toggle light",light.value to light.option)
                assertTrue(name,shown.all{it.x>=0 && it.y>=0 && it.x+it.width<=1.001f && it.y+it.height<=1.001f})
                for(a in shown)for(b in shown)if(a!==b && RoomArt.NOTE !in listOf(a.shapeStyle,b.shapeStyle) && RoomArt.NOTE_VALUE !in listOf(a.shapeStyle,b.shapeStyle))
                    assertTrue(name,a.x+a.width<=b.x+.001f || b.x+b.width<=a.x+.001f || a.y+a.height<=b.y+.001f || b.y+b.height<=a.y+.001f)
            }
        }
    }

    @Test fun roomReadingsInWords(){
        fun say(option:String,status:String)=RoomArt.say("Desk",option,status).let{listOf(it.lead,it.under,it.active,it.percent)}
        assertEquals(listOf("65%","Desk",true,65),say("Brightness","On · 65%"))
        assertEquals(listOf("On","Desk",true,null),say("Toggle light","On"))
        assertEquals(listOf("Off","Desk",false,null),say("Brightness","Off"))
        assertEquals(listOf("21.7°","Desk",false,null),say("Temperature","21.7 °C"))
        assertEquals(listOf("48%","Desk",false,null),say("Humidity","48 %"))
        assertEquals(listOf("48%","Not updated",false,null),say("Humidity","Stale · 48 %"))
        assertEquals(listOf("65%","Not updated",true,65),say("Brightness","Stale · On · 65%"))
        assertEquals(listOf("Desk","Tap to start",false,null),say("Activate scene","Activate scene"))
        assertEquals(listOf("Desk","Set entity",false,null),say("Activate scene","Set entity"))
        assertEquals(listOf("Desk","Unavailable",false,null),say("Temperature","Stale · Unavailable"))
    }

    @Test fun usageDaysAndWords(){
        val zone=java.time.ZoneId.of("America/Chicago");val today=java.time.LocalDate.of(2027,1,2)
        fun at(day:Int,hour:Int,minute:Int)=java.time.LocalDateTime.of(if(day>20)2026 else 2027,if(day>20)12 else 1,day,hour,minute).atZone(zone).toInstant().toEpochMilli()
        // Yesterday's record began a minute before midnight, and nothing was kept before the 30th.
        val days=UsageArt.days(listOf(at(31,23,59) to 3600000L,at(31,23,59) to 600000L,at(30,0,0) to 7200000L,at(2,0,0) to 60000L),today,zone)
        assertEquals(listOf(null,null,null,120,null,70,1),days)
        val use=UsageArt.Use(days,emptyList(),today)
        assertEquals("1h 9m less than yesterday",UsageArt.compared(use));assertEquals(95,use.average)
        assertEquals("Today",UsageArt.compared(UsageArt.Use(List(6){null}+5,emptyList(),today)))
        assertEquals(listOf("0m","59m","1h 0m"),listOf(0,59,60).map(UsageArt::time))
    }

    @Test fun cityDetailsSayTheDay(){
        val at=java.time.Instant.parse("2027-01-02T03:29:00Z");val home=java.time.ZoneId.of("America/Chicago")
        fun say(zone:String)=WorldArt.detail(at,java.time.ZoneId.of(zone),home)
        assertEquals(listOf("Local time","Tomorrow, +6 h","Tomorrow, +11:30 h","Today, −2 h"),listOf("America/Chicago","Europe/London","Asia/Kolkata","America/Los_Angeles").map(::say))
        assertEquals("Yesterday, −9 h",WorldArt.detail(at,java.time.ZoneId.of("America/Chicago"),java.time.ZoneId.of("Europe/Moscow")))
        assertTrue(WorldArt.daytime(at,java.time.ZoneId.of("Asia/Tokyo")));assertFalse(WorldArt.daytime(at,home))
    }

    @Test fun dayPlanPutsWhatMattersFirst(){
        val day=java.time.LocalDate.of(2027,1,2)
        fun item(title:String,start:java.time.LocalDateTime,minutes:Long)=CalendarItem(title,start,start.plusMinutes(minutes),false)
        fun whole(title:String,from:java.time.LocalDate,days:Long=1)=CalendarItem(title,from.atStartOfDay(),from.plusDays(days).atStartOfDay(),true)
        val items=listOf(whole("Birthday",day),item("Gym",day.atTime(7,0),60),item("Coffee",day.atTime(10,30),30),item("Late show",day.atTime(23,0),120),item("Lunch",day.plusDays(1).atTime(12,0),60))
        val plan=DayPlan(items,day.atTime(10,40),false,java.util.Locale.US)
        // Gym is over and Coffee is still on.
        assertEquals(listOf("Coffee","Late show","Birthday","Lunch"),plan.ahead.map{it.title})
        assertEquals(listOf("10:30","11:00","All day","Sun 12:00"),plan.ahead.map(plan::stamp))
        assertEquals("Until 11:00",plan.note(plan.ahead[0],false))
        assertEquals("Tomorrow",plan.note(plan.ahead[3],false))
        assertEquals("Tomorrow until 1:00",plan.note(plan.ahead[3],true))
        assertEquals("Tomorrow, 12:00 to 1:00",plan.range(plan.ahead[3]))
        assertEquals("3 left today",plan.count())
        assertEquals(listOf("Gym","Coffee","Late show"),plan.timed.map{it.title})
        assertEquals(7..24,plan.span());assertEquals(10..24,plan.ahead())
        // After the last event the plan moves on to the next day that has one.
        val evening=DayPlan(items.drop(1).dropLast(2)+items.last(),day.atTime(20,0),true,java.util.Locale.US)
        assertEquals(day.plusDays(1),evening.day);assertEquals("Nothing left today",evening.count())
        assertEquals(listOf("Lunch"),evening.timed.map{it.title})
        // All-day events last through their final day, and longer ones say when they end.
        val trip=whole("Trip",day.minusDays(1),3)
        val away=DayPlan(listOf(trip,whole("Done",day.minusDays(1))),day.atTime(9,0),false,java.util.Locale.US)
        assertEquals(listOf("Trip"),away.ahead.map{it.title})
        assertEquals("Until Sun",away.note(trip,false));assertEquals("All day",away.stamp(trip))
        assertNull(DayPlan(emptyList(),day.atTime(9,0),false).next)
    }

    @Test fun nextEventIsNamedByDay(){
        val day=java.time.LocalDate.of(2027,1,2)
        fun next(start:java.time.LocalDateTime,allDay:Boolean=false,full:Boolean=false)=DashArt.event("Trip",start,allDay,full,day,java.util.Locale.US).let{it.short to it.full}
        assertEquals("10:30" to "10:30 AM",next(day.atTime(10,30)))
        assertEquals("15:00" to "15:00",next(day.atTime(15,0),full=true))
        assertEquals("Sun" to "Tomorrow, 9:00 AM",next(day.plusDays(1).atTime(9,0)))
        assertEquals("Tue" to "Tuesday, all day",next(day.plusDays(3).atStartOfDay(),true))
        // Still on from yesterday.
        assertEquals("Today" to "Today, all day",next(day.minusDays(1).atStartOfDay(),true))
        assertEquals("Now" to "Now",next(day.minusDays(1).atTime(23,0)))
        assertEquals(listOf("40 min","6 h","3 days"),listOf(40L,350L,4300L).map(DashArt::span))
    }

    @Test fun photoFrameKeepsItsLookAndOffersMore(){
        val p=Preset.parse(StudioLibrary.designs.first{it.title=="Photo frame"}.build().json())
        fun styled(name:String)=p.copy(kit=p.kit.copy(home=p.kit.home.copy(sizes=name)))
        assertEquals("Photo design",SizeForms.looks(p)?.first)
        for((w,h) in listOf(180 to 108,180 to 180,370 to 108,370 to 217,370 to 434)){
            assertEquals(StudioParts.forSize(styled(""),w,h).layers,StudioParts.forSize(p,w,h).layers)
            for(look in SizeForms.photos-SizeForms.FRAME){
                val shown=StudioParts.forSize(styled(look),w,h).layers
                assertTrue(look,PhotoArt.supports(shown.single{!it.hidden}.option))
                assertEquals("Photos",shown.single{it.hidden}.value)
            }
        }
        // A frame style picked for the original doesn't block the other designs.
        val print=styled("Full").let{it.copy(layers=it.layers.map{l->if(l.kind=="Photo")l.copy(option="Print") else l})}
        assertEquals("Full Square",StudioParts.forSize(print,180,180).layers.single{!it.hidden}.option)
    }

    @Test fun countdownHasALayoutForEachSize(){
        val p=Preset.parse(StudioLibrary.designs.first{it.title=="Until then"}.build().json())
        for(look in SizeForms.countdowns)for((w,h) in listOf(180 to 108,180 to 180,370 to 108,370 to 217,370 to 434)){
            val shown=StudioParts.forSize(p.copy(kit=p.kit.copy(home=p.kit.home.copy(sizes=look))),w,h).layers
            assertTrue(look,CountdownArt.supports(shown.single{!it.hidden}.option))
            assertEquals("Until then",shown.single{it.hidden}.value)
        }
        val day=java.time.LocalDate.of(2027,5,19)
        fun words(target:String,title:String="Summer trip")=CountdownArt.words(target,"2027-04-13",title,day,locale=java.util.Locale.US)
        words("2027-06-12").run{assertEquals("24",number);assertEquals("days to Summer trip",named);assertEquals(.6f,part,.001f);assertEquals("Apr 13",start)}
        assertEquals("day to go",words("2027-05-20").long)
        words("2027-05-19").run{assertEquals("Today",number);assertEquals("Summer trip",named);assertEquals(1f,part,0f)}
        assertEquals("Done",words("2027-05-01").number)
        assertEquals("Set date",words("soon").number)
        // A new date starts the count again from today.
        val timer=p.layers.single{it.kind=="Countdown"}.copy(countdownStart="2026-01-01")
        assertEquals(java.time.LocalDate.now().toString(),timer.withTarget("2030-01-01").countdownStart)
    }

    @Test fun monthHasALayoutForEachSize(){
        val p=Preset.parse(StudioLibrary.designs.first{it.title=="Month at a glance"}.build().json())
        for(look in SizeForms.months)for((w,h) in listOf(180 to 108,180 to 180,370 to 108,370 to 217,370 to 434)){
            val styled=p.copy(kit=p.kit.copy(home=p.kit.home.copy(sizes=look)))
            val shown=StudioParts.forSize(styled,w,h).layers
            assertTrue(look,shown.filter{it.kind=="Calendar"}.all{it.option in MonthArt.drawn || it.option in MonthArt.lines})
            assertTrue(shown.isNotEmpty() && shown.all{it.x>=0 && it.y>=0 && it.x+it.width<=1.001f && it.y+it.height<=1.001f})
            // Choosing the agenda view still fills the card. One-row cards show just the week.
            val agenda=styled.copy(layers=styled.layers.map{if(it.option=="Sunday grid")it.copy(option="Week agenda") else it})
            assertTrue(StudioParts.forSize(agenda,w,h).layers.single().option in if(h<180)listOf("Week agenda","Week dates","Week strip") else listOf("Week agenda"))
        }
        val sunday=java.time.DayOfWeek.SUNDAY
        assertEquals(6,MonthArt.weeks(java.time.LocalDate.of(2027,1,14),sunday))
        assertEquals(4,MonthArt.weeks(java.time.LocalDate.of(2026,2,1),sunday))
        assertEquals("17 days left",MonthArt.line(MonthArt.LEFT,sunday,java.time.LocalDate.of(2027,1,14)))
        assertEquals("1 day left",MonthArt.line(MonthArt.LEFT,sunday,java.time.LocalDate.of(2027,1,30)))
        assertEquals("Last day",MonthArt.line(MonthArt.LEFT_SHORT,sunday,java.time.LocalDate.of(2027,1,31)))
        assertEquals("Week 1",MonthArt.line(MonthArt.NUMBER,sunday,java.time.LocalDate.of(2027,1,2)))
        assertEquals("Week 2",MonthArt.line(MonthArt.NUMBER,java.time.DayOfWeek.MONDAY,java.time.LocalDate.of(2027,1,14)))
    }

    @Test fun systemMonitorHasALayoutForEachSize(){
        val p=Preset.parse(StudioLibrary.designs.first{it.title=="System monitor"}.build().json())
        for(look in SizeForms.monitors)for((w,h) in listOf(180 to 108,180 to 180,370 to 108,370 to 217,370 to 434)){
            val shown=StudioParts.forSize(p.copy(kit=p.kit.copy(home=p.kit.home.copy(sizes=look))),w,h).layers
            val gauges=shown.filter{it.value in BatteryParts.gauges}.map{it.option}
            assertTrue(look,shown.any{it.value==BatteryParts.NEST} || gauges==listOf("Battery","RAM used","Storage used"))
            assertTrue(shown.none{it.option=="Tile"})
            assertTrue(shown.all{it.x>=0 && it.y>=0 && it.x+it.width<=1.001f && it.y+it.height<=1.001f})
        }
        assertEquals("5.5 of 12 GB",BatteryParts.amount(55,120,10))
        assertEquals("156 of 256 GB",BatteryParts.amount(1564,2561,10))
    }

    @Test fun batteryHasALayoutForEachSize(){
        val p=Preset.parse(StudioLibrary.designs.first{it.title=="Battery"}.build().json())
        for(look in SizeForms.batteries)for((w,h) in listOf(180 to 108,180 to 180,370 to 108,370 to 217,370 to 434)){
            val shown=StudioParts.forSize(p.copy(kit=p.kit.copy(home=p.kit.home.copy(sizes=look))),w,h).layers
            assertTrue(look,shown.any{it.kind=="Battery" && it.value.isEmpty()} && shown.any{it.value in BatteryParts.charts})
            assertTrue(shown.all{it.x>=0 && it.y>=0 && it.x+it.width<=1.001f && it.y+it.height<=1.001f})
        }
        assertEquals("3h 5m",BatteryParts.uptime((3*60+5)*60000L))
        assertEquals("2d 1h",BatteryParts.uptime(49*3600000L))
    }

    @Test fun weatherHasALayoutForEachSize(){
        val p=Preset.parse(StudioLibrary.designs.first{it.title=="Weather station"}.build().json())
        for(look in SizeForms.weathers)for((w,h) in listOf(180 to 108,180 to 180,370 to 108,370 to 217,370 to 434)){
            val shown=StudioParts.forSize(p.copy(kit=p.kit.copy(home=p.kit.home.copy(sizes=look))),w,h).layers
            assertTrue(look,shown.any{it.option=="Temperature"})
            shown.forEachIndexed{i,a->
                assertTrue(look,a.x>=0 && a.y>=0 && a.x+a.width<=1.001f && a.y+a.height<=1.001f)
            }
        }
    }

    @Test fun outlookReadsHoursDaysAndNight(){
        val hours=JSONObject("""{"celsius":20,"condition":"Clear","Sunrise":"06:42","Sunset":"18:26",
            "hours":[{"time":"19:00","c":19,"code":0},{"time":"20:00","c":18,"code":61}],
            "days":[{"date":"2026-12-31","high":9,"low":1,"code":0},{"date":"2027-01-01","high":22,"low":12,"code":3},{"date":"2027-01-02","high":21,"low":11}]}""")
        val o=WeatherReading.outlook(hours,Units(false,false),false,java.time.LocalDateTime.parse("2027-01-01T18:30"))!!
        assertEquals(listOf("Now","7","8"),o.hours.map{it.label})
        assertEquals(listOf("Moon","Moon","Rain"),o.hours.map{it.sky})
        assertEquals(listOf("Today","Sat"),o.days.map{it.label})
        assertEquals(listOf("Cloudy",null),o.days.map{it.sky})
        assertNull(WeatherReading.outlook(JSONObject(),Units(false,false),false,java.time.LocalDateTime.now()))
    }

    @Test fun discoveryAndPreviewEdits(){
        assertEquals("2x2 clock",GalleryIndex.normalize("2 × 2 CLOCK"))
        val index=GalleryIndex.Cache().entries(StudioAppearance(null))
        assertEquals(321,index.size)
        assertTrue(index.values.all{entry->entry.tags.any{it in GalleryIndex.groups}})
        assertTrue(index.values.any{it.matches(listOf("wide","music"),GalleryQuery())})
        val player=StudioLibrary.designs.first{it.title=="Now playing"}.build()
        val edited=adjustedPreview(player,"#C0C0C0","Serif","Compact")
        assertEquals(player.layers.map{it.action},edited.layers.map{it.action})
        assertEquals("Serif",edited.layout.heading)
        assertEquals(1,edited.layout.horizontal)
        assertEquals(player,adjustedPreview(player,"","",""))
    }

    @Test fun adaptiveInsetsAndRefreshBoundaries(){
        val original=Preset(type="Custom",layout=LayoutStyle(horizontal=15,vertical=15,adaptive=true),
            layers=listOf(CanvasLayer.create("Clock")))
        val small=StudioParts.forSize(original,180,90)
        assertTrue(small.layout.vertical<15 && small.layout.horizontal<15)
        val manual=original.copy(layout=original.layout.copy(adaptive=false))
        assertEquals(manual.layout,StudioParts.forSize(manual,180,90).layout)
        val zone=java.time.ZoneOffset.UTC
        val start=java.time.Instant.parse("2026-01-01T08:40:00Z").toEpochMilli()
        val daily=original.copy(smart=SmartRule(mode="Daily light"))
        assertTrue(WidgetHealth.samePhase(daily,start,start+600000,zone))
        assertFalse(WidgetHealth.samePhase(daily,start,start+1200000,zone))
        assertFalse(WidgetHealth.localStatsOnly(daily))
        assertFalse(WidgetHealth.localStatsOnly(original.copy(layers=listOf(CanvasLayer.create("Weather")))))
        assertTrue(WidgetHealth.localStatsOnly(original.copy(layers=listOf(CanvasLayer.create("Battery")))))
    }

    @Test fun previousFinishMetadataFallsBackWithoutLosingWidgetContent(){
        val clock=StudioLibrary.designs.first{it.title=="Time / mono"}.build()
        for(style in QuickStyles.presets){
            val base=QuickStyles.apply(clock,style)
            val saved=base.json()
            saved.getJSONObject("finish").put("depth","Liquid glass").put("adaptiveCorners",true)
            assertEquals(Preset.parse(base.json()),Preset.parse(saved))
        }
    }

    @Test fun liveProjectionPreservesDashboardAndFallbacks(){
        val all=LiveGallery.designs.map{Preset.parse(it.build().json())}
        assertTrue(all.all{it.kit.home.live})
        assertFalse(HomeOptions.parse(JSONObject()).live)
        assertFalse(HomeOptions.parse(JSONObject()).stats)
        assertTrue(LiveMotion.low(20,false))
        assertFalse(LiveMotion.low(21,false))
        assertFalse(LiveMotion.low(10,true))
        val dash=all.last()
        val options=dash.layers.filter{it.kind=="System info"}.map{it.option}
        for(i in HomePanels.readings.indices){
            val projected=HomePanels.project(dash,mapOf(HomePanels.stats to i))
            val readings=projected.layers.filter{it.action==HomePanels.stats}
            assertEquals(2,readings.size)
            assertEquals(HomePanels.readings[(HomePanels.readings.indexOf(options.first())+i)%4],readings.first().option)
        }
        assertEquals(options,dash.layers.filter{it.kind=="System info"}.map{it.option})
        assertEquals("Daily light",all.first().smart.mode)
    }

    @Test fun lumenPreservesOriginalsAndResponsiveActions(){
        assertEquals(8,Lumen.designs.size)
        Lumen.designs.zip(Lumen.classics).forEach{(entry,classic)->
            val old=StudioLibrary.designs.single{it.title==classic}.build()
            val card=Preset.parse(entry.build().json())
            assertNotEquals(old.name,card.name)
            assertTrue(card.layers.all{it.wideBox!=null})
            for(width in listOf(240,440)){
                val layers=StudioParts.forWidth(card,width).layers
                if(classic=="Now playing")for(action in listOf("Previous","Play / pause","Next"))
                    assertEquals(action,layers.single{it.kind==action}.action)
                if(classic=="Weather station")assertEquals(3,layers.count{it.kind=="Weather" && it.action=="Refresh"})
                if(classic=="System monitor")assertEquals(3,layers.count{it.kind=="Ring" && it.value=="Halo"})
            }
        }
    }

    @Test fun nocturneKeepsItsLayoutsAndControls(){
        assertEquals(8,Nocturne.designs.size)
        for(design in Nocturne.designs){
            val raw=design.build()
            val card=Preset.parse(raw.json())
            assertEquals(raw.layers,card.layers)
            assertEquals(NocturneArt.surface,card.glassStyle)
            assertTrue(card.layers.all{it.wideBox!=null})
            for(width in listOf(180,440)){
                val layers=StudioParts.forWidth(card,width).layers
                assertTrue(design.title,layers.isNotEmpty())
                if(design.title=="Nocturne player")for(action in listOf("Previous","Play / pause","Next"))
                    assertEquals(action,layers.single{it.kind==action}.action)
            }
        }
        assertEquals("d",WidgetDetails.datePattern("Day"))
        assertEquals("EEE, MMM d",WidgetDetails.datePattern(""))
    }

    @Test fun shelfLeadsTheGalleryAndArchiveKeepsTheRest(){
        val all=StudioLibrary.designs
        val picks=GalleryShelf.picks
        assertEquals(picks.size,picks.toSet().size)
        assertEquals(emptyList<String>(),picks-all.map{it.title}.toSet())
        assertEquals(83,picks.size)
        fun view(category:String,searching:Boolean=false)=
            GalleryShelf.order(all).filter{GalleryShelf.shows(it,category,searching)}
        assertEquals(picks,view("All").map{it.title})
        assertEquals(all.toSet(),(view("All")+view(GalleryShelf.archive)).toSet())
        assertEquals(all.size,view("All").size+view(GalleryShelf.archive).size)
        assertEquals(all.size,view("All",true).size)
        assertEquals(all.size,view("Stealth").size)
        for(design in all.filter{it.title in GalleryShelf.opening}){
            val card=design.build()
            assertTrue(design.title,card.wideAt>0)
        }
        val index=GalleryIndex.Cache().entries(StudioAppearance(null))
        for(group in GalleryIndex.groups+GalleryIndex.functions)
            assertTrue(group,view("All").count{group in index.getValue(it).tags}>=5)
        val categories=all.map{it.category}.distinct()+GalleryShelf.archive
        val chips=GalleryShelf.chips(categories)
        assertTrue(chips.size<categories.size/2 && GalleryShelf.archive in chips)
        assertTrue(chips.containsAll(listOf("Nocturne","Signature","Lumen","Hi-Fi","OLED","Meridian","Fold Exclusive")))
    }

    @Test fun generatedCollectionsKeepLayersApart(){
        val cards=PremiumGallery.designs+PremiumGallery.additions+PremiumGallery.studio+PremiumGallery.edition
        val overlaps=mutableListOf<String>()
        for(design in cards.distinct())for(width in listOf(240,359,360,440)){
            val card=Preset.parse(design.build().json())
            // Shapes and edge-to-edge artwork sit behind the content on purpose.
            val layers=StudioParts.forWidth(card,width).layers.filter{it.kind!="Shape" && it.showWhen=="Always" &&
                !(it.kind=="Album art" && it.width>.9f && it.height>.9f)}
            layers.forEachIndexed{i,a->for(b in layers.drop(i+1))
                if(a.x+a.width>b.x+.001f && b.x+b.width>a.x+.001f && a.y+a.height>b.y+.001f && b.y+b.height>a.y+.001f)
                    overlaps+=design.title+" "+width+" "+a.kind+" / "+b.kind
            }
        }
        assertEquals(emptyList<String>(),overlaps)
    }

    @Test fun oneRowLayoutsStayInsideAndKeepControls(){
        val problems=mutableListOf<String>()
        for(design in StudioLibrary.designs){
            val card=Preset.parse(design.build().json())
            assertTrue(design.title,card.kit.home.strip && card.kit.home.landscape)
            for((width,height) in listOf(150 to 70,170 to 80,250 to 60,350 to 80,440 to 100,700 to 90)){
                val source=StudioParts.visible(StudioParts.swap(card),true,false)
                val row=Strip.arrange(source,width,height)?:continue
                assertEquals(design.title,row.layers.size,row.layers.map{it.id}.toSet().size)
                val known=source.layers.associateBy{it.id}
                for(l in row.layers){
                    assertEquals(design.title,known.getValue(l.id).action,l.action)
                    if(l.x< -.001f || l.y< -.001f || l.x+l.width>1.001f || l.y+l.height>1.001f || l.width<=0f || l.height<=0f)
                        problems+="${design.title} $width bounds ${l.kind}"
                }
                if(source.layers.any{it.kind=="Play / pause"})
                    assertTrue(design.title,row.layers.any{it.kind=="Play / pause"})
                val front=row.layers.filter{it.kind!="Shape" && !(it.width>.99f && it.height>.99f)}
                front.forEachIndexed{i,a->for(b in front.drop(i+1))
                    if(a.x+a.width>b.x+.002f && b.x+b.width>a.x+.002f && a.y+a.height>b.y+.002f && b.y+b.height>a.y+.002f)
                        problems+="${design.title} $width ${a.kind} / ${b.kind}"
                }
            }
        }
        assertEquals(emptyList<String>(),problems)
    }

    @Test fun shapeBasedLayoutsAreForNewWidgetsOnly(){
        val card=StudioLibrary.designs.first{it.title=="Now playing"}.build()
        val saved=card.copy(kit=card.kit.copy(home=HomeOptions()))
        assertEquals(StudioParts.forWidth(saved,350).layers.map{it.id},StudioParts.forSize(saved,350,80).layers.map{it.id})
        val plain=card.copy(kit=card.kit.copy(home=card.kit.home.copy(sizes="")))
        val wide=StudioParts.swap(plain).layers.first{it.kind=="Album art"}
        assertEquals(wide.width,StudioParts.forSize(plain,350,180).layers.first{it.kind=="Album art"}.width,.001f)
        assertFalse(Strip.fits(350,160))
        assertFalse(Strip.fits(80,80))
        assertTrue(Strip.fits(350,80))
        assertFalse(HomeOptions.parse(JSONObject()).strip)
        assertTrue(HomeOptions.parse(HomeOptions(strip=true).json()).strip)
        val month=StudioLibrary.designs.first{it.title=="Month at a glance"}.build()
        val older=month.copy(kit=month.kit.copy(home=month.kit.home.copy(sizes="")))
        assertEquals("Week strip",StudioParts.forSize(older,350,80).layers.single().option)
        assertEquals("Sunday grid",month.layers.single{it.displayOn!=SizeForms.EXTRA}.option)
    }

    @Test fun gallerySamplesFillDeviceReadings(){
        val p=Preset(type="Custom",layers=listOf(
            CanvasLayer(value="{battery}% battery"),
            CanvasLayer.create("Progress").copy(meter="storage")))
        val sample=GallerySamples.project(p)
        assertEquals("82% battery",Expressions.format(sample.layers.first().value,emptyMap(),emptyMap()))
        assertEquals("61",sample.layers.last().meter)
        assertEquals("{battery}% battery",p.layers.first().value)
    }

    @Test fun pairedTypeRoundTripsWithoutChangingContent(){
        val layout=LayoutStyle(heading="Serif",caption="Mono",weight=600,tracking=3)
        val copy=PersonalStyle.apply(PersonalStyle.encode(Preset(layout=layout)),Preset())
        assertEquals(layout,copy.layout)
        val layer=CanvasLayer(size=22,value="Title",fontFile="local.ttf")
        assertEquals("Serif",layout.typography(layer).font)
        assertEquals("Mono",layout.typography(layer.copy(size=14)).font)
        assertEquals(layer,LayoutStyle().typography(layer))
        assertEquals("local.ttf",layout.typography(layer.copy(kind="Clock")).fontFile)
        assertEquals("",LayoutStyle.parse(JSONObject().put("caption","unknown")).caption)
    }
    @Test fun independentScreenSpacingKeepsCoverAndLockedLayers(){
        val layers=listOf(.1f,.3f,.8f,.23f).mapIndexed{i,x->CanvasLayer(x=x,width=.1f,locked=i==3)}
        val base=Preset(wideAt=360,layers=layers)
        val ids=layers.map{it.id}.toSet()
        val wide=positionLayers(base,true,ids,true,"Space")!!
        assertEquals(.45f,wide.layers[1].wideBox!!.x,.001f)
        assertEquals(.3f,wide.layers[1].x,.001f)
        assertEquals(.23f,wide.layers.last().wideBox!!.x,.001f)
        assertEquals(0,wide.withFrame(false,LayoutStyle(horizontal=7)).wideLayout!!.horizontal)
        val snap=positionLayers(base,false,setOf(layers.first().id),true,"Center")!!
        assertEquals(.45f,snap.layers.first().x,.001f)
        assertEquals(.1f,snap.layers.first().wideBox!!.x,.001f)
    }

    @Test fun linkedFinishPreservesDesignAndCopyIsIndependent(){
        val month=StudioLibrary.designs.first{it.title=="Month at a glance"}.build()
        val source=QuickStyles.apply(Preset(),"Frost")
        val changed=InstalledWidgets.styled(source,month)
        assertEquals(source.glassStyle,changed.glassStyle)
        assertEquals(month.layers,changed.layers)
        assertEquals(month.layout,changed.layout)
        assertEquals(month.id,changed.id)
        assertTrue(InstalledWidgets.recommendation(month).startsWith("4 × 4"))
        val copy=InstalledWidgets.duplicate(month)
        assertNotEquals(month.id,copy.id)
        assertEquals(month,copy.copy(id=month.id,name=month.name))
    }

    @Test fun combinedGalleryFiltersRespectContentAndFinish(){
        val weather=StudioLibrary.designs.first{it.title=="Weather station"}.build()
        val query=GalleryQuery("Wide","Light","Weather","Translucent")
        val frost=QuickStyles.apply(weather,"Frost")
        assertTrue(query.accepts(true,frost))
        assertFalse(query.accepts(false,frost))
        assertFalse(query.accepts(true,QuickStyles.apply(weather,"Pure OLED")))
        assertFalse(query.accepts(true,frost.copy(layers=emptyList())))
        assertTrue(GalleryQuery(opacity="Transparent").accepts(false,QuickStyles.apply(weather,"Invisible")))
        assertTrue(GalleryQuery(look="OLED",opacity="Opaque").accepts(false,QuickStyles.apply(weather,"Pure OLED")))
        val all=StudioLibrary.designs.map{it.build()}
        assertEquals(321,all.size)
        for(look in listOf("Textured","Reflective","OLED"))
            assertTrue(all.any{GalleryQuery(look=look).accepts(true,it)})
        assertTrue(all.any{GalleryQuery(opacity="Translucent").accepts(true,it)})
    }

    @Test fun frameSettingsRoundTripWithoutChangingLayers(){
        val layer=CanvasLayer.create("Text").copy(x=.08f,y=.07f,width=.84f,height=.86f,size=14)
        val base=Preset(type="Custom",layers=listOf(layer),wideLayout=LayoutStyle(icons=73))
        val spaced=FrameStyle.density(base,"Spacious")
        assertEquals(8,spaced.wideLayout?.horizontal)
        assertEquals(73,spaced.wideLayout?.icons)
        val pill=FrameStyle.corner(FrameStyle.spacing(spaced){it.copy(edge=true)},"Pill")
        val loaded=Preset.parse(pill.json())
        assertTrue(loaded.finish.pill && loaded.layout.edge && loaded.layout.readable)
        val view=StudioParts.forSize(loaded,240,180)
        assertTrue(view.layout.horizontal<0 && view.layout.vertical<0)
        assertTrue(view.layers.single().size>layer.size)
        assertEquals(8,loaded.layout.horizontal)
        assertEquals(base.layers,pill.layers)
        assertFalse(FrameStyle.corner(loaded,"Sharp").finish.pill)
        assertFalse(LayoutStyle.parse(JSONObject()).readable)
        assertFalse(GlassFinish.parse(JSONObject()).pill)
    }

    @Test fun matchingSetsUseFourIndependentDesigns(){
        for((name,style) in HomeCollection.collections){
            val set=HomeCollection.matching("Desk",name)
            assertEquals(4,set.map{it.id}.distinct().size)
            assertTrue(set.all{it.glassStyle==style.finish && it.folder=="Desk"})
            assertTrue(set.last().layers.any{it.kind=="Battery"})
            assertEquals(4,set.map{it.name}.distinct().size)
        }
    }

    @Test fun scheduledStylesAndCalendarSwitch(){
        val rule=SmartRule(mode="Saved styles",start=20,end=6,dayLook="Winter",nightLook="Smoke")
        assertEquals(rule,SmartRule.parse(rule.json()))
        assertEquals("Smoke",SmartRules.scheduledLook(rule,20))
        assertEquals("Smoke",SmartRules.scheduledLook(rule,5))
        assertEquals("Winter",SmartRules.scheduledLook(rule,6))
        val p=Preset(type="Custom",smart=rule,layers=listOf(CanvasLayer.create("Clock")))
        assertEquals(SmartRule(),StudioArchive.shareCopy(p).smart)
        val zone=java.time.ZoneOffset.UTC
        val before=java.time.Instant.parse("2026-12-22T19:40:00Z").toEpochMilli()
        assertTrue(WidgetHealth.samePhase(p,before,before+600000,zone))
        assertFalse(WidgetHealth.samePhase(p,before,before+1200000,zone))
        assertFalse(WidgetHealth.samePhase(p.copy(layers=listOf(CanvasLayer.create("Weather"))),before,before+600000,zone))
        val calendar=p.copy(layers=listOf(CanvasLayer.create("Calendar").copy(option="Agenda switch",action="Toggle details")))
        assertEquals("Sunday grid",StudioParts.forWidth(calendar,300).layers.single().option)
        assertEquals("Week agenda",StudioParts.forWidth(calendar,300,true).layers.single().option)
        assertEquals("Smoke",SmartRules.wallpaper(p,16).glassStyle)
        assertEquals("Frost",SmartRules.wallpaper(p,220).glassStyle)
        assertEquals(p.layers,SmartRules.wallpaper(p,220).layers)
    }

    @Test fun randomizedLooksPreserveContentAndStayWithinSliderRanges(){
        var current=Preset(name="Desk",layers=listOf(CanvasLayer.create("Text").copy(value="Keep me")))
        val rng=kotlin.random.Random(42)
        repeat(100){
            val next=randomLook(current,rng)
            assertNotEquals(current.glassStyle,next.glassStyle)
            assertEquals(current.layers,next.layers)
            assertEquals(current.id,next.id)
            assertEquals(current.layout,next.layout)
            assertTrue(listOf(next.highlight,next.innerShade,next.frost,next.opacity,next.edgeGlow).all{it in 0..100})
            current=next
        }
    }

    @Test fun shallowGalleryReflowPreservesEdgesAndSavedPositions(){
        val row=CanvasLayer.create("Text").copy(y=.08f,height=.84f)
        val saved=Preset(layers=listOf(row))
        assertEquals(row,StudioParts.forSize(saved,400,100).layers.single())
        val gallery=saved.copy(layout=LayoutStyle(adaptive=true))
        assertTrue(LayoutStyle.parse(gallery.layout.json()).adaptive)
        val fit=StudioParts.forSize(gallery,400,100).layers.single()
        assertEquals(.05f,fit.y,.001f)
        assertEquals(.95f,fit.y+fit.height,.001f)
        assertEquals(row,StudioParts.forSize(gallery,400,200).layers.single())
        val edge=row.copy(y=0f,height=1f)
        val full=gallery.copy(layers=listOf(row,edge))
        assertEquals(full.layers,StudioParts.forSize(full,400,100).layers)
    }

    @Test fun redesignTimeCalculations(){
        val start=java.time.LocalDate.of(2026,12,1)
        val end=start.plusDays(10)
        assertEquals(0f,EditionArt.progress(start,end,start),.001f)
        assertEquals(.5f,EditionArt.progress(start,end,start.plusDays(5)),.001f)
        assertEquals(1f,EditionArt.progress(start,end,end.plusDays(1)),.001f)
        assertEquals(1f,EditionArt.progress(end,end,end),.001f)
        val instant=java.time.Instant.parse("2026-12-23T16:08:00Z")
        val chicago=java.time.ZoneId.of("America/Chicago")
        assertEquals("+6 h",EditionArt.offset(instant,java.time.ZoneId.of("Europe/London"),chicago))
        assertTrue(EditionArt.offset(instant,java.time.ZoneId.of("Asia/Tokyo"),chicago).startsWith("+15 h · "))
        assertEquals("+11:30 h",EditionArt.offset(instant,java.time.ZoneId.of("Asia/Kolkata"),chicago))
        val window=SolarWindow("06:00","18:00",java.time.LocalTime.NOON,"Full moon")
        assertEquals(.5f,window.fraction!!,.001f)
        assertNull(window.copy(local=java.time.LocalTime.MIDNIGHT).fraction)
        assertNull(window.copy(rise="—").fraction)
    }

    @Test fun refreshedLayoutsPersist(){
        fun load(name:String)=Preset.parse(StudioLibrary.designs.single{it.title==name}.build().json())
        assertEquals("",load("Photo frame").layers.first().option)
        assertEquals("",load("Photo mosaic").layers.single().option)
        assertEquals("Sunday grid",load("Month at a glance").layers.single{it.displayOn!=SizeForms.EXTRA}.option)
        assertTrue(load("Room dashboard").layers.all{it.shapeStyle=="Row"})
        assertTrue(load("Vinyl player").layers.any{it.option=="Tonearm" && it.spin})
        assertEquals(3,load("Across the world").layers.count{it.kind=="World clock"})
        assertTrue(WidgetHealth.periodic(load("Across the world")))
        val timer=load("Until then").layers.single{it.kind=="Countdown"}
        assertTrue(timer.countdownStart.isNotBlank())
        assertFalse(Expressions.active(timer))
        assertEquals(timer.countdownStart,timer.withTarget(timer.value).countdownStart)
    }

    @Test fun refinedWidgetsKeepLiveSourcesAndSeparateWidths(){
        fun load(name:String)=Preset.parse(StudioLibrary.designs.single{it.title==name}.build().json())
        val clock=load("Time / mono")
        assertEquals(listOf("EEEE","MMM d"),clock.layers.filter{it.kind=="Date"}.map{WidgetDetails.datePattern(it.option)})
        assertEquals("EEE, MMM d",WidgetDetails.datePattern(""))
        val weather=load("Weather station")
        assertEquals(listOf("Condition","Temperature","Condition","Humidity","Hourly"),weather.layers.filter{it.displayOn!=SizeForms.EXTRA}.map{it.option})
        val monitor=load("System monitor")
        assertEquals(listOf("{battery}%","{ram}%","{storage}%"),monitor.layers.filter{it.kind=="Text" && "{" in it.value && it.displayOn!=SizeForms.EXTRA}.map{it.value})
        for(card in listOf(clock,weather,monitor)){
            val cover=StudioParts.forWidth(card,240).layers
            val wide=StudioParts.forWidth(card,440).layers
            assertTrue(card.name,wide.map{it.id}.containsAll(cover.map{it.id}))
            assertNotEquals(cover,wide)
            for(layout in listOf(cover,wide))layout.forEachIndexed{i,a->
                for(b in layout.drop(i+1)){
                    assertTrue(card.name,a.x+a.width<=b.x || b.x+b.width<=a.x ||
                        a.y+a.height<=b.y || b.y+b.height<=a.y)
                }
            }
            for(l in cover+wide){
                assertTrue(l.x>=0 && l.y>=0 && l.x+l.width<=1.001f && l.y+l.height<=1.001f)
            }
        }
    }

    @Test fun responsivePanelsAndHomeSet(){
        val set=HomeCollection.create("Daylight","Crystal")
        assertEquals(HomeCollection.titles,set.map{it.name})
        assertEquals(5,set.distinctBy{it.id}.size)
        assertTrue(set.all{it.folder=="Daylight" && it.glassStyle=="Crystal"})
        val clock=set.first()
        val home=HomeOptions(agenda=true,wideStyle="Frost",landscape=true,threshold=25,hours=listOf(5,8,16,21))
        val p=Preset.parse(clock.copy(kit=clock.kit.copy(home=home)).json())
        assertEquals(home,p.kit.home)
        assertEquals(HomeOptions(),Kit.parse(JSONObject()).home)
        assertEquals("Crystal",StudioParts.forSize(p,260,220).glassStyle)
        assertEquals("Frost",StudioParts.forSize(p,260,120).glassStyle)
        assertEquals("Frost",StudioParts.forSize(p,440,210).glassStyle)
        assertTrue(HomePanels.project(p,mapOf(HomePanels.events to 1)).layers.any{it.kind=="Agenda"})
        assertTrue(HomePanels.project(clock,mapOf(HomePanels.events to 1)).layers.none{it.kind=="Agenda"})
        val weather=set[1]
        val player=set[2]
        for(w in listOf(240,440)){
            for(step in 0..2){
                val forecast=HomePanels.project(StudioParts.forWidth(weather,w),mapOf(HomePanels.weather to step))
                assertEquals(listOf("Temperature","Hourly","Seven days")[step],forecast.layers.first{it.action==HomePanels.weather}.option)
                val media=HomePanels.project(StudioParts.forWidth(player,w),mapOf(HomePanels.art to step))
                assertEquals(listOf("Vinyl","Sleeve","Mirror")[step],media.layers.first{it.action==HomePanels.art}.option)
                assertEquals(3,media.layers.count{it.kind in listOf("Next","Previous","Play / pause")})
            }
        }
        val custom=CanvasLayer.create("Clock").copy(action="Open app")
        assertNull(HomePanels.action(custom))
    }

    @Test fun stackPriorityScheduleAndOverrides(){
        val kit=Kit(mode="Adaptive",home=HomeOptions(threshold=25,hours=listOf(5,8,16,21)))
        fun index(charge:Boolean,battery:Int,playing:Boolean,last:Long=0)=
            StackEngine.index(kit,4,1000000,last,0,13,playing,battery,charge)
        assertEquals(1,index(true,20,true))
        assertEquals(2,index(false,25,true))
        assertEquals(3,index(false,26,true))
        assertEquals(0,index(false,26,false))
        assertEquals(0,index(true,20,true,999999))
        assertEquals(1,index(true,20,true,100000))
        val root=Preset()
        val music=Preset()
        val slots=listOf(null,null,music)
        assertEquals(0,StackEngine.rolePage(slots,listOf(root,music),1))
        assertEquals(1,StackEngine.rolePage(slots,listOf(root,music),3))
        val daily=kit.copy(mode="Daily modes")
        assertEquals(listOf(3,0,1,2,3),listOf(4,5,8,16,21).map{StackEngine.index(daily,4,1,0,0,it,false,100)})
        assertEquals(1,StackEngine.index(kit.copy(mode="Interval",minutes=37),4,37*60000L,0,0,12,false,100))
        assertEquals(HomeOptions().hours,HomeOptions.parse(JSONObject().put("hours",org.json.JSONArray(listOf(5,5,16,22)))).hours)
    }

    @Test fun artworkDetailsStayOptionalAndRoundTrip(){
        val p=StudioLibrary.designs.first{it.title=="Turntable"}.build()
        val panel=PlaybackStyle.flip(p,true)
        assertTrue(panel.kit.flipCover)
        assertEquals(p,PlaybackStyle.flip(panel,false))
        val restored=Preset.parse(panel.copy(kit=panel.kit.copy(albumGlow=true)).json())
        assertTrue(restored.kit.albumGlow)
        for(width in listOf(220,460)){
            val cover=StudioParts.forWidth(restored,width,false)
            val details=StudioParts.forWidth(restored,width,true)
            assertEquals(cover.layers.map{it.id},details.layers.map{it.id})
            assertEquals(1,details.layers.count{it.option=="Track details"})
            assertFalse(cover.layers.any{it.option=="Track details"})
            assertEquals(cover.layers.filter{it.kind!="Album art"},details.layers.filter{it.kind!="Album art"})
        }
        val preexisting=panel.copy(kit=p.kit)
        assertEquals(preexisting,PlaybackStyle.flip(preexisting,true))
        assertFalse(StudioParts.forWidth(preexisting,440,true).layers.any{it.option=="Track details"})
        assertEquals("Dawn / dusk",SmartRule.parse(SmartRule(mode="Dawn / dusk").json()).mode)
        val onlyCover=panel.copy(layers=panel.layers.filter{it.kind=="Album art"})
        assertFalse(WidgetHealth.needsProgress(onlyCover,false))
        assertTrue(WidgetHealth.needsProgress(onlyCover,true))
    }

    @Test fun intensityContrastAndSnap(){
        val p=QuickStyles.apply(Preset(),"Frost")
        val tuned=p.copy(finish=p.finish.copy(intensity=22,contrast=true))
        assertEquals(tuned.finish,Preset.parse(tuned.json()).finish)
        assertEquals(tuned.finish,PersonalStyle.apply(PersonalStyle.encode(tuned),Preset()).finish)
        assertTrue(BlackStyle.darkInk(tuned,240))
        assertFalse(BlackStyle.darkInk(tuned,20))
        assertTrue(BlackStyle.darkInk(p,20))
        assertEquals(100,GlassFinish.parse(JSONObject()).intensity)
        val boxes=listOf(.1f,.28f).map{CanvasLayer.create("Shape").copy(x=it,width=.1f,y=it,height=.1f)}
        for(horizontal in listOf(false,true)){
            assertEquals(.36f,CanvasGeometry.moveAxis(.357f,.1f,.2f,10,boxes,horizontal,.01f),.0001f)
        }
    }

    @Test fun stylePresetsPreserveDesignsAndRoundTrip(){
        assertEquals(10,QuickStyles.presets.distinct().size)
        for(design in StudioLibrary.designs){
            val original=design.build()
            for(style in QuickStyles.presets){
                val p=QuickStyles.apply(original,style)
                assertEquals(original,QuickStyles.resetSurface(p,original))
                assertEquals(p,QuickStyles.apply(p,style))
                assertEquals(p.glassStyle,Preset.parse(p.json()).glassStyle)
                assertEquals(p.glassStyle,PersonalStyle.apply(PersonalStyle.encode(p),original).glassStyle)
                assertEquals(style,SmartRule.parse(SmartRule(mode="Time range",style=style).json()).style)
                assertEquals(p.layers.map{it.id},BlackStyle.display(p).layers.map{it.id})
            }
        }
        val original=Preset()
        for(style in QuickStyles.presets){
            val p=QuickStyles.apply(original,style)
            val gray=BlackStyle.display(p).color.substring(1,3).toInt(16)
            assertEquals(style in listOf("Frost","Silver"),gray<80)
        }
    }

    @Test fun galleryPresentationAndSampleIsolation(){
        StudioLibrary.designs.forEach { d->
            val p=d.build()
            val original=p.json().toString()
            assertTrue(d.title,p.wideAt>0)
            for(width in listOf(180,240,360,440,560)){
                val visible=StudioParts.forWidth(p,width)
                val sample=GallerySamples.project(visible)
                assertEquals(visible.layers.map{it.id},sample.layers.map{it.id})
                assertTrue(d.title,sample.layers.all{it.x>=0 && it.y>=0 && it.x+it.width<=1.001f && it.y+it.height<=1.001f})
            }
            assertEquals(original,p.json().toString())
        }
    }

    @Test fun editionAndDayModes(){
        assertEquals(50,PremiumGallery.edition.size)
        PremiumGallery.editionGroups.forEach { group->
            val items=StudioBundle.build(group,false)
            assertEquals(6,items.size)
            if(group in listOf("Plexamp","Spotify")) assertTrue(items.all{it.kit.player==group})
        }
        assertEquals(listOf(3,0,1,2,3),listOf(5,6,9,17,22).map{StackEngine.dayPeriod(it)})
        val shape=CanvasLayer.create("Shape").copy(shapeStyle="Custom",value="1,1;90,50;1,100")
        assertEquals(shape.shapeStyle,CanvasLayer.parse(shape.json()).shapeStyle)
        assertEquals(3,Contour.vertices(shape.value+";invalid;200,0").size)
    }
    @Test fun qrAndHabitProgress(){
        val day=java.time.LocalDate.now().toString()
        val task=CanvasLayer.create("Checklist").copy(option="Daily habit",habitDay=day,value="[x] Walk\n[ ] Read")
        val p=Preset(type="Custom",layers=listOf(task,CanvasLayer.create("Button").copy(url="https://example.org",action="Open URL")))
        val copy=DesignCode.decode(DesignCode.encode(p))
        assertEquals(.5f,copy.habitProgress(),.001f)
        assertEquals("",copy.layers.last().url)
        assertNotEquals(task.id,copy.layers.first().id)
        assertTrue(runCatching{DesignCode.encode(p.copy(photo="sample.jpg"))}.isFailure)
        assertTrue(runCatching{DesignCode.decode("invalid")}.isFailure)
    }

    @Test fun signatureSurvivesRoundTripAndFoldChanges(){
        assertEquals(8,Signature.designs.size)
        for(design in Signature.designs){
            val raw=design.build()
            val restored=Preset.parse(raw.json())
            assertEquals(raw.layers,restored.layers)
            val compact=StudioParts.forWidth(restored,240)
            val wide=StudioParts.forWidth(restored,440)
            if(design.title=="Day view"){
                assertTrue(compact.layers.none{it.kind=="Agenda" || it.kind=="Weather"})
                assertTrue(wide.layers.any{it.kind=="Agenda"})
                assertTrue(wide.layers.any{it.kind=="Weather"})
            }
            for(style in QuickStyles.presets)assertEquals(raw.layers.size,QuickStyles.apply(raw,style).layers.size)
        }
    }

    @Test fun newCollectionsAndIndependentContent() {
        assertEquals(321,StudioLibrary.designs.distinctBy{it.title}.size)
        assertEquals(30,PremiumGallery.additions.size)
        assertEquals(40,PremiumGallery.studio.size)
        PremiumGallery.studioGroups.forEach{assertEquals(6,StudioBundle.build(it,false).size)}
        PremiumGallery.studio.forEach { card ->
            val p=Preset.parse(card.build().json())
            for(width in listOf(260,540))for(expanded in listOf(true,false)){
                val layers=StudioParts.forWidth(p,width,expanded).layers
                assertTrue(card.title,layers.isNotEmpty())
                assertTrue(card.title,layers.all{it.x>=0 && it.y>=0 && it.x+it.width<=1.001f && it.y+it.height<=1.001f})
            }
        }
        PremiumGallery.newGroups.forEach { group ->
            assertEquals(6,StudioBundle.build(group,false).size)
            assertEquals(5,StudioBundle.build(group,true).first().kit.pages.size)
        }
        val shared=CanvasLayer.create("Text").copy(value="Cover")
        val split=StudioParts.separate(Preset(type="Custom",wideAt=360,layers=listOf(shared)))
        val saved=Preset.parse(split.copy(layers=split.layers.map {
            if(it.displayOn=="Unfolded")it.copy(value="Wide") else it
        }).json())
        assertEquals(shared.id,StudioParts.forWidth(saved,359).layers.single().id)
        assertEquals("Cover",StudioParts.forWidth(saved,359).layers.single().value)
        assertEquals("Wide",StudioParts.forWidth(saved,360).layers.single().value)
        assertNotEquals(shared.id,StudioParts.forWidth(saved,360).layers.single().id)
    }

    @Test fun oledAndLauncherGrids() {
        assertEquals(6,OledGallery.designs.size)
        val weekly=OledGallery.designs.single { it.title=="Week ahead" }.build()
        val copy=Preset.parse(weekly.json())
        for (width in listOf(220,440)) {
            assertEquals("Hourly",StudioParts.forWidth(copy,width).layers.single().option)
            assertEquals("Seven days",StudioParts.forWidth(copy,width,true).layers.single().option)
        }
        val capsule=OledGallery.designs.single { it.title=="Pulse capsule" }.build()
        assertTrue(capsule.hasCapsule())
        assertTrue(Weather.locations(capsule).isEmpty())
        assertEquals(135,Preset.parse(capsule.json()).layers.single().lineHeight)
        assertEquals("Wi-Fi",SmartRule.parse(SmartRule(mode="Wi-Fi").json()).mode)
        val first=Placement("a",0,0,2,2)
        assertFalse(Placement("b",1,1,2,2).fits(4,listOf(first)))
        assertTrue(Placement("b",2,0,2,2).fits(4,listOf(first)))
        assertFalse(Placement("b",3,0,2,2).fits(4,listOf(first)))
    }

    @Test fun linkedStylesAndInstalledCopiesKeepLocalData() {
        val base = CanvasLayer.create("Checklist").copy(value="[ ] Read",color="#112233")
        val component = Preset(type="Custom",folder="Components",layers=listOf(base))
        val local = base.copy(id="instance",componentId=component.id,componentLayer=base.id,
            color="#FFFFFF",x=.15f,action="Open URL",url="https://example.org",value="[x] Read")
        val copy = Preset(type="Custom",layers=listOf(local),folder="Home",name="Zulu")
        val styled = StudioParts.syncStyles(Preset.parse(copy.json()),component)
        assertEquals(local.copy(color=base.color),styled.layers.single())
        assertEquals("",StudioArchive.shareCopy(copy).layers.single().componentId)
        val saved = styled.copy(layers=listOf(local.copy(value="[ ] Read",action="None",url="",size=36)))
        assertEquals(local.copy(size=36), updateCopy(saved,copy).layers.single())
        val all = listOf(copy,component.copy(name="Alpha"))
        assertEquals(copy,libraryResults(all,null,"hOmE","Recent").single())
        assertEquals("Alpha",libraryResults(all,null,"custom","Name").first().name)
        assertTrue(libraryResults(all,"Home","Alpha","Type").isEmpty())
    }

    @Test fun libraryFiltersSearchesAndSorts(){
        fun design(name:String,folder:String,vararg kinds:String)=
            Preset(name=name,type="Custom",folder=folder,layers=kinds.map{CanvasLayer.create(it)})
        val sky=design("Sky","Home","Weather")
        val player=design("Player","","Track title")
        val desk=design("desk","Work","Clock","Weather")
        val all=listOf(sky,player,desk)
        fun find(query:String,sort:String="Recent")=LibraryFilter(query=query,sort=sort).results(all)
        assertEquals(listOf(desk,player,sky),find(""))
        // Words can match different fields, and what a design shows counts too.
        assertEquals(listOf(desk),find(" weather  work "))
        assertEquals(listOf(player),find("music"))
        assertEquals(listOf(desk,player,sky),find("","Name"))
        assertEquals(listOf(sky,desk,player),find("","Folder"))
        assertEquals(LibraryFilter(sort="Name"),LibraryFilter("Gone",sort="Name",page=2).within(all))
        assertEquals(LibraryFilter("Home",page=2),LibraryFilter("Home",page=2).within(all))
        assertEquals("Home",folderNamed(" hOME ",all))
        assertEquals("New",folderNamed("New ",all))
        assertEquals("",folderNamed("  ",all))
    }

    @Test fun packsKeepInnerLinksAndDropPrivateOnes(){
        val page=Preset(name="Page",folder="Home")
        val root=Preset(name="Root",folder="Home",kit=Kit(pages=listOf(page.id,"missing")),
            smart=SmartRule(mode="Charging",alternate=page.id,dayLook="Mine"))
        val styled=Preset(name="Styled",smart=SmartRule(mode="Saved styles",dayLook="Mine",nightLook="Other"))
        val pack=StudioArchive.packCopies(listOf(page,root,styled),folders=true)
        assertEquals(listOf(page.id),pack[1].kit.pages)
        assertEquals(page.id,pack[1].smart.alternate)
        assertEquals("",pack[1].smart.dayLook)
        assertEquals("Home",pack[1].folder)
        assertEquals(SmartRule(),pack[2].smart)
        assertTrue(StudioArchive.packCopies(listOf(page),folders=false).all{it.folder.isEmpty()})
    }

    @Test fun editionSetsFitBothScreens(){
        assertEquals(listOf(6,6),BlackEdition.designs.groupBy{it.category}.values.map{it.size})
        for(card in BlackEdition.designs){
            val p=Preset.parse(card.build().json())
            assertTrue(p.layers.all{it.wideBox!=null})
            for(width in listOf(180,280,359,360,440,600)){
                val layers=StudioParts.forWidth(p,width).layers.filter{it.kind!="Shape"}
                for((i,a) in layers.withIndex()){
                    assertTrue(card.title,a.x>=0 && a.y>=0 && a.x+a.width<=1.001f && a.y+a.height<=1.001f)
                    for(b in layers.drop(i+1)){
                        assertTrue(card.title+" "+a.kind+" "+b.kind,a.x+a.width<=b.x+.001f ||
                            b.x+b.width<=a.x+.001f || a.y+a.height<=b.y+.001f || b.y+b.height<=a.y+.001f)
                    }
                }
            }
        }
    }

    @Test fun interactiveDecksAndFocusRoundTrip(){
        for(card in InteractiveCards.designs){
            val p=Preset.parse(card.build().json())
            for(width in listOf(240,440)){
                val small=StudioParts.forWidth(p,width,false)
                val large=StudioParts.forWidth(p,width,true)
                for(layout in listOf(small,large)){
                    assertEquals(1,layout.layers.count{it.action=="Toggle details"})
                    assertTrue(layout.layers.all{it.x+it.width<=1.001f && it.y+it.height<=1.001f})
                }
                if(card.category=="Hi-Fi"){
                    assertTrue(WidgetHealth.needsProgress(small))
                    assertEquals(3,large.layers.count{it.action in PlayerTools.modes})
                    assertFalse(small.layers.any{it.action in PlayerTools.modes})
                    assertTrue(small.layers.any{it.value=="{elapsed}"})
                    assertTrue(large.layers.any{it.action=="Play / pause"})
                    assertEquals(width>=360,large.layers.any{it.option in listOf("Deck","Tape")})
                }else{
                    val habit=small.layers.single{it.daily()}
                    assertFalse(WidgetInteraction.active(habit,true))
                    assertTrue(WidgetInteraction.active(habit,false))
                    assertEquals(listOf(5,15,25),large.layers.mapNotNull{PlayerTools.timers[it.action]})
                }
            }
        }
    }
    @Test fun modesAndResetsAreConservative(){
        assertTrue(PlayerTools.matches("Shuffle","player.action.TOGGLE_SHUFFLE","Mix"))
        assertTrue(PlayerTools.matches("Repeat","mode","Repeat"))
        assertFalse(PlayerTools.matches("Favorite","player.like","Remove from favorites"))
        assertFalse(PlayerTools.matches("Favorite","dislike","Dislike"))
        assertFalse(PlayerTools.matches("Repeat","repeat_playlist_later","More"))
        val rows="[x] one\n\ntwo\n3\n4\n5\n6\n7\n8\n[x] extra"
        assertEquals(rows.replace("[x] one","[ ] one"),UtilityElements.resetVisible(rows))
    }

    @Test fun oldPresetDefaultsAreCompatible(){
        val p=Preset.parse(JSONObject("""{"name":"Old clock","type":"Clock"}"""))
        assertEquals("Clock",p.type);assertEquals("Glass",p.glassStyle)
        assertTrue(p.layers.isEmpty());assertEquals(300,p.canvasWidth)
    }
    @Test fun newVisualSettingsRoundTrip(){
        val l=CanvasLayer.create("Progress").copy(rotation=35,shadow=7,progressStyle="Segments",stroke=9,accent=true)
        val p=Preset(type="Custom",folder="Music",glassStyle="Gradient",gradientStart="#101020",gradientEnd="#222222",gradientAngle=80,canvasWidth=400,canvasHeight=160,layers=listOf(l))
        val out=Preset.parse(JSONObject(p.json().toString()))
        assertEquals(p,out)
    }
    @Test fun layerBoundsAreClamped(){
        val p=CanvasLayer.parse(JSONObject("""{"x":0.9,"y":-4,"width":0.4,"height":3,"rotation":999,"shadow":-2}"""))
        assertEquals(.6f,p.x,.0001f);assertEquals(0f,p.y,.0001f);assertEquals(1f,p.height,.0001f);assertEquals(180,p.rotation);assertEquals(0,p.shadow)
    }
    @Test fun importedPathsCannotEscapePrivateDirectory(){
        val l=CanvasLayer.parse(JSONObject("""{"photo":"../secret.jpg","fontFile":"../key.font","iconFile":"/tmp/icon.png","photos":["../file.jpg","abc-def.jpg"]}"""))
        assertEquals("",l.photo);assertEquals("",l.fontFile);assertEquals("",l.iconFile);assertEquals(listOf("abc-def.jpg"),l.photos)
    }
    @Test fun shareRemovesLocationAndSmartHomeActions(){
        val p=Preset(type="Custom",folder="Private",layers=listOf(CanvasLayer.create("Weather").copy(latitude="41",longitude="-87"),CanvasLayer.create("HA control").copy(value="light.kitchen"),CanvasLayer.create("Text").copy(action="Open URL",url="https://example.com")))
        val shared=StudioArchive.shareCopy(p)
        assertEquals("",shared.folder);assertEquals("",shared.layers[0].latitude);assertEquals("",shared.layers[1].value);assertEquals("None",shared.layers[1].action);assertEquals("",shared.layers[2].url)
    }
    @Test fun templatesFitAndHaveUniqueLayers(){
        StudioLibrary.designs.forEach{design->val p=design.build();assertEquals("Custom",p.type);assertTrue(p.layers.size in 1..24);assertEquals(p.layers.size,p.layers.map{it.id}.distinct().size);p.layers.forEach{l->assertTrue(l.x>=0f&&l.y>=0f&&l.x+l.width<=1.00001f&&l.y+l.height<=1.00001f)}}
    }

    @Test fun advancedVisualSettingsRoundTrip(){
        val l=CanvasLayer.create("Shape").copy(shapeStyle="Diamond",mask="Circle",cropZoom=175,cropX=-22,cropY=30,fillEnd="#557799",outline=4,outlineColor="#123456",glow=9,iconTint=true,iconBackground=true,glyph="Music",spin=true)
        val p=Preset(type="Custom",highlight=40,frost=18,innerShade=30,edgeGlow=65,glowColor="#6F9ACC",layers=listOf(l))
        assertEquals(p,Preset.parse(JSONObject(p.json().toString())))
    }
    @Test fun animatedAssetPathsAndCropValuesAreValidated(){
        val l=CanvasLayer.parse(JSONObject("""{"kind":"GIF","gifFile":"../private.gif","cropZoom":700,"cropX":-400,"mask":"unknown","outline":99}"""))
        assertEquals("GIF",l.kind);assertEquals("",l.gifFile);assertEquals(250,l.cropZoom);assertEquals(-100,l.cropX);assertEquals("Rounded",l.mask);assertEquals(12,l.outline)
        val valid=CanvasLayer.create("GIF").copy(gifFile="abc-def.gif")
        assertEquals(valid,CanvasLayer.parse(JSONObject(valid.json().toString())))
    }

    @Test fun quickStylesPreserveDesignContent(){
        val l=CanvasLayer.create("Text").copy(value="Keep this",rotation=20)
        val original=Preset(type="Custom",name="My design",folder="Favorites",layers=listOf(l))
        QuickStyles.names.forEach{style->val styled=QuickStyles.apply(original,style);assertEquals(original.id,styled.id);assertEquals(original.layers,styled.layers);assertEquals(original.folder,styled.folder);assertEquals(original.name,styled.name)}
        val colored=QuickStyles.color(original,"#A9C7F3")
        assertEquals(l.copy(color="#A9C7F3"),colored.layers.first())
        assertEquals(original.id,colored.id)
    }

    @Test fun resizePreservesOppositeCornerAndClamps(){
        val l=CanvasLayer.create("Text").copy(x=.2f,y=.2f,width=.4f,height=.4f)
        val result=CanvasGeometry.resize(l,-.1f,-.1f,true,true,false)
        assertEquals(.1f,result.x,.001f);assertEquals(.1f,result.y,.001f)
        assertEquals(.6f,result.x+result.width,.001f);assertEquals(.6f,result.y+result.height,.001f)
        val clamped=CanvasGeometry.resize(l,2f,2f,false,false,true)
        assertEquals(1f,clamped.x+clamped.width,.001f);assertEquals(1f,clamped.y+clamped.height,.001f)
    }
    @Test fun pasteStylePreservesContentAndGeometry(){
        val l=CanvasLayer.create("Text").copy(value="Keep me",x=.2f,y=.2f,action="Open URL",url="https://example.com")
        val source=CanvasLayer.create("Shape").copy(color="#123456",glow=12)
        val result=CanvasGeometry.pasteStyle(l,source)
        assertEquals(l.copy(color=source.color,glow=12),result)
    }
    @Test fun pasteStyleKeepsShadowDirectionAndGlowTone(){
        val source=CanvasLayer.create("Text").copy(shadow=6,shadowX=-9,shadowY=3,glow=8,glowInk="#AAAAAA")
        val result=CanvasGeometry.pasteStyle(CanvasLayer.create("Text"),source)
        assertEquals(listOf(-9,3),listOf(result.shadowX,result.shadowY))
        assertEquals("#AAAAAA",result.glowInk)
    }
    @Test fun quickChangesUndoTogetherAndUndoStartsAFreshStep(){
        fun at(name:String)=Preset(id="one",name=name) to false
        val timeline=CanvasTimeline()
        timeline.touch(at("a"),5000);timeline.touch(at("ab"),5300);timeline.touch(at("abc"),5900)
        assertEquals(listOf("a"),timeline.past.map{it.first.name})
        timeline.touch(at("abcd"),9000)
        assertEquals(listOf("a","abcd"),timeline.past.map{it.first.name})
        timeline.future=listOf(at("later"))
        timeline.settle()
        timeline.touch(at("abcde"),9100)
        assertTrue(timeline.future.isEmpty())
        assertEquals(3,timeline.past.size)
    }
    @Test fun allDayEventsKeepTheirCalendarDay(){
        val day=java.time.LocalDate.of(2027,1,1)
        fun utc(d:java.time.LocalDate)=d.atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
        for(offset in listOf(-10,0,13)){
            val range=UtilityElements.days(utc(day),utc(day.plusDays(1)),true,java.time.ZoneOffset.ofHours(offset))
            assertEquals(day..day,range)
        }
        assertEquals(day..day.plusDays(2),UtilityElements.days(utc(day),utc(day.plusDays(3)),true))
        // A timed event that ends at midnight does not reach into the next day.
        assertEquals(day..day,UtilityElements.days(utc(day)+72000000L,utc(day.plusDays(1)),false,java.time.ZoneOffset.UTC))
    }
    @Test fun updaterAcceptsOnlyOfficialStableRelease(){
        val j=JSONObject("""{"tag_name":"v0.1.100","assets":[{"name":"MonoGlass.apk","browser_download_url":"https://github.com/larroldxii/MonoGlass/releases/download/v0.1.100/MonoGlass.apk","size":10000},{"name":"signing-certificate-sha256.txt"}]}""")
        assertEquals(100L,AppUpdater.parse(j).code)
        assertEquals(182L,AppUpdater.parse(JSONObject(j.toString().replace("v0.1.100","v0.2.0"))).code)
        assertEquals(200L,AppUpdater.parse(JSONObject(j.toString().replace("v0.1.100","v0.6.0"))).code)
        assertEquals(191L,AppUpdater.parse(JSONObject(j.toString().replace("v0.1.100","v0.5.1"))).code)
        assertEquals(190L,AppUpdater.parse(JSONObject(j.toString().replace("v0.1.100","v0.5.0"))).code)
        assertEquals(220L,AppUpdater.parse(JSONObject(j.toString().replace("v0.1.100","v0.6.0")).put("body","Android build 220.")).code)
        assertEquals(189L,AppUpdater.parse(JSONObject(j.toString().replace("v0.1.100","v0.4.0"))).code)
        assertEquals(188L,AppUpdater.parse(JSONObject(j.toString().replace("v0.1.100","v0.3.0"))).code)
        assertEquals(183L,AppUpdater.parse(JSONObject(j.toString().replace("v0.1.100","v0.2.1"))).code)
        j.getJSONArray("assets").getJSONObject(0).put("browser_download_url","https://example.com/MonoGlass.apk")
        assertTrue(runCatching{AppUpdater.parse(j)}.isFailure)
        j.getJSONArray("assets").getJSONObject(0).put("browser_download_url","https://github.com/larroldxii/MonoGlass/releases/download/v0.1.100/MonoGlass.apk")
        j.put("prerelease",true)
        assertTrue(runCatching{AppUpdater.parse(j)}.isFailure)
    }

    @Test fun smartSchedulesCrossMidnightAndExcludeEnd(){
        assertTrue(SmartRules.inRange(23,18,7));assertTrue(SmartRules.inRange(3,18,7));assertFalse(SmartRules.inRange(7,18,7));assertFalse(SmartRules.inRange(12,18,7));assertTrue(SmartRules.inRange(10,8,12));assertFalse(SmartRules.inRange(12,8,12));assertFalse(SmartRules.inRange(12,12,12))
    }
    @Test fun smartRuleRoundTrip(){
        val p=Preset(type="Custom",smart=SmartRule(mode="Low battery",threshold=35,style="Soft glow"))
        assertEquals(p,Preset.parse(JSONObject(p.json().toString())))
        val r=SmartRule.parse(JSONObject("""{"mode":"Time range","start":99,"end":-1,"threshold":2}"""))
        assertEquals(23,r.start);assertEquals(0,r.end);assertEquals(5,r.threshold)
    }
    @Test fun checklistTogglesOnlySelectedRow(){
        val tasks="[ ] One\n[ ] Two\n[x] Three"
        assertEquals("[ ] One\n[x] Two\n[x] Three",UtilityElements.toggle(tasks,1))
        assertEquals("[ ] One\n[ ] Two\n[ ] Three",UtilityElements.toggle(tasks,2))
        assertEquals(tasks,UtilityElements.toggle(tasks,99))
    }
    @Test fun scheduledShareDoesNotReferenceOtherLocalDesign(){
        val p=Preset(smart=SmartRule(mode="Scheduled design",alternate="another-local-id"))
        assertEquals("Off",StudioArchive.shareCopy(p).smart.mode)
        SmartRule.switches.forEach{mode->
            val rule=SmartRule(mode=mode,alternate="work",night="sleep")
            assertEquals(SmartRule(),StudioArchive.shareCopy(p.copy(smart=rule)).smart)
            assertEquals("new",rule.remap(mapOf("work" to "new")).alternate)
        }
    }

    @Test fun timesFollowTheClockSetting(){
        val us=java.util.Locale.US
        assertEquals("18:26",HourStyle.show("18:26",true,us))
        assertEquals("6:26 PM",HourStyle.show("18:26",false,us))
        assertEquals("12:05 AM",HourStyle.show("00:05",false,us))
        assertEquals("—",HourStyle.show("—",false,us))
        assertEquals("1 PM",HourStyle.hour("13:00",false,us))
        assertEquals(listOf("12a","9a","12p","1p"),listOf("00:00","09:00","12:00","13:00").map{HourStyle.tiny(it,false)})
        assertEquals("13",HourStyle.tiny("13:00",true))
        val noon=java.time.Instant.parse("2026-12-31T15:04:00Z")
        assertEquals("15:04",UtilityElements.time("Europe/London",noon))
        // The daylight arc reads stored 24-hour times whatever the display style.
        assertEquals(.5f,SolarWindow("06:00","18:00",java.time.LocalTime.NOON,"Full moon").fraction!!,.001f)
    }

    private val forecast="""{"timezone":"America/Chicago","current":{"time":"2026-12-31T13:15","temperature_2m":21.05,
        "apparent_temperature":-0.4,"relative_humidity_2m":48,"weather_code":2,"wind_speed_10m":12.9},
        "daily":{"time":["2026-12-31","2027-01-01"],"temperature_2m_max":[22.2,20.0],"temperature_2m_min":[12.2,-3.6],
        "precipitation_probability_max":[12,null],"sunrise":["2026-12-31T07:18","x"],"sunset":["2026-12-31T16:30","x"]},
        "hourly":{"time":["2026-12-31T13:00","2026-12-31T14:00","2026-12-31T15:00"],"temperature_2m":[21.0,21.6,null],"weather_code":[2,0,3]}}"""

    @Test fun weatherRoundsAndConvertsForDisplay(){
        val data=WeatherReading.pack(org.json.JSONObject(forecast),"Cloudy",1000L)
        val us=Units(true,true)
        val metric=Units(false,false)
        fun text(option:String,units:Units,full:Boolean=true)=WeatherReading.text(data,option,units,full)
        assertEquals("70°F",text("Temperature",us)) // 69.89 used to show as 69
        assertEquals("21°C",text("Temperature",metric))
        assertEquals("0°C",text("Feels like",metric))
        assertEquals("8 mph",text("Wind",us))
        assertEquals("13 km/h",text("Wind",metric))
        assertEquals("72°F / 54°F",text("Today high / low",us))
        assertEquals("14:00   22°C",text("Hourly",metric))
        assertEquals(2,text("Seven days",metric).lines().size)
        assertEquals("07:18",text("Sunrise",us))
        assertEquals(listOf(71),WeatherReading.hours(data,us,true).map{it.degrees})
        assertEquals("Cloudy · Humidity 48%",text("Summary",us))
    }

    @Test fun weatherSavedByOlderVersionsStillShows(){
        val old=org.json.JSONObject("""{"temp":"69°F","condition":"Clear","Hourly":"13:00   69°F","Sunrise":"07:18","curve":[{"time":"13:00","degrees":69,"code":0}]}""")
        assertEquals("69°F",WeatherReading.text(old,"Temperature",Units(false,false),true))
        assertEquals("13:00   69°F",WeatherReading.text(old,"Hourly",Units(true,true),true))
        assertEquals(69,WeatherReading.hours(old,Units(true,true),true).single().degrees)
    }

    @Test fun oldWeatherIsLabelled(){
        val now=1_000_000_000_000L
        val hour=3600000L
        assertNull(WeatherAge.label(now-hour,now))
        assertNull(WeatherAge.label(0,now))
        assertEquals("5h ago",WeatherAge.label(now-5*hour-1,now))
        assertEquals("3d ago",WeatherAge.label(now-75*hour,now))
        assertEquals(Units(true,true),Units.of("Automatic","US"))
        assertEquals(Units(false,true),Units.of("Automatic","GB"))
        assertEquals(Units(false,false),Units.of("Automatic","DE"))
        assertEquals(Units(false,false),Units.of("°C · km/h","US"))
    }

    @Test fun citySearchFillsOnlyMissingLocations(){
        val found=Places.parse(org.json.JSONObject("""{"results":[
            {"name":"Paris","latitude":48.85341,"longitude":2.3488,"country":"France","admin1":"Île-de-France"},
            {"name":"Singapore","latitude":1.28967,"longitude":103.85007,"country":"Singapore"},
            {"name":"Broken","latitude":120,"longitude":2},{"name":"No position"}]}"""))
        assertEquals(listOf("Paris, Île-de-France, France","Singapore"),found.map{it.name})
        assertEquals("48.8534",found[0].latitude)
        assertTrue(Places.parse(org.json.JSONObject("{}")).isEmpty())
        val weather=CanvasLayer.create("Weather")
        val p=Preset(type="Custom",layers=listOf(weather,weather.copy(latitude="41",longitude="-87"),CanvasLayer.create("Text")))
        val filled=Places.fill(p,"1" to "2")
        assertEquals(listOf("1","41",""),filled.layers.map{it.latitude})
        assertEquals(p,Places.fill(p,null))
    }

    @Test fun folderBackupsKeepThreeDaysAndReplaceToday(){
        val files=listOf("2026-12-31" to "a","2026-12-30" to "b","2026-12-29" to "c")
        val same=FolderBackup.plan(files,"2026-12-31","new")
        assertEquals(listOf("new","b","c"),same.first.map{it.second})
        assertTrue(same.second.isEmpty())
        val next=FolderBackup.plan(files,"2027-01-01","new")
        assertEquals(listOf("new","a","b"),next.first.map{it.second})
        assertEquals(listOf("c"),next.second)
    }

    @Test fun widgetsDescribeThemselves(){
        assertEquals("Playing Still Water by North Shore",WidgetSpeech.song("Still Water","North Shore",true))
        assertEquals("Paused, Still Water",WidgetSpeech.song("Still Water","",false))
        assertEquals("Nothing playing",WidgetSpeech.song(null,"x",false))
        assertEquals("Temperature 70°F. Mon 72, Tue 69",WidgetSpeech.join(listOf("Temperature 70°F","—","Temperature 70°F","Mon   72\nTue   69","")))
    }

    @Test fun dmSansIsForNewGalleryWidgetsOnly(){
        StudioLibrary.designs.forEach{d->
            val p=d.build()
            assertTrue(d.title,p.layers.none{it.font=="Sans" && it.fontFile.isEmpty()})
            // A saved widget reopens with the font it was given.
            assertEquals(d.title,p.layers.map{it.font},Preset.parse(p.json()).layers.map{it.font})
        }
        val old=CanvasLayer.create("Text")
        assertEquals("Sans",CanvasLayer.parse(old.json()).font)
        assertEquals("Mono",WidgetFonts.apply(Preset(id="m",name="m",layers=listOf(old.copy(font="Mono")))).layers.single().font)
    }

    @Test fun previewsUseHomeScreenSizes(){
        // Portrait is narrowest by tallest. A two by two widget on a phone is taller than it is wide.
        assertEquals(180 to 217,HomeSize.pick(listOf(180 to 217,390 to 92),180,390,92,217,false))
        assertEquals(390 to 92,HomeSize.pick(listOf(180 to 217,390 to 92),180,390,92,217,true))
        assertEquals(180 to 217,HomeSize.pick(emptyList(),180,390,92,217,false))
        assertEquals(null,HomeSize.pick(emptyList(),0,0,0,0,false))
        val p=Preset(type="Custom",wideAt=360)
        assertEquals(1f,HomeSize.ratio(p,"Small"),0f)
        // Two by two is square on the home screen too. Other sizes fill their space.
        assertEquals(180 to 180,HomeSize.card(180,217))
        // A Galaxy phone reports about 230 by 278 dp for a space it shows at 180 by 217.
        assertEquals(230 to 230,HomeSize.card(230,278))
        // Reported cells win over the size.
        assertEquals(310 to 310,HomeSize.card(310,374,2 to 2))
        assertEquals(216 to 217,HomeSize.card(216,217,3 to 2))
        for((w,h) in listOf(270 to 217,360 to 217,360 to 104,360 to 434,180 to 325))assertEquals(w to h,HomeSize.card(w,h))
        assertTrue(HomeSize.wide(p,"Wide"));assertFalse(HomeSize.wide(p,"Large"))
        assertEquals(200 to 200,HomeSize.box(p,HomeSize.PLACED,HomeSpace(200,230)))
        assertEquals(194 to 194,HomeSize.box(p.copy(kit=p.kit.copy(pages=listOf("a"))),HomeSize.PLACED,HomeSpace(200,230)))
    }

    @Test fun drawnDatesTurnOverAfterMidnight(){
        val zone=java.time.ZoneId.of("America/New_York")
        val late=java.time.ZonedDateTime.of(2026,12,31,23,59,30,0,zone).toInstant().toEpochMilli()
        assertEquals(31_000L,DayTurn.next(late,zone)-late)
    }

    @Test fun launcherClocksUseThePhonesFonts(){
        val clock=CanvasLayer.create("Clock").copy(font=WidgetFonts.DM,weight=700)
        assertEquals(R.layout.clock_bold,WidgetFonts.clockLayout(clock))
        assertEquals(R.layout.light_clock,WidgetFonts.clockLayout(clock.copy(weight=300)))
        assertEquals(R.layout.clock_serif,WidgetFonts.clockLayout(clock.copy(font="Serif",weight=400)))
        assertTrue(WidgetFonts.drawnDate(clock.copy(kind="Date")))
        assertFalse(WidgetFonts.drawnDate(clock.copy(kind="Date",font="Sans")))
    }

    @Test fun mainWidgetsShareTheFlatLook(){
        val library=StudioLibrary.designs.associateBy{it.title}
        val main=GalleryShelf.opening+listOf("Today's checklist","Across the world","Photo mosaic","Usage today","Quick controls","App list","App grid","Room dashboard")
        for(title in main){
            val p=library.getValue(title).build()
            assertEquals(title,FlatArt.surface,p.glassStyle)
            assertEquals(title,FlatArt.radius,p.radius)
            // Rows, icon tiles and fonts survive saving.
            val saved=Preset.parse(p.json())
            assertEquals(title,p.layers.map{it.kind+it.option+it.value+it.glyph+it.shapeStyle},saved.layers.map{it.kind+it.option+it.value+it.glyph+it.shapeStyle})
            assertTrue(title,p.kit.home.landscape && p.kit.home.strip && p.layers.none{it.font=="Sans"})
            for((w,h) in listOf(170 to 170,170 to 80,250 to 60,350 to 80,350 to 160,440 to 200)){
                val shown=StudioParts.forSize(p,w,h).layers.filterNot{it.hidden}
                assertTrue("$title $w x$h",shown.isNotEmpty())
                shown.forEach{assertTrue("$title $w x$h "+it.kind,it.x>=-.001f && it.y>=-.001f && it.x+it.width<=1.002f && it.y+it.height<=1.002f)}
                // Controls stay reachable at every size.
                if(p.layers.any{it.kind=="Play / pause"})assertTrue("$title $w x$h",shown.any{it.kind=="Play / pause"})
            }
        }
    }

    @Test fun choosingAppsFillsTheFirstEmptyPlace(){
        fun load(name:String)=StudioLibrary.designs.single{it.title==name}.build()
        assertTrue(AppPicks.grouped(load("App list")) && AppPicks.grouped(load("App grid")) && !AppPicks.grouped(load("Pixel launch")))
        var p=load("App list")
        for(app in listOf("a","b","c","d","e"))p=AppPicks.toggle(p,app)
        assertEquals(listOf("a","b","c","d"),AppPicks.chosen(p))
        p=AppPicks.toggle(AppPicks.toggle(p,"b"),"e")
        assertEquals(listOf("a","e","c","d"),AppPicks.places(p).map{it.app})
        assertTrue(AppPicks.places(p).all{it.action=="Open app"})
        assertEquals(p.layers,Preset.parse(p.json()).layers)
        val themed=Preset.parse(AppPicks.withSource(p,AppPicks.packed("my.pack")).json())
        assertEquals("my.pack",AppPicks.pack(AppPicks.source(themed)))
        assertEquals(p.layers,AppPicks.withSource(themed,"").layers)
        val grid=load("App grid")
        assertEquals(9,StudioParts.forSize(grid,170,170).layers.count{!it.hidden})
        assertEquals(10,StudioParts.forSize(grid,350,160).layers.count{!it.hidden})
        // A list saved before the designs still becomes a strip of icons in one row.
        val saved=p.copy(kit=p.kit.copy(home=p.kit.home.copy(sizes="")),layers=p.layers.take(4))
        assertTrue(StudioParts.forSize(saved,350,80).layers.all{it.option==AppPicks.tile})
    }

    @Test fun startersUseTheFlatLookAndStayDistinct(){
        assertEquals(12,Starters.all.map{it.name}.toSet().size)
        Starters.all.forEach{
            val p=it.build()
            assertEquals(it.name,p.name)
            assertEquals("",p.folder)
            assertEquals(FlatArt.surface,p.glassStyle)
            assertTrue(p.layers.isNotEmpty() && p.layers.all{l->l.font==WidgetFonts.DM})
            assertTrue(Starters.same(p,it.build()))
            assertFalse(Starters.same(p,p.copy(radius=p.radius+1)))
        }
        assertEquals(WidgetFonts.DM,Starters.blank().kit.face)
    }

    @Test fun classicWeatherHasNoLocationUntilOneIsChosen(){
        val p=Preset.parse(JSONObject(Starters.classic("Weather").json().toString()))
        assertEquals(setOf("" to ""),Weather.locations(p))
        assertTrue(Weather.invalidLocation(p))
        assertEquals(setOf("1.0" to "2.0"),Weather.locations(Starters.classic("Weather","1.0" to "2.0")))
    }

    private fun one(kind:String,option:String="")=CanvasLayer.create(kind).copy(option=option)
    private fun card(vararg layers:CanvasLayer)=Preset(type="Custom",layers=layers.toList())

    @Test fun tapsOpenTheAppThatMatchesTheReading(){
        assertEquals(TapTargets.ALARMS,TapTargets.subject(one("Clock")))
        assertEquals(TapTargets.BATTERY,TapTargets.subject(one("Battery")))
        assertEquals(TapTargets.CALENDAR,TapTargets.subject(one("Calendar")))
        assertEquals(TapTargets.MUSIC,TapTargets.subject(one("Album art")))
        assertEquals(TapTargets.USAGE,TapTargets.subject(one("Screen time")))
        assertNull(TapTargets.subject(one("Photo")))
        val clock=one("Clock").copy(width=.4f,height=.2f)
        val month=one("Calendar").copy(width=.9f,height=.6f)
        assertEquals(TapTargets.CALENDAR,TapTargets.main(card(clock,month)))
        // A chosen action always wins, and photos keep opening the editor.
        assertNull(TapTargets.automatic(card(clock),clock.copy(action="Refresh")))
        assertNull(TapTargets.main(card(clock,one("Photo").copy(width=1f,height=1f))))
        val off=card(clock).let{it.copy(kit=it.kit.copy(home=it.kit.home.copy(taps=false)))}
        assertNull(TapTargets.main(off))
        assertNull(TapTargets.automatic(off,clock))
        assertFalse(Preset.parse(JSONObject(off.json().toString())).kit.home.taps)
        assertTrue(Preset.parse(JSONObject(card(clock).json().toString())).kit.home.taps)
        assertEquals("alarms and calendar",TapTargets.summary(card(clock,month)))
    }

    @Test fun calendarOptionsPickTheWeekStartAndCalendars(){
        assertEquals(java.time.DayOfWeek.SUNDAY,CalendarOptions.start("Automatic",java.util.Locale.US))
        assertEquals(java.time.DayOfWeek.MONDAY,CalendarOptions.start("Automatic",java.util.Locale.GERMANY))
        assertEquals(java.time.DayOfWeek.SATURDAY,CalendarOptions.start("Saturday",java.util.Locale.US))
        assertEquals("visible=1",CalendarOptions.filter(emptySet()))
        assertTrue(CalendarOptions.filter(setOf(9L,2L)).endsWith("NOT IN (2,9)"))
    }

    @Test fun worldClocksTakeAnyCity(){
        assertEquals("Asia/Tokyo",WorldCities.matches("tok").first())
        assertEquals("America/New_York",WorldCities.matches("new york").first())
        assertTrue(WorldCities.matches("x").isEmpty())
        val clock=one("World clock","Europe/London").copy(value="")
        val label=one("Text").copy(value="LONDON")
        val moved=WorldCities.set(card(clock,label),clock.id,"America/Los_Angeles","San Francisco")
        assertEquals("America/Los_Angeles",moved.layers[0].option)
        assertEquals("San Francisco",WorldCities.name(moved.layers[0]))
        assertEquals("SAN FRANCISCO",moved.layers[1].value)
        val plain=WorldCities.set(moved,clock.id,"Asia/Tokyo","Tokyo")
        assertEquals("",plain.layers[0].value)
        assertEquals("TOKYO",plain.layers[1].value)
        val places=Places.parse(JSONObject("""{"results":[{"name":"Mumbai","latitude":19.07,"longitude":72.88,"timezone":"Asia/Kolkata"}]}"""))
        assertEquals("Asia/Kolkata",places.single().zone)
    }

    @Test fun countdownDatesSurviveThePicker(){
        for(day in listOf("2027-01-01","2028-02-29","2026-12-31"))assertEquals(day,pickerDate(pickerMillis(day)!!))
        assertNull(pickerMillis("soon"))
    }

    @Test fun onlyWidgetsThatUseASourceAreRefreshed(){
        assertTrue(LiveSources.battery(card(one("Battery"))))
        assertTrue(LiveSources.battery(card(one("Text").copy(value="{battery} left"))))
        assertFalse(LiveSources.battery(card(one("Clock"))))
        assertTrue(LiveSources.calendar(card(one("Agenda"))))
        assertTrue(LiveSources.calendar(card(one("Calendar","Week agenda"))))
        assertFalse(LiveSources.calendar(card(one("Calendar"))))
    }

    @Test fun settingsAreAllReachable(){
        assertEquals(SettingsIndex.items.size,SettingsIndex.sections.sumOf{SettingsIndex.inside(it.name).size})
        assertTrue(SettingsIndex.sections.all{SettingsIndex.inside(it.name).isNotEmpty()})
        assertEquals(listOf("accessory"),SettingsIndex.find("bluetooth"))
        assertEquals(listOf("archive","daily","folder"),SettingsIndex.find("Backup"))
        assertTrue(SettingsIndex.find("nothing like this").isEmpty())
    }

    @Test fun galleryAddsOnlyFinishedDesigns(){
        assertNull(GalleryAdd.missing(card(one("Clock"),one("Text"))))
        assertEquals("Choose a photo",GalleryAdd.missing(card(one("Photo"))))
        assertEquals("Choose your date",GalleryAdd.missing(card(one("Countdown"))))
        assertEquals("Write your text",GalleryAdd.missing(card(one("Text"))))
        assertEquals("Choose your weather location",GalleryAdd.missing(card(one("Weather"))))
        assertNull(GalleryAdd.missing(Places.fill(card(one("Weather")),"1.0" to "2.0")))
        assertEquals("Connect your calendar",GalleryAdd.missing(card(one("Agenda")),GalleryAdd.Access(calendar=false)))
        assertEquals("Connect your music player",GalleryAdd.missing(card(one("Artist")),GalleryAdd.Access(music=false)))
        assertNull(GalleryAdd.missing(card(one("Photo").copy(hidden=true),one("Clock"))))
    }
}
