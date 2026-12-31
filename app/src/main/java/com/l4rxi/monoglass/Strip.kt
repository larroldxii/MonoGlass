package com.l4rxi.monoglass

/**
 * Rebuilds a design as one row for widgets a single launcher cell tall. Scaling a two-row layout down
 * leaves type nobody can read, so a strip keeps the subject, a short stack of text and the controls.
 * Layer ids, content and actions are untouched, and saved positions never change.
 */
internal object Strip {
    /** Launchers report between about 50 and 110 dp for one row. */
    fun fits(width:Int,height:Int)=height in 1..110 && width>=height*1.7f

    private val backdrops=setOf("Photo","Album art","Shape","Slideshow","GIF")
    private val pictures=setOf("Photo","Slideshow","GIF","Photo collage")
    private val tiles=setOf("HA control","App shortcut","Settings shortcut","Button")
    private val controls=listOf("Previous","Play / pause","Next")
    private val words=setOf("Text","Date","Battery","Weather","System info","Artist","Track title","Network",
        "World clock","Countdown","Screen time","Clock","Switch")

    private fun full(l:CanvasLayer)=l.width>=.9f && l.height>=.9f
    private fun skyIcon(l:CanvasLayer)=l.kind=="Weather" && l.option=="Condition" && l.value in listOf("Sky","Lumen sky")
    private fun hourly(l:CanvasLayer)=l.kind=="Weather" && l.option in listOf("Hourly","Seven days")
    private fun playhead(l:CanvasLayer)=l.kind=="Text" && ("{elapsed}" in l.value || "{remaining}" in l.value)
    private fun dial(l:CanvasLayer)=l.kind=="Progress" && l.option in listOf("Tape","Dots")
    private fun line(l:CanvasLayer)=l.kind=="Progress" && l.option !in listOf("Tape","Dots","Fill")
    private fun upNext(l:CanvasLayer)=l.kind=="Agenda" && l.option=="Next countdown"

    /** The largest readings lead the row. */
    private fun reading(l:CanvasLayer)=l.kind=="Weather" && l.option=="Temperature" || l.kind=="Screen time" ||
        l.kind=="Battery" && l.size>=24 || l.kind=="Date" && l.option=="Day" || l.kind=="Countdown" && l.option!="Deadline"

    /** Returns null when the design already works as a strip or cannot be rebuilt safely. */
    fun arrange(view:Preset,width:Int,height:Int):Preset? {
        val layers=view.layers.filterNot{it.hidden}
        if(layers.isEmpty() || layers.any{it.rotation!=0})return null
        // The button that closes a details panel must stay reachable.
        if(layers.any{it.kind=="Button" && it.action=="Toggle details"})return null
        // A live capsule is already a compact status line with its own tap behavior.
        if(layers.any{it.option=="Live capsule"})return null
        val back=layers.filter{full(it) && it.kind in backdrops || it.kind=="Progress" && it.option=="Fill"}
        val content=layers-back.toSet()
        if(content.isEmpty() || content.all{it.kind in pictures || it.kind=="Shape"})return null
        val row=Row(view,width.toFloat(),height.toFloat(),content)
        if(!row.compose())return null
        val placed=(back.map{it.copy(x=0f,y=0f,width=1f,height=1f)}+row.placed).associateBy{it.id}
        return view.copy(layout=view.layout.copy(horizontal=0,vertical=0,edge=false),
            layers=layers.mapNotNull{placed[it.id]})
    }

    private class Row(val view:Preset,val w:Float,val h:Float,val content:List<CanvasLayer>){
        val placed=mutableListOf<CanvasLayer>()
        private val rounded=view.finish.pill || view.radius>=36
        private val side=if(rounded)h*.3f else 16f
        private val pad=(h*.11f).coerceIn(5f,10f)
        private val inner=h-2*pad
        private var left=side
        private var right=w-side
        private val roomy=w>=260

        private fun put(l:CanvasLayer,x:Float,y:Float,width:Float,height:Float,edit:(CanvasLayer)->CanvasLayer={it}){
            placed+=edit(l).copy(x=x/w,y=y/h,width=width/w,height=height/h)
        }
        private fun all(kind:String)=content.filter{it.kind==kind}

