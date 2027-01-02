package com.l4rxi.monoglass

import android.graphics.*
import kotlin.math.min

/** The sized photo mosaics. [SizeForms] names the look and size in the collage's option. */
internal object MosaicArt {
    private const val LEAD="Lead"
    private const val PRINTS="Prints"
    fun option(look:String,size:SizeForms.Size)="$look ${size.name}"
    private val options=listOf(LEAD,PRINTS).flatMap{look->SizeForms.Size.entries.map{option(look,it)}}.toSet()
    fun supports(option:String)=option in options
    private const val paper=0xfff4f1ea.toInt()
    private const val gap=4f

    /** A plain rectangle, so that layouts can be checked without Android. */
    class Box(val left:Float,val top:Float,val right:Float,val bottom:Float){
        fun width()=right-left
        fun height()=bottom-top
        fun centerX()=(left+right)/2
        fun centerY()=(top+bottom)/2
    }

    /** [index] is the photo it shows. [turn] is in degrees. */
    class Spot(val index:Int,val box:Box,val turn:Float=0f)

    /** Where each photo goes on a card of [w] by [h], drawn in order. A few photos fill the card as well as many do. */
    fun spots(option:String,w:Float,h:Float,count:Int):List<Spot>{
        val size=SizeForms.Size.valueOf(option.substringAfterLast(' '))
        return if(count<=0)emptyList() else if(option.startsWith(LEAD))lead(size,w,h,count) else prints(size,w,h,count)
    }

    private fun lead(size:SizeForms.Size,w:Float,h:Float,count:Int):List<Spot>{
        val pad=6f
        val all=Box(pad,pad,w-pad,h-pad)
        if(count==1)return listOf(Spot(0,all))
        val out=mutableListOf<Spot>()
        fun across(from:Int,number:Int,area:Box){
            val wide=(area.width()-gap*(number-1))/number
            repeat(number){out+=Spot(from+it,Box(area.left+it*(wide+gap),area.top,area.left+it*(wide+gap)+wide,area.bottom))}
        }
        fun down(from:Int,number:Int,area:Box){
            val tall=(area.height()-gap*(number-1))/number
            repeat(number){out+=Spot(from+it,Box(area.left,area.top+it*(tall+gap),area.right,area.top+it*(tall+gap)+tall))}
        }
        fun beside(share:Float)=(all.left+all.width()*share).let{x->out+=Spot(0,Box(all.left,all.top,x,all.bottom));Box(x+gap,all.top,all.right,all.bottom)}
        fun below(share:Float)=(all.top+all.height()*share).let{y->out+=Spot(0,Box(all.left,all.top,all.right,y));Box(all.left,y+gap,all.right,all.bottom)}
        when(size){
            SizeForms.Size.Short->down(1,min(count-1,2),beside(.655f))
            SizeForms.Size.Wide->down(1,min(count-1,2),beside(.655f))
            SizeForms.Size.Square->across(1,min(count-1,2),below(.655f))
            SizeForms.Size.Row->beside(.475f).let{rest->
                if(count<=3)across(1,count-1,rest)
                else{
                    val x=rest.centerX()
                    out+=Spot(1,Box(rest.left,rest.top,x-gap/2,rest.bottom))
                    down(2,2,Box(x+gap/2,rest.top,rest.right,rest.bottom))
                }
            }
            SizeForms.Size.Large->below(.56f).let{rest->
                if(count<=4)across(1,count-1,rest)
                else{
                    across(1,2,Box(rest.left,rest.top,rest.right,rest.centerY()-gap/2))
                    across(3,min(count-3,3),Box(rest.left,rest.centerY()+gap/2,rest.right,rest.bottom))
                }
            }
        }
        return out
    }

