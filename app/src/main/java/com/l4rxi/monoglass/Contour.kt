package com.l4rxi.monoglass

import android.graphics.*
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.*

internal object Contour {
    fun vertices(data:String)=data.split(';').take(30).mapNotNull{point->
        val x=point.substringBefore(',').toIntOrNull()
        val y=point.substringAfter(',',"").toIntOrNull()
        if(x!=null && y!=null && x in 0..100 && y in 0..100)x to y else null
    }
    fun path(layer:CanvasLayer,r:RectF,scale:Float):Path{
        if(layer.shapeStyle=="Custom"){
            val points=vertices(layer.value)
            if(points.size>=3)return Path().apply{
                points.forEachIndexed{i,(u,v)->
                    val x=r.left+r.width()*u/100
                    val y=r.top+r.height()*v/100
                    if(i==0)moveTo(x,y) else lineTo(x,y)
                }
                close()
            }
        }
        return GlassEffects.shape(r,layer.shapeStyle,layer.radius*scale)
    }
    fun lettering(c:Canvas,r:RectF,l:CanvasLayer,paint:Paint){
        val text=l.value.replace('\n',' ')
        if(text.isBlank())return
        val sweep=if(l.option=="Circle")350f else 160f
        val radius=min(r.width(),r.height())*.39f
        paint.textSize=min(paint.textSize,radius*.27f)
        paint.textSize*=min(1f,radius*Math.toRadians(sweep.toDouble()).toFloat()/paint.measureText(text).coerceAtLeast(1f))
        paint.textAlign=Paint.Align.CENTER
        val path=Path().apply{
            addArc(RectF(r.centerX()-radius,r.centerY()-radius,r.centerX()+radius,r.centerY()+radius),270f-sweep/2,sweep)
        }
        c.drawTextOnPath(text,path,0f,0f,paint)
    }
    fun disc(c:Canvas,r:RectF,opacity:Int){
        val x=r.centerX();val y=r.centerY();val radius=min(r.width(),r.height())*.5f
        val p=Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader=SweepGradient(x,y,intArrayOf(Color.GRAY,Color.WHITE,Color.DKGRAY,Color.WHITE,Color.GRAY),null)
        p.alpha=opacity*255/100
        c.drawCircle(x,y,radius,p)
        p.shader=null;p.color=Color.BLACK;p.alpha=opacity*255/100
        c.drawCircle(x,y,radius*.18f,p)
        p.style=Paint.Style.STROKE;p.strokeWidth=radius*.007f;p.color=Color.WHITE;p.alpha=opacity
        for(f in listOf(.19f,.31f,.93f,.97f))c.drawCircle(x,y,radius*f,p)
    }
}

@Composable internal fun ShapeDesigner(layer:CanvasLayer,apply:(CanvasLayer)->Unit){
    var open by remember(layer.id){mutableStateOf(false)}
    TextButton({open=true}){Text("Draw custom shape")}
    if(!open)return
    var points by remember{mutableStateOf(Contour.vertices(layer.value))}
    AlertDialog(onDismissRequest={open=false},title={Text("Custom shape")},text={
        Column{
            Text("Tap corners in order. The last point joins the first. "+points.size+" / 30")
            androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().aspectRatio(1f)
                .background(androidx.compose.ui.graphics.Color(0xff191919)).pointerInput(Unit){
                    detectTapGestures{p->if(points.size<30)points=points+Pair((p.x*100/size.width).roundToInt().coerceIn(0,100),(p.y*100/size.height).roundToInt().coerceIn(0,100))}
                }){
                val ink=androidx.compose.ui.graphics.Color.White
                val nodes=points.map{(x,y)->Offset(size.width*x/100,size.height*y/100)}
                nodes.forEachIndexed{i,node->
                    drawCircle(ink,4.dp.toPx(),node)
                    drawLine(ink,node,nodes[(i+1)%nodes.size],1.dp.toPx())
                }
            }
            Row{
                TextButton({points=points.dropLast(1)},enabled=points.isNotEmpty()){Text("Undo point")}
                TextButton({points=emptyList()}){Text("Clear")}
            }
        }
    },confirmButton={TextButton({
        apply(layer.copy(shapeStyle="Custom",value=points.joinToString(";"){it.first.toString()+","+it.second},option=""))
        open=false
    },enabled=points.distinct().size>=3){Text("Use shape")}},dismissButton={TextButton({open=false}){Text("Cancel")}})
}