        fun compose():Boolean {
            val named=all("Icon").filter{it.option=="Tile"}
            if(named.size>=2)return tileColumns(named)
            val rings=all("Ring").ifEmpty{content.filter{it.kind=="Progress" && it.option=="Dots"}}
            val zones=all("World clock")
            val cells=content.filter{it.kind=="System info" && it.value=="Metric"}
            if(cells.size>=3 && cells.size==content.size && roomy){
                val each=(w-2*pad+6)/cells.size
                cells.forEachIndexed{i,l->put(l,pad+i*each,pad,each-6,inner){it.copy(size=it.size.coerceAtMost(14))}}
                return true
            }
            if((rings.size>=2 || zones.size>=2) && roomy)opener(rings.size>=2)
            if(rings.size>=2)return ringColumns(rings)
            if(zones.size>=2)return zoneColumns(zones)
            // Several labelled meters already read well side by side.
            if(content.count{line(it) && it.meter.isNotBlank()}>=2)return false
            val deadline=content.singleOrNull()?.takeIf{it.kind=="Countdown" && it.option=="Deadline"}
            if(deadline!=null){put(deadline,side-8,pad-2,w-2*side+16,inner+4);return true}

            val transport=controls.mapNotNull{kind->content.firstOrNull{it.kind==kind}}
            val used=mutableSetOf<CanvasLayer>()
            used+=transport
            if(transport.isNotEmpty())transport(transport)
            val lead=lead(transport.isNotEmpty())
            if(lead!=null)used+=lead
            if(lead?.option in listOf("Hours","Minutes"))used+=all("Clock")
            val rest=content.filter{it !in used}
            val buttons=rest.filter{it.kind in tiles}
            if(buttons.isNotEmpty() && right-left<44 && lead!=null)return true
            if(buttons.isNotEmpty() && transport.isEmpty() && rest.none{it.kind in listOf("Agenda","Checklist","Calendar")}){
                tiles(buttons,lead!=null)
                return placed.isNotEmpty()
            }
            val playing=transport.isNotEmpty()
            // A visual beside a clock closes the row on the right.
            val bars=rest.singleOrNull()?.takeIf{it.kind=="Music bars"}
            if(lead!=null && bars!=null && !playing && right-left>60){
                put(bars,left,pad+4,right-left,inner-8)
                return true
            }
            if((lead?.kind=="Clock" || lead!=null && rest.none{it.kind in words}) && !playing && roomy)rest.firstOrNull{it.kind in pictures || dial(it) || it.kind in listOf("Ring","Analog clock")}?.let{
                val span=if(it.kind in pictures)inner*1.5f else inner
                right=w-pad-3-span
                put(it,right,pad,span,inner){l->if(l.kind in pictures)l.copy(radius=corner()) else l}
                right-=14
            }
            val list=rest.firstOrNull{it.kind=="Checklist" && !playing || it.kind=="Agenda"}
            val week=rest.firstOrNull{it.kind=="Calendar" && !playing}
            val hours=rest.firstOrNull{hourly(it) && !playing}
            val panel=hours?:list
            val icon=rest.firstOrNull(::skyIcon)
            if(icon!=null && right-left>inner*.6f){
                val d=inner*.62f
                put(icon,left,(h-d)/2,d,d){it.copy(value="Lumen sky")}
                left+=d+10
            }
            val gauge=meter(rest)
            val cluster=gauge!=null && roomy && lead?.kind!="Battery" && right-left>190
            // A clock leaves its details at the far edge. Everything else reads on from the lead.
            val clock=lead?.kind=="Clock" && panel==null && week==null && transport.isEmpty()
            val texts=rest.filter{it.kind in words && it.option !in listOf("Arc","Circle") && it!=icon && !hourly(it) && !playhead(it) && !(it.kind=="Battery" && cluster)}
                .sortedBy{if(!playing)0 else when(it.kind){"Track title"->0;"Artist"->1;else->2}}
            val switch=texts.firstOrNull{it.kind=="Switch"}
            if(panel!=null || week!=null){
                if(switch!=null && right-left>230)stack(listOf(switch),148f,"Left",null)
                else if(roomy && texts.isNotEmpty() && right-left>250)stack(texts.take(2),(w*.27f).coerceIn(70f,120f),"Left",null)
                if(week!=null && right-left>(if(panel==null)110 else 230)){
                    val room=right-left
                    val span=if(panel==null)room else room*.46f
                    val dated=content.any{it.kind=="Date"}
                    put(week,left,pad,span,inner){it.copy(option=if(dated || span<inner*4.2f)"Week dates" else "Week strip")}
                    left+=span+14
                }
                if(panel!=null && right-left>60)put(panel,left,if(hours!=null)pad else pad-2,right-left,if(hours!=null)inner else inner+4){
                    when{
                        it.kind=="Checklist"->it.copy(size=it.size.coerceIn(14,16))
                        upNext(it)->it.copy(align=if(lead==null && !roomy)"Center" else "Left",size=16)
                        it.kind=="Agenda"->it.copy(value="Timeline",option="Compact",size=if(right-left<150)14 else 16)
                        hourly(it) && it.option=="Hourly"->it.copy(value="Nocturne hours")
                        else->it
                    }
                }
                return placed.isNotEmpty()
            }
            val value=rest.firstOrNull{it.kind=="Battery"}
            if(gauge!=null && cluster && texts.isEmpty()){
                if(value!=null){
                    put(value,left,pad,76f,inner){it.copy(size=28,align="Left",option="")}
                    left+=84
                }
                put(gauge,left,h/2-5,right-left,10f){it.copy(stroke=it.stroke.coerceIn(4,6))}
            }else if(gauge!=null && cluster){
                val span=64f
                if(value!=null)put(value,right-span,h/2-21,span,22f){it.copy(size=17,align="Right",option="",weight=500,opacity=100)}
                put(gauge,right-span+2,if(value!=null)h/2+6 else h/2-4,span-4,8f){it.copy(stroke=it.stroke.coerceAtMost(4))}
                right-=span+18
            }else if(gauge!=null && lead?.kind=="Battery"){
                // The meter fills the row beside a large charge reading.
                val span=(right-left)*(if(texts.isEmpty())1f else if(texts.size>2 && roomy)0f else .36f)
                if(span>50){
                    put(gauge,left+4,h/2-5,span-8,10f){it.copy(stroke=it.stroke.coerceIn(4,6))}
                    left+=span+10
                }
            }
            val music=if(playing)rest.firstOrNull{line(it) && it.meter.isBlank()}
                ?:rest.firstOrNull{it.kind=="Music bars"} else null
            val align=if(clock)"Right" else if(lead==null && transport.isEmpty())"Center" else "Left"
            val room=right-left
            if(texts.isNotEmpty() && room>=52){
                val pairs=if(playing)listOf(texts.take(2)) else pairs(texts)
                val columns=if(clock || !roomy)1 else pairs.size.coerceAtMost(if(room>200)2 else 1)
                val each=room/columns
                pairs.take(columns).forEach{stack(it,each-(if(columns>1)10 else 0),align,music,lead==null && !playing)}
            }else if(music!=null && room>=52)put(music,left,h/2-8,room,16f)
            if(texts.isEmpty() && lead==null && transport.isEmpty())return false
            if(lead!=null && placed.size==1)center(lead)
            return placed.isNotEmpty()
        }

