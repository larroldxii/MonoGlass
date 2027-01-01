package com.l4rxi.monoglass

/**
 * Main gallery widgets with a layout composed for each home screen size, instead of two layouts stretched to fit.
 * The layers stay the same everywhere, so edits to text, color and taps carry over. Once someone moves a layer,
 * their positions win and the composed layouts step aside.
 */
internal object SizeForms {
    /** Looks for the clock. Week covers every size, and the others use it where they have no layout of their own. */
    val clocks=listOf("Week","Column","Split")
    val weathers=listOf("Now","Hours","Range")
    val batteries=listOf("Level","Ring","Cells")
    val names=clocks+weathers+batteries
    /** The designs to offer for a widget that follows a composed layout, with a heading. */
    fun looks(p:Preset)=if(!follows(p))null else when(p.kit.home.sizes){
        in clocks->"Clock design" to clocks
        in weathers->"Weather design" to weathers
        in batteries->"Battery design" to batteries
        else->null
    }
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
    private class Spot(val x:Int,val middle:Int,val width:Int,val type:Int,val align:String,val height:Int,val option:String,val value:String)
    private fun type(x:Int,middle:Int,width:Int,size:Int,align:String="Left",option:String="",value:String="",height:Int=0)=Spot(x,middle,width,size,align,height,option,value)
    private fun picture(x:Int,y:Int,width:Int,height:Int,option:String="",value:String="")=Spot(x,y+height/2,width,0,"",height,option,value)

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

    // Weather layers in order: sky, temperature, condition, humidity, wide hours, high and low, feels like, wind, chart.
    private const val SKY="Weather"
    private const val HEAT="Weather 2"
    private const val TEXT="Weather 3"
    private const val DAMP="Weather 4"
    private const val PEAKS="Weather 6"
    private const val FEELS="Weather 7"
    private const val WIND="Weather 8"
    private const val CHART="Weather 9"
    private fun heat(x:Int,middle:Int,width:Int,size:Int)=type(x,middle,width,size,value=WeatherCharts.BARE)
    private fun stat(x:Int,y:Int,width:Int,align:String)=type(x,y+21,width,15,align,value=WeatherCharts.STAT,height=42)
    private fun hourly(x:Int,y:Int,width:Int,height:Int,kind:String)=picture(x,y,width,height,"Hourly",kind)
    private val heading=mapOf(HEAT to heat(16,70,172,92),SKY to picture(186,45,48,48),
        TEXT to type(236,49,116,19,"Right"),PEAKS to type(222,76,130,16,"Right"))

    private val now=mapOf(
        Size.Short to mapOf(HEAT to heat(17,43,110,46),SKY to picture(128,22,34,34),TEXT to type(18,82,60,15),PEAKS to type(74,82,88,14,"Right")),
        Size.Square to mapOf(SKY to picture(15,15,34,34),HEAT to heat(17,87,146,58),TEXT to type(18,131,144,18),DAMP to type(18,154,144,15)),
        Size.Row to mapOf(HEAT to heat(17,54,128,68),SKY to picture(142,32,44,44),TEXT to type(206,42,146,18,"Right"),PEAKS to type(206,67,146,15,"Right")),
        Size.Wide to mapOf(SKY to picture(14,15,36,36),HEAT to heat(16,106,200,88),TEXT to type(18,176,232,20,value=WeatherCharts.LINE),
            FEELS to stat(252,22,100,"Right"),DAMP to stat(252,80,100,"Right"),WIND to stat(252,138,100,"Right")),
        Size.Large to mapOf(SKY to picture(14,16,40,40),HEAT to heat(15,114,240,104),TEXT to type(18,191,334,21,value=WeatherCharts.LINE),
            CHART to hourly(8,232,354,76,WeatherCharts.HOURS),
            FEELS to stat(18,350,108,"Left"),DAMP to stat(140,350,108,"Left"),WIND to stat(258,350,104,"Left")))
    private val hours=mapOf(
        Size.Short to mapOf(HEAT to heat(17,31,100,34),SKY to picture(130,14,34,34),CHART to hourly(10,56,160,40,WeatherCharts.GLANCE)),
        Size.Square to mapOf(HEAT to heat(17,44,106,48),SKY to picture(122,23,42,42),TEXT to type(18,82,144,16),CHART to hourly(10,102,160,64,WeatherCharts.HOURS)),
        Size.Row to mapOf(HEAT to heat(17,45,100,46),TEXT to type(18,80,98,15),CHART to hourly(120,18,242,72,WeatherCharts.HOURS)),
        Size.Wide to mapOf(HEAT to heat(16,57,136,70),SKY to picture(150,36,44,44),TEXT to type(206,42,146,19,"Right"),PEAKS to type(206,69,146,16,"Right"),
            CHART to hourly(8,114,354,82,WeatherCharts.HOURS)),
        Size.Large to heading+mapOf(CHART to hourly(8,136,354,82,WeatherCharts.HOURS),"Weather 10" to picture(20,244,330,172,value=WeatherCharts.DAYS)))
    private val range=mapOf(
        Size.Short to mapOf(HEAT to heat(17,36,110,38),SKY to picture(128,18,36,36),CHART to picture(20,64,140,32,"Today high / low",WeatherCharts.TODAY)),
        Size.Square to mapOf(HEAT to heat(17,42,100,44),SKY to picture(124,22,40,40),CHART to hourly(10,76,160,92,WeatherCharts.BARS)),
        Size.Row to mapOf(HEAT to heat(17,46,110,54),TEXT to type(18,83,104,15),CHART to hourly(130,10,232,90,WeatherCharts.BARS)),
        Size.Wide to mapOf(HEAT to heat(16,59,130,70),SKY to picture(14,98,42,42),TEXT to type(18,161,120,19),PEAKS to type(18,186,120,15),
            CHART to hourly(142,18,220,180,WeatherCharts.BARS)),
        Size.Large to heading+mapOf(CHART to picture(20,136,330,276)))

