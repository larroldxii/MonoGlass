package com.l4rxi.monoglass

/**
 * Main gallery widgets with a layout composed for each home screen size, instead of two layouts stretched to fit.
 * The layers stay the same everywhere, so edits to text, color and taps carry over. Once someone moves a layer,
 * their positions win and the composed layouts step aside.
 */
internal object SizeForms {
    /** Looks for the clock. Week covers every size, and the others use it where they have no layout of their own. */
    val clocks=listOf("Week","Column","Split")
    val names=clocks
    fun note(name:String)=when(name){
        "Column"->"At 2×1 and 4×4 this uses the Week design."
        "Split"->"Made for one-row widgets. Taller sizes use the Week design."
        else->null
    }
    /** Layers that only some sizes have room for. The square and wide canvases leave them out. */
    const val EXTRA="Sizes"

    enum class Size(val width:Int,val height:Int){ Short(180,108), Square(180,180), Row(370,108), Wide(370,217), Large(370,434) }

    /** Launchers disagree about dp, so shape decides first and width only separates two cells from four. */
    fun size(width:Int,height:Int):Size {
        val ratio=width.toFloat()/height.coerceAtLeast(1)
        return when{
            ratio>=2.4f->if(width>=260)Size.Row else Size.Short
            ratio>=1.2f->if(width>=300 || height>150)Size.Wide else Size.Short
            width>=300 && height>=300->Size.Large
            else->Size.Square
        }
    }

    /** A place on the sheet in dp: left, vertical middle, width and type size. Pictures give a height instead. */
    private class Spot(val x:Int,val middle:Int,val width:Int,val type:Int,val align:String,val height:Int,val option:String)
    private fun type(x:Int,middle:Int,width:Int,size:Int,align:String="Left",option:String="")=Spot(x,middle,width,size,align,0,option)
    private fun picture(x:Int,y:Int,width:Int,height:Int,option:String="")=Spot(x,y+height/2,width,0,"",height,option)

    private val week=mapOf(
        Size.Short to mapOf("Clock" to type(16,35,104,38),"Date" to type(112,35,50,15,"Right","Short weekday"),
            "Calendar" to picture(10,62,160,26,NocturneArt.DATES)),
        Size.Square to mapOf("Clock" to type(17,46,146,52),"Date" to type(18,89,90,16),"Date 2" to type(104,89,58,15,"Right"),
            "Calendar" to picture(10,110,160,58,NocturneArt.EVEN)),
        Size.Row to mapOf("Clock" to type(17,55,146,52),"Calendar" to picture(168,20,190,68,NocturneArt.EVEN)),
        Size.Wide to mapOf("Clock" to type(15,62,226,78),"Date" to type(242,45,110,19,"Right"),"Date 2" to type(242,71,110,16,"Right","Long date"),
            "Calendar" to picture(10,116,350,82,NocturneArt.EVEN)),
        Size.Large to mapOf("Clock" to type(15,70,250,92),"Date" to type(252,50,100,19,"Right"),"Date 2" to type(252,76,100,16,"Right","Month"),
            "Calendar" to picture(10,136,350,284)))
    private val column=week+mapOf(
        Size.Square to mapOf("Icon" to picture(20,18,22,22),"Clock" to type(17,86,150,56),
            "Date" to type(18,130,144,18),"Date 2" to type(18,153,144,15)),
        Size.Row to mapOf("Clock" to type(17,54,200,68),"Date" to type(222,42,130,18,"Right"),"Date 2" to type(222,67,130,15,"Right","Long date")),
        Size.Wide to mapOf("Icon" to picture(20,20,24,24),"Clock" to type(16,108,260,88),"Date" to type(18,176,208,18,option=TwoTone.DATE),
            "System info" to type(222,176,130,16,"Right")))
    private val split=week+mapOf(
        Size.Short to mapOf("Clock" to type(17,54,146,60,option=TwoTone.CLOCK)),
        Size.Row to mapOf("Clock" to type(17,55,200,72,option=TwoTone.CLOCK),"Date" to type(222,42,130,18,"Right"),
            "Date 2" to type(222,67,130,15,"Right","Long date")))

    private val factories=mutableMapOf<String,Map<String,CanvasLayer>>()
    private fun sheet(name:String)=when(name){"Week"->week;"Column"->column;"Split"->split;else->null}
    @Synchronized private fun factory(name:String)=factories.getOrPut(name){
        keyed(when(name){in clocks->FirstPage.time();else->Preset()}.layers)
    }

    /** Names layers by kind and order, which survives edits to their content. */
    private fun keyed(layers:List<CanvasLayer>):Map<String,CanvasLayer> {
        val seen=mutableMapOf<String,Int>()
        return layers.associateBy{val n=(seen[it.kind]?:0)+1;seen[it.kind]=n;if(n==1)it.kind else it.kind+" "+n}
    }
    private fun near(a:Float,b:Float)=kotlin.math.abs(a-b)<.002f
    private fun same(a:CanvasLayer,b:CanvasLayer)=near(a.x,b.x) && near(a.y,b.y) && near(a.width,b.width) && near(a.height,b.height) &&
        a.rotation==0 && a.displayOn==b.displayOn && a.wideBox?.let{v->b.wideBox?.let{near(v.x,it.x) && near(v.y,it.y) && near(v.width,it.width) && near(v.height,it.height)}}==true

    /** False once someone has moved, added or reordered layers. */
    fun follows(p:Preset):Boolean {
        if(sheet(p.kit.home.sizes)==null)return false
        val base=factory(p.kit.home.sizes)
        return keyed(p.layers).all{(key,l)->base[key]?.let{same(l,it)}==true && l.showWhen=="Always"}
    }

    /** Null when the design has no composed layouts, or its saved positions should win. */
    fun arrange(p:Preset,width:Int,height:Int):Preset? {
        if(width<=0 || height<=0 || !follows(p))return null
        val sheet=sheet(p.kit.home.sizes)?:return null
        val base=factory(p.kit.home.sizes)
        val current=keyed(p.layers)
        val size=size(width,height)
        val spots=sheet.getValue(size)
        val fit=minOf(width.toFloat()/size.width,height.toFloat()/size.height)
        val layers=current.mapNotNull{(key,l)->
            val s=spots[key]?:return@mapNotNull null
            // Type keeps any enlargement chosen in the editor. Its box leaves room for accents and descenders.
            val scaled=if(s.type==0)l.size else (s.type*fit*l.size/base.getValue(key).size).toInt().coerceAtLeast(9)
            val tall=if(s.type==0)s.height.toFloat() else s.type*1.36f
            l.copy(x=s.x.toFloat()/size.width,y=(s.middle-tall/2)/size.height,width=s.width.toFloat()/size.width,height=tall/size.height,
                size=scaled,align=if(s.type==0 || l.align!=base.getValue(key).align)l.align else s.align,
                option=if(s.option.isEmpty() || l.option!=base.getValue(key).option)l.option else s.option,displayOn="Both")
        }
        return p.copy(layout=p.layout.copy(horizontal=0,vertical=0,edge=false),layers=layers)
    }
}