        /** A local clock or a large charge reading still leads a row of dials or cities. */
        private fun opener(dials:Boolean){
            val l=content.firstOrNull{if(dials)it.kind=="Battery" && it.size>=60 else it.kind=="Clock"}?:return
            val span=if(dials)inner*2f else inner*2.3f
            put(l,left-2,pad,span,inner){it.copy(size=if(dials)minOf(h*.56f,60f).toInt() else 100,align="Left",option=if(dials)"" else it.option)}
            left+=span+10
        }

        private fun meter(rest:List<CanvasLayer>)=rest.firstOrNull{line(it) && it.meter.isNotBlank()}

        /** Keeps a caption with the reading it names. */
        private fun pairs(items:List<CanvasLayer>):List<List<CanvasLayer>>{
            val out=mutableListOf<List<CanvasLayer>>()
            var i=0
            fun caption(n:Int)=items[n].kind=="Text" && '{' !in items[n].value && items.getOrNull(n+1)?.let{it.kind!="Text" || '{' in it.value}==true
            while(i<items.size){
                val size=if(caption(i))2 else if(i+1<items.size && !caption(i+1))2 else 1
                out+=items.subList(i,i+size)
                i+=size
            }
            return out
        }

        private fun corner()=(view.radius-pad.toInt()).coerceIn(6,18)