    // Battery layers in order: percent, charge picture; status, temperature, other readings.
    private const val CHARGE="Battery 2"
    private const val STATUS="System info"
    private const val WARMTH="System info 2"
    private const val MORE="System info 3"
    private fun words(x:Int,middle:Int,width:Int,size:Int,align:String="Left")=type(x,middle,width,size,align,value=BatteryParts.PLAIN)
    private fun charge(x:Int,y:Int,width:Int,height:Int,kind:String)=picture(x,y,width,height,value=kind)

    private val level=mapOf(
        Size.Short to mapOf("Battery" to type(17,42,106,44),"Icon" to picture(136,29,24,24),CHARGE to charge(20,78,140,6,BatteryParts.LINE)),
        Size.Square to mapOf("Icon" to picture(18,18,28,28),"Battery" to type(17,86,146,56),STATUS to words(18,130,144,18),
            CHARGE to charge(20,151,140,6,BatteryParts.LINE)),
        Size.Row to mapOf("Battery" to type(17,53,180,64),STATUS to words(206,39,146,18,"Right"),WARMTH to words(206,63,146,15,"Right"),
            CHARGE to charge(210,82,140,6,BatteryParts.LINE)),
        Size.Wide to mapOf("Icon" to picture(18,20,30,30),"Battery" to type(16,106,226,88),STATUS to stat(232,62,120,"Right"),WARMTH to stat(232,112,120,"Right"),
            CHARGE to charge(20,178,330,8,BatteryParts.LINE)),
        Size.Large to mapOf("Icon" to picture(18,22,32,32),"Battery" to type(15,122,330,112),STATUS to words(18,200,330,22),
            CHARGE to charge(20,226,330,10,BatteryParts.LINE),MORE to charge(20,250,330,168,BatteryParts.LIST)))
    private val ring=mapOf(
        Size.Short to mapOf(CHARGE to charge(18,18,72,72,BatteryParts.RING),"Icon" to picture(41,41,26,26),"Battery" to type(102,41,70,30),
            STATUS to words(102,71,70,13)),
        Size.Square to mapOf(CHARGE to charge(20,20,140,140,BatteryParts.RING),"Battery" to type(40,90,100,36,"Center"),"Icon" to picture(79,118,22,22)),
        Size.Row to mapOf(CHARGE to charge(18,16,76,76,BatteryParts.RING),"Battery" to type(28,54,56,20,"Center"),
            "Text" to type(106,44,84,18),STATUS to words(106,66,84,15),MORE to charge(206,16,148,76,BatteryParts.SECOND)),
        Size.Wide to mapOf(CHARGE to charge(26,26,164,164,BatteryParts.RING),"Battery" to type(48,108,120,44,"Center"),"Icon" to picture(96,142,24,24),
            STATUS to words(212,54,142,21),WARMTH to stat(212,82,140,"Left"),MORE to charge(214,138,138,42,BatteryParts.FACT)),
        Size.Large to mapOf(CHARGE to charge(67,34,236,236,BatteryParts.RING),"Battery" to type(95,150,180,66,"Center"),STATUS to words(105,203,160,17,"Center"),
            MORE to charge(20,296,330,104,BatteryParts.TRIO)))
    private val cells=mapOf(
        Size.Short to mapOf("Battery" to type(17,34,106,36),"Icon" to picture(134,20,28,28),CHARGE to charge(18,66,144,24,BatteryParts.CELLS)),
        Size.Square to mapOf("Battery" to type(17,44,146,48),STATUS to words(18,84,144,16),CHARGE to charge(18,110,144,50,BatteryParts.CELLS)),
        Size.Row to mapOf("Battery" to type(17,45,114,46),STATUS to words(18,82,112,15),CHARGE to charge(138,26,214,56,BatteryParts.CELLS)),
        Size.Wide to mapOf("Battery" to type(16,58,200,72),STATUS to words(212,42,140,19,"Right"),WARMTH to words(212,68,140,16,"Right"),
            CHARGE to charge(18,116,334,80,BatteryParts.CELLS)),
        Size.Large to mapOf("Battery" to type(15,72,226,96),STATUS to words(226,50,126,19,"Right"),WARMTH to words(226,76,126,16,"Right"),
            CHARGE to charge(20,148,330,266,BatteryParts.CELLS)))

    private val factories=mutableMapOf<String,Map<String,CanvasLayer>>()
    private fun sheet(name:String)=when(name){"Week"->week;"Column"->column;"Split"->split
        "Now"->now;"Hours"->hours;"Range"->range
        "Level"->level;"Ring"->ring;"Cells"->cells;else->null}
    @Synchronized private fun factory(name:String)=factories.getOrPut(name){
        keyed(when(name){in clocks->FirstPage.time();in weathers->FirstPage.weather();in batteries->FirstPage.battery();else->Preset()}.layers)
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
            val tall=if(s.height>0)s.height.toFloat() else s.type*1.36f
            l.copy(x=s.x.toFloat()/size.width,y=(s.middle-tall/2)/size.height,width=s.width.toFloat()/size.width,height=tall/size.height,
                size=scaled,align=if(s.type==0 || l.align!=base.getValue(key).align)l.align else s.align,
                option=if(s.option.isEmpty() || l.option!=base.getValue(key).option)l.option else s.option,value=if(s.value.isEmpty() || l.value!=base.getValue(key).value)l.value else s.value,displayOn="Both")
        }
        return p.copy(layout=p.layout.copy(horizontal=0,vertical=0,edge=false),layers=layers)
    }
}
