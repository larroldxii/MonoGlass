package com.l4rxi.monoglass

import android.graphics.*
import kotlin.math.min

/** The sized photo mosaics. [SizeForms] names the look and size in the collage's option. */
internal object MosaicArt {
    const val GRID="Grid"
    const val LEAD="Lead"
    fun option(look:String,size:SizeForms.Size)="$look ${size.name}"
    private val options=listOf(GRID,LEAD).flatMap{look->SizeForms.Size.entries.map{option(look,it)}}.toSet()
    fun supports(option:String)=option in options
    /** The same space around the card and between photos. */
    const val gap=5f

    /** A plain rectangle, so that layouts can be checked without Android. */
    class Box(val left:Float,val top:Float,val right:Float,val bottom:Float){
        val width get()=right-left
        val height get()=bottom-top
    }

    /** Where each photo goes on a card of [w] by [h], the first photo first. */
    fun boxes(option:String,w:Float,h:Float,count:Int):List<Box>{
        val size=SizeForms.Size.valueOf(option.substringAfterLast(' '))
        val all=Box(gap,gap,w-gap,h-gap)
        // Some phones show a 2×2 widget taller than it is wide.
        val tall=all.height>all.width*1.1f
        return if(count<=0)emptyList() else if(count==1)listOf(all)
            else if(option.startsWith(GRID))rows(all,if(count==2 && tall)listOf(1,1) else grid(size,min(count,6))) else lead(size,all,min(count,6),tall)
    }

    private fun across(area:Box,number:Int):List<Box>{
        val wide=(area.width-gap*(number-1))/number
        return List(number){val x=area.left+it*(wide+gap);Box(x,area.top,x+wide,area.bottom)}
    }
    private fun down(area:Box,number:Int):List<Box>{
        val tall=(area.height-gap*(number-1))/number
        return List(number){val y=area.top+it*(tall+gap);Box(area.left,y,area.right,y+tall)}
    }
    private fun rows(area:Box,counts:List<Int>)=down(area,counts.size).zip(counts).flatMap{(row,number)->across(row,number)}

    /** How many photos each row holds, chosen so that no photo becomes a thin strip. */
    private fun grid(size:SizeForms.Size,count:Int)=when(size){
        SizeForms.Size.Row->listOf(count)
        SizeForms.Size.Short,SizeForms.Size.Wide->listOf(listOf(2),listOf(3),listOf(2,2),listOf(2,3),listOf(3,3))[count-2]
        SizeForms.Size.Square->listOf(listOf(2),listOf(1,2),listOf(2,2),listOf(2,3),listOf(3,3))[count-2]
        SizeForms.Size.Large->listOf(listOf(1,1),listOf(1,2),listOf(2,2),listOf(2,3),listOf(2,2,2))[count-2]
    }

    private fun lead(size:SizeForms.Size,all:Box,count:Int,tall:Boolean):List<Box>{
        /** The first photo takes a share of the width, and the others the rest. */
        fun beside(share:Float,others:(Box)->List<Box>):List<Box>{
            val x=all.left+(all.width-gap)*share
            return listOf(Box(all.left,all.top,x,all.bottom))+others(Box(x+gap,all.top,all.right,all.bottom))
        }
        fun below(share:Float,others:(Box)->List<Box>):List<Box>{
            val y=all.top+(all.height-gap)*share
            return listOf(Box(all.left,all.top,all.right,y))+others(Box(all.left,y+gap,all.right,all.bottom))
        }
        // Two thirds of the card for the first photo, with the others on two sides of it.
        fun corner(bottom:Int):List<Box>{
            val wide=(all.width-gap*2)/3;val tall=(all.height-gap*2)/3
            val x=all.left+wide*2+gap;val y=all.top+tall*2+gap
            return listOf(Box(all.left,all.top,x,y))+down(Box(x+gap,all.top,all.right,y),2)+across(Box(all.left,y+gap,all.right,all.bottom),bottom)
        }
        return when(size){
            SizeForms.Size.Short->if(count==2)beside(.58f){listOf(it)} else beside(.7f){down(it,2)}
            SizeForms.Size.Row->when(count){
                2->beside(.6f){listOf(it)}
                3->beside(.48f){across(it,2)}
                4->beside(.4f){across(it,3)}
                // One photo of middle size, then small squares.
                5->beside(.43f){rest->val parts=across(rest,2);parts.take(1)+rows(parts[1],listOf(1,2))}
                else->beside(.455f){rest->val parts=across(rest,2);parts.take(1)+rows(parts[1],listOf(2,2))}
            }
            SizeForms.Size.Wide->when(count){
                2->beside(.6f){listOf(it)}
                3->beside(.64f){down(it,2)}
                4->beside(.5f){rows(it,listOf(1,2))}
                else->beside(.5f){rows(it,listOf(2,2))}
            }
            SizeForms.Size.Square,SizeForms.Size.Large->when(count){
                2->if(!tall)beside(.58f){listOf(it)} else below(.6f){listOf(it)}
                3->below(.62f){across(it,2)}
                4->below(.66f){across(it,3)}
                5->corner(2)
                else->corner(3)
            }
        }
    }

    /** [photo] draws one picture into a box with a corner radius, both in pixels. */
    fun draw(c:Canvas,r:RectF,option:String,count:Int,radius:Int,photo:(Int,RectF,Float)->Unit){
        val size=SizeForms.Size.valueOf(option.substringAfterLast(' '))
        val unit=min(r.width()/size.width,r.height()/size.height)
        if(unit<=0)return
        boxes(option,r.width()/unit,r.height()/unit,count).forEachIndexed{i,b->
            photo(i,RectF(r.left+b.left*unit,r.top+b.top*unit,r.left+b.right*unit,r.top+b.bottom*unit),min(radius.toFloat(),min(b.width,b.height)/2)*unit)
        }
    }
}
