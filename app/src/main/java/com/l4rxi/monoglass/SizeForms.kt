package com.l4rxi.monoglass

/**
 * Main gallery widgets with a layout composed for each home screen size, instead of two layouts stretched to fit.
 * The layers stay the same everywhere, so edits to text, color and taps carry over. Once someone moves a layer,
 * their positions win and the composed layouts step aside.
 */
internal object SizeForms {
    const val CLOCK="Clock"
    val names=listOf(CLOCK)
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
    private class Spot(val x:Int,val middle:Int,val width:Int,val type:Int,val align:String="Left",val height:Int=0)
    private fun type(x:Int,middle:Int,width:Int,size:Int,align:String="Left")=Spot(x,middle,width,size,align)
    private fun picture(x:Int,y:Int,width:Int,height:Int)=Spot(x,y+height/2,width,0,height=height)

    private val clock=mapOf(
        Size.Short to mapOf("Clock" to type(16,45,150,46),"Date" to type(18,82,90,15),"Date 2" to type(92,82,70,15,"Right")),
        Size.Square to mapOf("Icon" to picture(20,18,22,22),"Clock" to type(17,86,150,56),
            "Date" to type(18,130,144,18),"Date 2" to type(18,153,144,15)),
        Size.Row to mapOf("Clock" to type(17,54,220,68),"Date" to type(232,42,120,18,"Right"),"Date 2" to type(232,66,120,15,"Right")),
        Size.Wide to mapOf("Icon" to picture(20,20,24,24),"Clock" to type(16,108,260,88),"Date" to type(18,166,120,20),
            "Date 2" to type(18,191,120,16),"Icon 2" to picture(331,157,18,18),"System info" to type(236,191,116,16,"Right")),
        Size.Large to mapOf("Clock" to type(15,76,300,102),"Date" to type(18,141,150,20),"Date 2" to type(18,166,150,16),
            "Icon 2" to picture(331,132,18,18),"System info" to type(236,166,116,16,"Right"),"Calendar" to picture(10,190,350,232)))

    private val factories=mutableMapOf<String,Map<String,CanvasLayer>>()
    private fun sheet(name:String)=when(name){CLOCK->clock;else->null}
    @Synchronized private fun factory(name:String)=factories.getOrPut(name){
        keyed(when(name){CLOCK->FirstPage.time();else->Preset()}.layers)
    }

    /** Names layers by kind and order, which survives edits to their content. */
    private fun keyed(layers:List<CanvasLayer>):Map<String,CanvasLayer> {
        val seen=mutableMapOf<String,Int>()
        return layers.associateBy{val n=(seen[it.kind]?:0)+1;seen[it.kind]=n;if(n==1)it.kind else it.kind+" "+n}
    }
    private fun near(a:Float,b:Float)=kotlin.math.abs(a-b)<.002f
    private fun same(a:CanvasLayer,b:CanvasLayer)=near(a.x,b.x) && near(a.y,b.y) && near(a.width,b.width) && near(a.height,b.height) &&
        a.rotation==0 && a.displayOn==b.displayOn && a.wideBox?.let{v->b.wideBox?.let{near(v.x,it.x) && near(v.y,it.y) && near(v.width,it.width) && near(v.height,it.height)}}==true

    /** Null when the design has no composed layouts, or someone has moved, added or reordered its layers. */
    fun arrange(p:Preset,width:Int,height:Int):Preset? {
        val sheet=sheet(p.kit.home.sizes)?:return null
        if(width<=0 || height<=0)return null
        val base=factory(p.kit.home.sizes)
        val current=keyed(p.layers)
        if(current.any{(key,l)->base[key]?.let{same(l,it)}!=true || l.showWhen!="Always"})return null
        val size=size(width,height)
        val spots=sheet.getValue(size)
        val fit=minOf(width.toFloat()/size.width,height.toFloat()/size.height)
        val layers=current.mapNotNull{(key,l)->
            val s=spots[key]?:return@mapNotNull null
            // Type keeps any enlargement chosen in the editor. Its box leaves room for accents and descenders.
            val scaled=if(s.type==0)l.size else (s.type*fit*l.size/base.getValue(key).size).toInt().coerceAtLeast(9)
            val tall=if(s.type==0)s.height.toFloat() else s.type*1.36f
            l.copy(x=s.x.toFloat()/size.width,y=(s.middle-tall/2)/size.height,width=s.width.toFloat()/size.width,height=tall/size.height,
                size=scaled,align=if(s.type==0 || l.align!=base.getValue(key).align)l.align else s.align,displayOn="Both")
        }
        return p.copy(layout=p.layout.copy(horizontal=0,vertical=0,edge=false),layers=layers)
    }
}