        /** A single subject sits in the middle of the row. */
        private fun center(lead:CanvasLayer){
            val l=placed.single()
            if(lead.kind=="Clock")placed[0]=l.copy(x=side/w,width=1f-2*side/w,align="Center")
            else placed[0]=l.copy(x=(1f-l.width)/2)
        }

        private fun transport(items:List<CanvasLayer>){
            // Two cells leave room for the title and one large button.
            val clock=content.any{it.kind=="Clock"} && w<420
            val shown=if(w<240 || clock)items.filter{it.kind=="Play / pause"}.ifEmpty{items.take(1)} else items
            val button=(if(w>=320)44f else 38f).coerceAtMost(h-4)
            right=w-(if(rounded)side*.7f else 10f)
            shown.asReversed().forEach{l->
                right-=button
                put(l,right,(h-button)/2,button,button)
            }
            right-=10
        }

        /** Places the subject at the left edge and returns it. */
        private fun lead(playing:Boolean):CanvasLayer? {
            val flaps=content.filter{it.kind=="Clock" && it.option in listOf("Hours","Minutes")}
            if(flaps.size==2)return pair(flaps)
            fun square(l:CanvasLayer,width:Float=inner,edit:(CanvasLayer)->CanvasLayer={it}):CanvasLayer {
                val x=if(rounded)side*.8f else pad+2
                put(l,x,pad,width,inner,edit)
                left=x+width+14
                return l
            }
            val art=content.firstOrNull{it.kind=="Album art"}
            val list=content.any{it.kind in listOf("Checklist","Agenda","Calendar") && !upNext(it)}
            // Two cells hold either the list or the visual. A list is more useful.
            if(!roomy && list && !playing && content.none{it.kind=="Clock"})return null
            if(art!=null && (w>=240 || content.none{it.kind=="Track title"})){
                if(art.option=="Bleed"){
                    put(art,0f,0f,h*1.35f,h)
                    left=h*1.35f+4
                    return art
                }
                return square(art){if(it.mask=="Rounded")it.copy(radius=corner()) else it}
            }
            content.firstOrNull{dial(it)}?.let{
                if(content.any{l->l.kind=="Clock"})return@let
                if(w>=240 || !playing)return square(it,if(it.option=="Tape")inner*1.4f else inner)
            }
            content.firstOrNull{it.kind=="Analog clock"}?.takeIf{content.none{l->l.kind=="Clock"}}?.let{l->
                val bezel=content.firstOrNull{it.kind=="Shape" && it.option.endsWith("bezel")}
                val x=if(rounded)side*.8f else pad+2
                if(bezel!=null)put(bezel,x-3,pad-3,inner+6,inner+6)
                val d=if(bezel!=null)inner*.80f else inner
                put(l,x+(inner-d)/2,(h-d)/2,d,d)
                left=x+inner+16
                return l
            }
            content.firstOrNull{it.kind=="Clock"}?.let{l->
                val alone=content.none{it!==l && it.kind !in setOf("Shape")}
                val span=if(alone || !roomy && !playing)right-left else minOf(inner*(if(playing)2.2f else 2.45f),(right-left)*.62f)
                if(playing && !roomy)return@let
                put(l,left-2,pad,span,inner){it.copy(size=100,align=if(alone || !roomy)"Center" else "Left")}
                if(playing){left+=span+8;return l}
                left+=span+14
                return l
            }
            content.firstOrNull{it.kind=="Ring"}?.let{return square(it)}
            content.firstOrNull{it.kind in pictures}?.let{l->
                return square(l,inner*1.5f){it.copy(radius=corner())}
            }
            val titled=playing && !roomy && content.any{it.kind=="Track title"}
            if(!titled)content.firstOrNull(::reading)?.let{l->
                val others=content.any{it!==l && it.kind!="Shape"}
                val factor=if(l.kind=="Date")1.05f else if(l.kind=="Screen time")2.4f else 1.75f
                val span=if(others)minOf(inner*factor,(right-left)*.6f) else right-left
                put(l,left-2,pad,span,inner){
                    // The sun path needs more height than a strip has.
                    it.copy(size=minOf(h*.56f,if(it.kind=="Screen time")span/3.7f else 60f).toInt().coerceIn(22,60),align=if(others)"Left" else "Center",
                        value=if(it.value in listOf("Daylight","Forecast"))"" else it.value,
                        option=if(it.kind=="Battery")"" else it.option)
                }
                left+=span+8
                return l
            }
            content.firstOrNull{it.kind=="Music bars"}?.let{l->
                val others=content.any{it!==l}
                // Over full-size artwork the waveform belongs under the title.
                if(playing && content.none(::line))return@let
                if(w>=240 || !others){
                    val span=if(others)if(playing)minOf(w*.24f,96f) else minOf(w*.4f,170f) else right-left
                    put(l,left,pad+4,span,inner-8)
                    left+=span+16
                    return l
                }
            }
            return null
        }

