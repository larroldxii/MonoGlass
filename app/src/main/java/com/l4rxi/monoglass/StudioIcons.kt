package com.l4rxi.monoglass

import android.graphics.*

object StudioIcons {
    const val STROKE=1.8f
    val names=listOf("Music","Play","Pause","Previous","Next","Heart","Star","Home","Search","Settings","Camera","Mail","Phone","Battery","Wifi","Sun","Moon","Folder","Clock","Headphones","Check","Plus","Arrow","Cloud")
    private val cache=android.util.LruCache<String,Bitmap>(24)
    fun tile(name:String,radius:Int):Bitmap {
        val tile=Bitmap.createBitmap(256,256,Bitmap.Config.ARGB_8888)
        val canvas=Canvas(tile)
        val r=radius.coerceIn(0,128).toFloat()
        val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        paint.color=Color.BLACK
        canvas.drawRoundRect(0f,0f,256f,256f,r,r,paint)
        canvas.drawBitmap(requireNotNull(bitmap(name)),null,Rect(56,56,200,200),paint)
        return tile
    }
    fun bitmap(name:String):Bitmap? {
        if(name !in names && name !in listOf("Grid","Filters","Bulb","Thermometer","Drop","Calendar","Image","Memory","Alarm","Bolt"))return null
        cache.get(name)?.let{return it}
        val b=Bitmap.createBitmap(128,128,Bitmap.Config.ARGB_8888);val c=Canvas(b);c.scale(5.333333f,5.333333f)
        val p=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=Color.WHITE;style=Paint.Style.STROKE;strokeWidth=STROKE;strokeCap=Paint.Cap.ROUND;strokeJoin=Paint.Join.ROUND}
        fun line(x:Float,y:Float,x2:Float,y2:Float)=c.drawLine(x,y,x2,y2,p)
        fun circle(x:Float,y:Float,r:Float)=c.drawCircle(x,y,r,p)
        fun rect(l:Float,t:Float,r:Float,bt:Float,rad:Float=2f)=c.drawRoundRect(l,t,r,bt,rad,rad,p)
        fun path(vararg points:Float,closed:Boolean=false,fill:Boolean=false){
            val shape=Path();shape.moveTo(points[0],points[1]);for(i in 2 until points.size step 2)shape.lineTo(points[i],points[i+1]);if(closed)shape.close()
            if(fill)p.style=Paint.Style.FILL;c.drawPath(shape,p);p.style=Paint.Style.STROKE
        }
        when(name){
            "Calendar"->{rect(3f,5f,21f,21f);line(3f,10f,21f,10f);line(8f,2.5f,8f,6f);line(16f,2.5f,16f,6f)}
            "Bolt"->path(13f,2.5f,5.5f,13.5f,11f,13.5f,10f,21.5f,18f,10f,12.5f,10f,closed=true)
            "Alarm"->{circle(12f,13f,7.5f);path(12f,9f,12f,13f,14.5f,14.5f);line(4f,5.5f,7f,3f);line(20f,5.5f,17f,3f)}
            "Image"->{rect(3f,3f,21f,21f);path(6f,17f,10f,12f,13f,15f,15f,13f,18f,17f,closed=true,fill=true)}
            "Memory"->{
                rect(6f,6f,18f,18f);rect(10f,10f,14f,14f,.5f)
                for(n in listOf(9f,15f)){line(n,2.5f,n,6f);line(n,18f,n,21.5f);line(2.5f,n,6f,n);line(18f,n,21.5f,n)}
            }
            "Bulb"->{
                c.drawPath(Path().apply{moveTo(9f,18f);cubicTo(9f,14f,5f,14f,5f,9f);cubicTo(5f,0f,19f,0f,19f,9f);cubicTo(19f,14f,15f,14f,15f,18f);close()},p)
                line(10f,21f,14f,21f)
            }
            "Thermometer"->{
                c.drawPath(Path().apply{
                    moveTo(9f,13f);lineTo(9f,5f);arcTo(9f,2f,15f,8f,180f,180f,false)
                    lineTo(15f,13f);arcTo(7f,12f,17f,22f,-53.13f,286.26f,false);close()
                },p)
                line(12f,9f,12f,17f);p.style=Paint.Style.FILL;circle(12f,17f,2f)
            }
            "Drop"->c.drawPath(Path().apply{moveTo(12f,2f);quadTo(5f,11f,5f,15f);cubicTo(5f,24f,19f,24f,19f,15f);quadTo(19f,11f,12f,2f)},p)
            "Grid"->for(x in listOf(3f,14f))for(y in listOf(3f,14f))rect(x,y,x+7,y+7,1f)
            "Filters"->{
                line(3f,7f,6f,7f);circle(9f,7f,3f);line(12f,7f,21f,7f)
                line(3f,17f,12f,17f);circle(15f,17f,3f);line(18f,17f,21f,17f)
            }
            "Music"->{path(9f,17f,9f,5f,20f,3f,20f,15f);line(9f,8f,20f,6f);circle(6f,18f,3f);circle(17f,16f,3f)}
            "Play"->path(8f,4f,20f,12f,8f,20f,closed=true,fill=true)
            "Pause"->{p.style=Paint.Style.FILL;rect(6f,5f,10f,19f,1f);rect(14f,5f,18f,19f,1f)}
            "Previous"->{line(5f,5f,5f,19f);path(19f,5f,8f,12f,19f,19f,closed=true,fill=true)}
            "Next"->{line(19f,5f,19f,19f);path(5f,5f,16f,12f,5f,19f,closed=true,fill=true)}
            "Heart"->{val a=Path().apply{moveTo(12f,21f);cubicTo(-4f,11f,4f,-1f,12f,7f);cubicTo(20f,-1f,28f,11f,12f,21f);close()};c.drawPath(a,p)}
            "Star"->{val a=Path();for(i in 0..9){val t=-Math.PI/2+i*Math.PI/5;val r=if(i%2==0)9f else 4f;val x=12f+r*kotlin.math.cos(t).toFloat();val y=12f+r*kotlin.math.sin(t).toFloat();if(i==0)a.moveTo(x,y)else a.lineTo(x,y)};a.close();c.drawPath(a,p)}
            "Home"->{path(3f,11f,12f,3f,21f,11f);path(5f,10f,5f,21f,10f,21f,10f,15f,14f,15f,14f,21f,19f,21f,19f,10f)}
            "Search"->{circle(10.5f,10.5f,7.5f);line(16f,16f,21f,21f)}
            "Settings"->{circle(12f,12f,6f);circle(12f,12f,2.5f);for(i in 0..7){val a=i*Math.PI/4;val x=kotlin.math.cos(a).toFloat();val y=kotlin.math.sin(a).toFloat();line(12+6*x,12+6*y,12+9*x,12+9*y)}}
            "Camera"->{rect(3f,7f,21f,20f);path(7f,7f,9f,4f,15f,4f,17f,7f);circle(12f,13f,3.5f)}
            "Mail"->{rect(3f,5f,21f,19f);path(3f,6f,12f,13f,21f,6f)}
            "Phone"->{rect(7f,2f,17f,22f,2f);line(10f,18f,14f,18f)}
            "Battery"->{rect(2f,7f,19f,17f,2f);line(22f,10.5f,22f,13.5f);p.style=Paint.Style.FILL;rect(4.5f,9.5f,14f,14.5f,1f)}
            "Wifi"->{
                for(r in listOf(13f,9f,5f))c.drawArc(12-r,19-r,12+r,19+r,222f,96f,false,p)
                p.style=Paint.Style.FILL;circle(12f,19f,1.4f)
            }
            "Sun"->{circle(12f,12f,4f);for(i in 0..7){val a=i*Math.PI/4;val x=kotlin.math.cos(a).toFloat();val y=kotlin.math.sin(a).toFloat();line(12+7*x,12+7*y,12+10*x,12+10*y)}}
            "Moon"->{val a=Path().apply{moveTo(13f,3f);cubicTo(4f,4f,1f,12f,6f,18f);cubicTo(11f,24f,20f,21f,21f,13f);cubicTo(12f,18f,7f,9f,13f,3f);close()};c.drawPath(a,p)}
            "Folder"->path(3f,6f,10f,6f,12f,9f,21f,9f,21f,20f,3f,20f,closed=true)
            "Clock"->{circle(12f,12f,9f);path(12f,6f,12f,12f,16f,14f)}
            "Headphones"->{c.drawArc(4f,3f,20f,19f,180f,180f,false,p);rect(3f,11f,7f,20f);rect(17f,11f,21f,20f)}
            "Check"->path(4f,12f,10f,18f,20f,6f)
            "Plus"->{line(12f,4f,12f,20f);line(4f,12f,20f,12f)}
            "Arrow"->{line(3f,12f,21f,12f);path(14f,5f,21f,12f,14f,19f)}
            "Cloud"->{val a=Path().apply{moveTo(6f,19f);cubicTo(-1f,19f,0f,9f,7f,9f);cubicTo(9f,1f,18f,3f,18f,10f);cubicTo(26f,10f,24f,19f,18f,19f);close()};c.drawPath(a,p)}
        }
        cache.put(name,b);return b
    }
}
