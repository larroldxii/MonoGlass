package com.l4rxi.monoglass

import android.graphics.*
import kotlin.math.*

// Render-only examples. Never pass these projections to the editor, a pack or a widget.
internal object GallerySamples {
    private val scenes=List(4){index->lazy{landscape(index)}}
    fun art(seed:Int)=scenes[Math.floorMod(seed,scenes.size)].value

    private val sleeves=List(3){i->lazy{
        val bitmap=Bitmap.createBitmap(400,400,Bitmap.Config.ARGB_8888)
        val c=Canvas(bitmap)
        c.drawColor(Color.rgb(24,24,24))
        val p=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=Color.WHITE;strokeWidth=2f;style=Paint.Style.STROKE}
        when(i){
            0->repeat(42){n->
                p.alpha=65+4*n
                c.drawCircle(195f+n,204f-n*2,24f+4*n,p)
            }
            1->repeat(42){n->
                c.save();c.rotate(n*3f,200f,200f)
                p.alpha=40+n*5
                c.drawRoundRect(44f+n*2,44f+n*2,356f-n*2,356f-n*2,24f,24f,p)
                c.restore()
            }
            else->repeat(44){n->
                p.alpha=60+4*n
                c.drawPath(Path().apply{
                    moveTo(-4f,100f+n*5)
                    cubicTo(140f,30f+n*10,260f,380f-n*6,404f,30f+n*8)
                },p)
            }
        }
        bitmap
    }}
    fun sleeve(name:String)=sleeves[Math.floorMod(name.hashCode(),sleeves.size)].value

    private fun landscape(index:Int):Bitmap {
        val b=Bitmap.createBitmap(480,480,Bitmap.Config.ARGB_8888)
        val c=Canvas(b)
        val p=Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader=LinearGradient(0f,0f,100f,365f,0xff262626.toInt(),0xffd7d7d7.toInt(),Shader.TileMode.CLAMP)
        c.drawPaint(p)
        p.shader=null
        p.color=0xfff8f8f8.toInt()
        c.drawCircle(125f+index*66f,142f+index*19f,if(index==2)104f else 62f,p)
        repeat(6){k->
            val path=Path().apply{
                moveTo(0f,480f)
                for(x in 0..480 step 2){
                    val t=x/83.0+index*4+k*2
                    val y=205+k*42+sin(t)*47+cos(t*2.42)*14+sin(t*6)*4+cos(t*19)*1.6
                    lineTo(x.toFloat(),y.toFloat())
                }
                lineTo(480f,480f);close()
            }
            val gray=145-26*k
            p.color=Color.rgb(gray,gray,gray)
            c.drawPath(path,p)
        }
        return b
    }

    val levels=mapOf("Battery" to .82f,"RAM used" to .46f,"Storage used" to .61f)
    val readings=mapOf("Battery" to "82%","RAM used" to "5.5 / 12 GiB","Storage used" to "156 / 256 GiB",
        "Battery temperature" to "29.4 °C","Charging status" to "On battery","Uptime" to "18h 42m")
    private fun percent(s:String)=listOf("battery" to 82,"ram" to 46,"storage" to 61).fold(s){text,(name,value)->
        text.replace(Regex("\\b$name\\b"),value.toString())
    }
    private fun reading(s:String)=Expressions.token.replace(s){percent(it.value)}

    fun weather(option:String)=when(option){
        "Feels like"->"66°F"
        "Condition"->"Clear"
        "Humidity"->"48% RH"
        "Wind"->"8 mph"
        "Today high / low"->"72° / 54°"
        "Rain chance"->"12%"
        "Sunrise"->"06:42"
        "Sunset"->"18:26"
        "Live capsule"->"UP NEXT\nDesign review"
        "Hourly","Forecast switch"->"12 PM   68°\n1 PM   69°\n2 PM   71°\n3 PM   72°\n4 PM   70°\n5 PM   68°"
        "Seven days"->"Mon   68°\nTue   69°\nWed   72°\nThu   71°\nFri   66°\nSat   70°\nSun   72°"
        else->"68°F"
    }

    fun project(p:Preset):Preset {
        var shortcut=0
        val icons=listOf("Camera","Music","Mail","Home","Phone","Search")
        return p.copy(layers=p.layers.map{raw->
            val l=if(raw.meter.isBlank())raw else raw.copy(meter=percent(raw.meter))
            when(l.kind){
                "Text"->l.copy(value=reading(l.value).replace("{remaining}","−2:18").replace("{elapsed}","1:42"))
                "App shortcut"->l.copy(glyph=icons[shortcut++%icons.size],iconTint=true)
                "System info"->when(l.option){
                    "Bluetooth battery"->l.copy(kind="Text",value="82%")
                    "Next alarm"->l.copy(kind="Text",value="Tue 06:45")
                    else->l
                }
                "Screen time"->l.copy(kind="Text",value="2h 14m")
                else->l
            }
        })
    }
}