    private fun prints(size:SizeForms.Size,w:Float,h:Float,count:Int):List<Spot>{
        // Sheets were drawn on the plain size and keep their shape on taller or wider cards.
        val unit=min(w/size.width,h/size.height)
        fun sheet(i:Int,x:Float,y:Float,width:Float,height:Float,turn:Float)=
            Spot(i,Box(w/2+(x-width/2)*unit,h/2+(y-height/2)*unit,w/2+(x+width/2)*unit,h/2+(y+height/2)*unit),turn)
        val tall=1.17f
        if(count==1){
            val side=when(size){SizeForms.Size.Short,SizeForms.Size.Row->78f;SizeForms.Size.Square->128f;SizeForms.Size.Wide->158f;SizeForms.Size.Large->290f}
            return listOf(sheet(0,0f,0f,side,side*tall,-3f))
        }
        if(size==SizeForms.Size.Row){
            val number=min(count,5)
            val order=listOf(listOf(1,2),listOf(1,0,2),listOf(1,2,0,3),listOf(1,2,0,3,4))[number-2].let{if(number==2)listOf(0,1) else it}
            val turns=listOf(-7f,5f,-2f,6f,-5f)
            val step=if(number<=3)78f else 67f
            return order.mapIndexed{i,photo->sheet(photo,(i-(number-1)/2f)*step,if(photo==0)-1f else 0f,if(photo==0)70f else 67f,(if(photo==0)70f else 67f)*tall,turns[i])}
        }
        if(size==SizeForms.Size.Large && count>=4)return buildList{
            val corners=if(count>=5)listOf(1,2,3,4) else listOf(0,1,2,3)
            add(sheet(corners[0],-82f,-99f,158f,184f,-7f));add(sheet(corners[1],84f,-95f,158f,184f,6f))
            add(sheet(corners[2],-84f,97f,158f,184f,5f));add(sheet(corners[3],86f,101f,158f,184f,-6f))
            if(count>=5)add(sheet(0,0f,4f,170f,198f,-2f))
        }
        if(count==2)return when(size){
            SizeForms.Size.Short->listOf(sheet(1,34f,1f,70f,82f,6f),sheet(0,-34f,-1f,70f,82f,-5f))
            SizeForms.Size.Wide->listOf(sheet(1,72f,2f,142f,166f,6f),sheet(0,-72f,-2f,142f,166f,-5f))
            SizeForms.Size.Large->listOf(sheet(1,54f,78f,200f,234f,6f),sheet(0,-54f,-76f,200f,234f,-5f))
            else->listOf(sheet(1,32f,24f,94f,110f,7f),sheet(0,-32f,-20f,94f,110f,-6f))
        }
        return when(size){
            SizeForms.Size.Short->listOf(sheet(1,-48f,0f,64f,76f,-8f),sheet(2,48f,0f,64f,76f,7f),sheet(0,1f,0f,70f,84f,-1f))
            SizeForms.Size.Wide->listOf(sheet(1,-103f,0f,124f,146f,-8f),sheet(2,103f,0f,124f,146f,7f),sheet(0,0f,0f,134f,158f,-1f))
            SizeForms.Size.Large->listOf(sheet(1,-70f,-80f,176f,206f,-9f),sheet(2,72f,-70f,176f,206f,8f),sheet(0,-2f,62f,196f,230f,-2f))
            else->listOf(sheet(1,-32f,-20f,88f,104f,-9f),sheet(2,34f,-14f,88f,104f,8f),sheet(0,-1f,22f,94f,110f,-2f))
        }
    }

    /** [photo] draws one picture into a box with a corner radius, both in pixels. */
    fun draw(c:Canvas,r:RectF,option:String,count:Int,radius:Int,opacity:Int,photo:(Int,RectF,Float)->Unit){
        val size=SizeForms.Size.valueOf(option.substringAfterLast(' '))
        val unit=min(r.width()/size.width,r.height()/size.height)
        if(unit<=0)return
        val p=Paint(Paint.ANTI_ALIAS_FLAG)
        for(s in spots(option,r.width()/unit,r.height()/unit,count)){
            val box=RectF(r.left+s.box.left*unit,r.top+s.box.top*unit,r.left+s.box.right*unit,r.top+s.box.bottom*unit)
            if(option.startsWith(LEAD)){photo(s.index,box,radius*unit);continue}
            c.save();c.rotate(s.turn,box.centerX(),box.centerY())
            val small=box.width()
            p.color=paper;p.alpha=opacity*255/100
            p.setShadowLayer(small*.07f,0f,small*.015f,Color.argb(140*opacity/100,0,0,0))
            c.drawRoundRect(box,4*unit,4*unit,p)
            p.clearShadowLayer()
            val edge=small*.066f
            photo(s.index,RectF(box.left+edge,box.top+edge,box.right-edge,box.bottom-edge*2.5f),2*unit)
            c.restore()
        }
    }
}