        private fun pair(items:List<CanvasLayer>):CanvasLayer {
            val cards=content.filter{it.kind=="Shape" && it.option=="Flap"}
            val span=if(roomy)minOf(inner*1.25f,(right-left)*.3f) else (right-left-8)/2
            if(content.none{it.kind!="Clock" && it.kind!="Shape"})left=(w-2*span)/2
            items.sortedBy{if(it.option=="Hours")0 else 1}.forEachIndexed{i,l->
                val x=left-4+i*(span+8)
                cards.getOrNull(i)?.let{put(it,x,pad,span,inner){s->s.copy(radius=s.radius.coerceAtMost(12))}}
                put(l,x+4,pad+1,span-8,inner-2){it.copy(size=100,align="Center")}
            }
            left+=2*span+20
            return items.first()
        }

        /** Up to two lines, with a thin playback line underneath when there is one. */
        private fun stack(items:List<CanvasLayer>,span:Float,align:String,music:CanvasLayer?,large:Boolean=false){
            val main=(h*.29f).coerceIn(17f,25f)
            val second=if(large)h*.36f else (h*.23f).coerceIn(14f,20f)
            val heights=items.mapIndexed{i,l->if(l.kind=="Switch")34f else if(i==0)main else second}
            val bar=if(music==null)0f else if(music.kind=="Music bars")16f else 10f
            var y=(h-heights.sum()-bar)/2
            items.forEachIndexed{i,l->
                val value=l.kind in listOf("System info","Weather","Battery","World clock")
                put(l,left,y,span,heights[i]){
                    it.copy(size=if(l.kind=="Switch")15 else if(large && i==1)it.size.coerceIn(18,24) else if(i==0 && l.kind!="Text" || value)it.size.coerceIn(14,18) else it.size.coerceIn(12,15),
                        align=align,tracking=it.tracking.coerceAtMost(2),option=if(l.kind=="Battery")"" else it.option,
                        value=if(it.value in listOf("Metric","Daylight","Forecast"))"" else it.value)
                }
                y+=heights[i]
            }
            if(music!=null && placed.none{it.id==music.id})put(music,left+2,y+(if(bar>10)1 else 3),span-4,bar-2){it.copy(stroke=it.stroke.coerceAtMost(3))}
            left+=span+10
        }

