package com.l4rxi.monoglass

import android.graphics.*
import org.json.*
import kotlin.math.*

internal object StudioPaper {
    val styles=listOf("Graphite","Orbit","Ridges","Grid","Silk")
    fun bitmap(style:String,w:Int,h:Int):Bitmap{
        val bitmap=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888)
        val c=Canvas(bitmap)
        c.scale(w/540f,h/1080f)
        val p=Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader=LinearGradient(0f,0f,540f,1080f,0xff292929.toInt(),Color.BLACK,Shader.TileMode.CLAMP)
        c.drawRect(0f,0f,540f,1080f,p)
        p.shader=null
        p.style=Paint.Style.STROKE
        p.strokeWidth=1.1f
        p.color=Color.WHITE
        when(style){
            "Orbit"->repeat(92){i->
                p.alpha=12+(i%24)*2
                c.drawCircle(438f,755f,70f+i*7.2f,p)
            }
            "Ridges"->repeat(90){i->
                p.alpha=20+i%40
                c.drawPath(Path().apply{
                    moveTo(-30f,430f+i*7)
                    cubicTo(165f,610f+i*4,302f,120f+i*12,580f,300f+i*9)
                },p)
            }
            "Grid"->{
                p.style=Paint.Style.FILL
                for(y in 0..60)for(x in 0..30){
                    p.alpha=18+((sin(x*.15+y*.11)+1)*22).toInt()
                    c.drawCircle(x*18f,y*18f,1.6f,p)
                }
            }
            "Silk"->repeat(65){i->
                p.alpha=18+i%32
                c.drawPath(Path().apply{
                    moveTo(-65f+i*8,-10f)
                    cubicTo(640f-i*7,330f,-200f+i*9,580f,130f+i*9,1085f)
                },p)
            }
        }
        return bitmap
    }
}

internal data class SetupPack(val columns:Int,val format:String,val dual:Boolean,val paper:String,
    val transparent:Boolean,val lock:Boolean,val placed:List<Placement>){
    fun json(items:List<Preset>):JSONObject {
        require(items.isNotEmpty() && items.size==placed.size)
        return JSONObject().put("columns",columns).put("format",format).put("dual",dual)
            .put("paper",paper).put("transparent",transparent).put("lock",lock)
            .put("positions",JSONArray(items.map{p->
                val item=placed.single{it.id==p.id}
                "${item.x},${item.y},${item.w},${item.h},${p.id}"
            }))
    }
    companion object {
        fun read(json:JSONObject,items:List<Preset>):SetupPack{
            val columns=json.getInt("columns")
            val format=json.getString("format")
            val paper=json.getString("paper")
            require(columns in 4..6 && format in listOf("Cover","Unfolded","Landscape","Tablet") && paper in StudioPaper.styles)
            val rows=json.getJSONArray("positions")
            require(items.size in 1..36 && rows.length()==items.size)
            val placed=mutableListOf<Placement>()
            items.forEachIndexed{i,p->
                val v=rows.getString(i).split(",",limit=5)
                require(v.size==5)
                val item=Placement(p.id,v[0].toInt(),v[1].toInt(),v[2].toInt(),v[3].toInt())
                require(item.x in 0..5 && item.y in 0..5 && item.w in 1..columns && item.h in 1..6 && item.fits(columns,placed))
                placed.add(item)
            }
            return SetupPack(columns,format,json.optBoolean("dual"),paper,json.optBoolean("transparent"),json.optBoolean("lock"),placed)
        }
    }
}
