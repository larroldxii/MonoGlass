package com.l4rxi.monoglass

import android.graphics.*
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

class GalleryAudit {
    @Test fun depthSheet(){
        val c=InstrumentationRegistry.getInstrumentation().targetContext
        val clock=StudioLibrary.designs.first{it.title=="Time / mono"}.build()
        val sheet=Bitmap.createBitmap(1000,1190,Bitmap.Config.ARGB_8888)
        val canvas=Canvas(sheet)
        canvas.drawColor(Color.BLACK)
        val bg=landscape(0)
        val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=Color.WHITE;textSize=22f}
        val faces=mutableSetOf<Int>()
        (DepthStyles.names+listOf("Adaptive corners","Intensity · 50%")).forEachIndexed{i,name->
            val x=12+i%2*498
            val y=10+i/2*236
            val base=DepthStyles.apply(clock,if(i>7)"Smoked glass" else name)
            val p=base.copy(finish=base.finish.copy(adaptiveCorners=i==8,intensity=if(i==9)50 else 100))
            canvas.drawText(name,x+4f,y+23f,paint)
            canvas.drawBitmap(bg,null,Rect(x,y+34,x+476,y+226),null)
            val w=if(i==8)220 else 440
            val image=CanvasArt.render(c,StudioParts.forSize(p,w,168),w,168,1f,sample=true)
            canvas.drawBitmap(image,x+18f,y+46f,null)
            if(i==8)canvas.drawBitmap(CanvasArt.render(c,StudioParts.forSize(p,200,94),200,94,1f,sample=true),x+252f,y+83f,null)
            if(i<8){
                val pixels=IntArray(440*168)
                image.getPixels(pixels,0,440,0,0,440,168)
                check(faces.add(pixels.contentHashCode()))
                val empty=GlassArt.background(160,80,1f,p.copy(finish=p.finish.copy(intensity=0)))
                check(empty.getPixel(80,40)==0)
            }
        }
        if(InstrumentationRegistry.getArguments().getString("sheets")=="true")
            File(c.getExternalFilesDir(null),"Depth.png").outputStream().use{sheet.compress(Bitmap.CompressFormat.PNG,100,it)}
    }

    // Explicitly enabled on a disposable emulator. Artifacts stay in app-specific storage.
    @Test fun contactSheets(){
        val args=InstrumentationRegistry.getArguments()
        assumeTrue(args.getString("sheets")=="true")
        val c=InstrumentationRegistry.getInstrumentation().targetContext
        val root=File(c.getExternalFilesDir(null),"sheets").apply{mkdirs()}
        val labels=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=Color.WHITE;textSize=14f}
        val diagnostics=File(root,"audit.txt").printWriter()
        val category=args.getString("category")
        val selection=args.getString("titles")?.split(",")
        val cards=StudioLibrary.designs.filter{(category==null || it.category==category) && (selection==null || it.title in selection)}
        val sizes=listOf(240 to 220,440 to 200,560 to 140)
        diagnostics.use { log->
            cards.chunked(30).forEachIndexed{page,group->
                val sheet=Bitmap.createBitmap(3*620,((group.size+2)/3)*244,Bitmap.Config.ARGB_8888)
                val canvas=Canvas(sheet)
                canvas.drawColor(Color.rgb(56,56,56))
                group.forEachIndexed{i,design->
                    val id=page*30+i
                    val raw=design.build()
                    val p=if(args.getString("week")=="true" && design.title=="Month at a glance")
                        raw.copy(layers=raw.layers.map{it.copy(option="Week agenda")}) else raw
                    val x=i%3*620f+6;val y=i/3*244f+24
                    canvas.drawText("$id  "+design.title+"   /   "+design.category,x,y-7,labels)
                    sizes.forEachIndexed{n,(w,h)->
                        val model=StudioParts.forSize(p,w,h)
                        val issues=mutableSetOf<String>()
                        val image=CanvasArt.render(c,model,w,h,1f,sample=true,overflow={issues.add(it)})
                        if(issues.isNotEmpty())log.println("$id $w "+design.title+" clipped "+model.layers.filter{it.id in issues}.map{it.kind+"/"+it.value.take(14)})
                        val content=model.layers.filterNot{it.hidden || it.kind in listOf("Shape","Photo","Album art","Slideshow")}
                        for((k,a) in content.withIndex())for(b in content.drop(k+1)){
                            val r=model.layout.box(a,w.toFloat(),h.toFloat())
                            val s=model.layout.box(b,w.toFloat(),h.toFloat())
                            val area=minOf(r.width()*r.height(),s.width()*s.height())
                            if(r.intersect(s)&&r.width()*r.height()>area*.08f)log.println("$id $w "+design.title+" overlap "+a.kind+" / "+b.kind)
                        }
                        val dst=when(n){
                            0->RectF(x,y,x+222,y+203)
                            1->RectF(x+234,y,x+544,y+141)
                            else->RectF(x+234,y+146,x+474,y+206)
                        }
                        canvas.drawBitmap(image,null,dst,Paint(Paint.FILTER_BITMAP_FLAG))
                    }
                }
                File(root,"page$page.jpg").outputStream().use{sheet.compress(Bitmap.CompressFormat.JPEG,94,it)}
                sheet.recycle()
            }
        }
    }
}