        private fun tiles(items:List<CanvasLayer>,led:Boolean){
            val gap=7f
            val icons=items.all{it.kind=="App shortcut"}
            if(!led){left=pad+3;right=w-pad-3}
            else if(!icons)right=w-pad-3
            // Keep each target at least 44 dp wide and drop the ones that do not fit.
            val least=if(items.any{it.kind=="HA control"})64 else 44
            val shown=items.take(((right-left+gap)/(least+gap)).toInt().coerceIn(1,items.size))
            val each=(right-left-gap*(shown.size-1))/shown.size
            if(icons){
                val d=minOf(each,inner-4,52f)
                val start=if(led)right-shown.size*d-(shown.size-1)*gap else (w-shown.size*d-(shown.size-1)*gap)/2
                shown.forEachIndexed{i,l->put(l,start+i*(d+gap),(h-d)/2,d,d){if(it.option==AppPicks.row)it.copy(option=AppPicks.tile) else it}}
            }else shown.forEachIndexed{i,l->put(l,left+i*(each+gap),pad,each,inner)}
        }

        private fun ringColumns(rings:List<CanvasLayer>):Boolean {
            // A caption names a ring when it sits under that ring, or when the plain captions match the rings one to one.
            val plain=all("Text").filter{'{' !in it.value && "  " !in it.value}
            val under=rings.mapNotNull{r->plain.firstOrNull{
                it.x+it.width/2 in r.x..(r.x+r.width) && it.y>=r.y+r.height*.6f && it.width<=r.width*1.5f}}.distinct()
            val labels=if(under.size==rings.size)under else plain.takeIf{all("Text").size==rings.size && it.size==rings.size}.orEmpty()
            val each=(right-left)/rings.size
            val named=labels.isNotEmpty()
            // Captions sit under the rings. A wide column in a very short row keeps them alongside.
            val below=named && each>=60 && inner>=52
            val beside=named && !below && each>=112
            val d=minOf(if(below)inner-16 else inner,each-6)
            rings.forEachIndexed{i,l->
                val x=left+i*each
                if(beside){
                    val ring=minOf(d,each*.4f)
                    put(l,x,(h-ring)/2,ring,ring)
                    put(labels[i],x+ring+5,h/2-10,each-ring-9,20f){it.copy(size=12,align="Left",tracking=0)}
                }else{
                    put(l,x+(each-d)/2,if(below)pad-1 else (h-d)/2,d,d)
                    if(below)put(labels[i],x,h-pad-16,each,18f){it.copy(size=12,align="Center",tracking=0)}
                }
            }
            return true
        }

        /** Icon rows turn into columns that keep each icon with its reading and name. */
        private fun tileColumns(icons:List<CanvasLayer>):Boolean {
            fun beside(icon:CanvasLayer)=all("Text").filter{it.y+it.height/2 in icon.y..(icon.y+icon.height)}
            val columns=icons.map{icon->icon to beside(icon)}
            if(columns.any{it.second.isEmpty()})return false
            val each=(right-left)/columns.size
            val side=if(each>=88)minOf(inner,34f) else 0f
            columns.forEachIndexed{i,(icon,texts)->
                val x=left+i*each
                if(side>0)put(icon,x,(h-side)/2,side,side)
                val start=x+if(side>0)side+8 else 0f
                val (value,name)=texts.partition{'{' in it.value}
                val span=x+each-start
                value.firstOrNull()?.let{put(it,start,h/2-21,span,23f){l->l.copy(size=17,align="Left")}}
                name.firstOrNull()?.let{put(it,start,h/2+2,span,18f){l->l.copy(size=12,align="Left",opacity=66)}}
            }
            return true
        }

        private fun zoneColumns(zones:List<CanvasLayer>):Boolean {
            val names=content.filter{it.kind=="Shape" && it.option=="Zone label"}
            val captions=all("Text")
            val start=left-4
            val room=right+4-start
            val shown=zones.take(((room+2*(side-4-pad))/(if(zones.size>3)80 else 88)).toInt().coerceIn(1,zones.size))
            val each=room/shown.size
            shown.forEachIndexed{i,l->
                val x=start+i*each
                val name=names.firstOrNull{it.value==zones.indexOf(l).toString()}?:captions.getOrNull(i)
                if(name!=null)put(name,x,pad,each-8,inner*.46f){if(it.kind=="Text")it.copy(size=12,align="Left",tracking=2) else it}
                put(l,x,pad+inner*(if(name==null).2f else .47f),each-8,inner*.53f){it.copy(size=28,align="Left")}
            }
            return true
        }
    }
}
