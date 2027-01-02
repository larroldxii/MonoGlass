package com.l4rxi.monoglass

import android.content.Context
import android.content.Intent
import android.graphics.*
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/** App shortcuts drawn as rounded tiles, alone or as a list row with the app's name. */
internal object AppPicks {
    const val tile="Tile"
    const val row="Row"
    // Styles for the sized layouts. The icon source stays in the value, so these go in the option.
    /** Only the app's name. */
    const val NAME="App name"
    /** Icon and name side by side on a card. */
    const val CARD="App card"
    /** A large icon over the name, on a card. */
    const val MAIN="App main"
    const val LINE="App line"
    const val ICON="App icon"
    /** The classic row, which grows with its box. */
    const val BADGE="App badge"
    /** An icon straight on a card that fills its cell. */
    const val PAD="App pad"
    /** An icon tile with the name under it. */
    const val LABEL="App label"
    private val styles=setOf(PAD,LABEL,NAME,CARD,MAIN,LINE,ICON,BADGE)
    /** Designs with this many shortcuts are filled from one list instead of one button per app. */
    const val group=4

    /** Where icons come from, kept in the shortcut's value: MonoGlass tiles by default. */
    const val phone="phone"
    private const val packed="pack:"
    fun source(p:Preset)=p.layers.firstOrNull(::drawn)?.value.orEmpty()
    fun pack(source:String)=if(source.startsWith(packed))source.removePrefix(packed) else ""
    fun packed(name:String)=packed+name
    fun withSource(p:Preset,source:String)=p.copy(layers=p.layers.map{if(drawn(it))it.copy(value=source) else it})

    fun drawn(l:CanvasLayer)=l.kind=="App shortcut" && (l.option in listOf(tile,row) || l.option in styles)
    fun sized(l:CanvasLayer)=l.kind=="App shortcut" && l.option in styles
    fun filled(l:CanvasLayer)=l.app.isNotBlank() || l.glyph.isNotBlank() || l.iconFile.isNotBlank()
    /** The places this design offers. */
    fun places(p:Preset)=p.layers.filter{it.kind=="App shortcut" && !SizeForms.waiting(it)}
    fun grouped(p:Preset)=p.layers.count{it.kind=="App shortcut"}>=group
    fun chosen(p:Preset)=places(p).filter{it.app.isNotBlank()}.map{it.app}

    /** Removes a chosen app, or puts a new one in the first empty place. The other apps stay where they are. */
    fun toggle(p:Preset,app:String):Preset {
        fun find(name:String)=p.layers.indexOfFirst{it.kind=="App shortcut" && !SizeForms.waiting(it) && it.app==name}
        val index=find(app)
        val slot=if(index>=0)index else find("")
        if(slot<0)return p
        return p.copy(layers=p.layers.mapIndexed{i,l->if(i!=slot)(if(SizeForms.waiting(l) && l.kind=="App shortcut" && l.app==app)l.copy(app="") else l) else l.copy(app=if(index>=0)"" else app,action="Open app")})
    }

    fun name(ctx:Context,l:CanvasLayer):String=if(l.app.isBlank())l.glyph.ifBlank{"Choose app"} else runCatching{
        val pm=ctx.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(l.app,0)).toString()
    }.getOrDefault("App removed")

    /** [size] is the type size in pixels. */
    fun draw(ctx:Context,c:Canvas,r:RectF,l:CanvasLayer,ink:Int,size:Float,scale:Float,medium:Typeface,bold:Typeface){
        val name=name(ctx,l)
        val p=Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG or Paint.LINEAR_TEXT_FLAG)
        fun fade(f:Float)=Color.argb((Color.alpha(ink)*f).toInt(),Color.red(ink),Color.green(ink),Color.blue(ink))
        fun words(x:Float,middle:Float,room:Float,face:Typeface,align:Paint.Align,strength:Float=1f){
            p.typeface=face;p.textAlign=align;p.letterSpacing=-.01f;p.textSize=size;p.color=fade(if(filled(l))strength else .6f)
            val need=p.measureText(name)
            if(need>room)p.textSize=size*(room/need).coerceAtLeast(.7f)
            var end=name.length
            while(end>1 && p.measureText(name.take(end)+if(end<name.length)"…" else "")>room+1)end--
            c.drawText(name.take(end).trimEnd()+if(end<name.length)"…" else "",x,middle+p.textSize*.35f,p)
        }
        fun mark(x:Float,y:Float,side:Float,plate:Boolean=true)=icon(ctx,c,RectF(x-side/2,y-side/2,x+side/2,y+side/2),l,ink,plate)
        if(l.option==CARD || l.option==MAIN || l.option==PAD){p.color=fade(.07f);c.drawRoundRect(r,8*scale,8*scale,p)}
        when(l.option){
            NAME->words(r.centerX(),r.centerY(),r.width()-6*scale,bold,Paint.Align.CENTER)
            PAD->mark(r.centerX(),r.centerY(),minOf(min(r)*.62f,130*scale),false)
            LABEL->{
                val gap=size*.45f
                val side=minOf(r.width()*.76f,r.height()-gap-size*1.5f,86*scale)
                val top=r.centerY()-(side+gap+size*.8f)/2
                mark(r.centerX(),top+side/2,side)
                words(r.centerX(),top+side+gap+size*.45f,r.width()-4*scale,medium,Paint.Align.CENTER,.76f)
            }
            ICON->mark(r.centerX(),r.centerY(),minOf(min(r)*.84f,86*scale))
            MAIN->{
                val side=minOf(r.height()*.52f,r.width()*.6f,128*scale);val gap=size*.55f
                val top=r.centerY()-(side+gap+size*.8f)/2
                mark(r.centerX(),top+side/2,side)
                words(r.centerX(),top+side+gap+size*.4f,r.width()-12*scale,bold,Paint.Align.CENTER)
            }
            else->{
                val side=when(l.option){CARD->minOf(r.height()*.74f,54*scale);LINE->r.height()*.77f;else->minOf(r.height()*.8f,r.width()*.3f)}
                val left=if(l.option==CARD)minOf((r.height()-side)/2,10*scale) else 0f
                mark(r.left+left+side/2,r.centerY(),side)
                val start=left+side+size*.7f
                words(r.left+start,r.centerY(),r.width()-start-if(l.option==CARD)8*scale else 0f,medium,Paint.Align.LEFT)
            }
        }
    }
    fun draw(ctx:Context,c:Canvas,r:RectF,l:CanvasLayer,ink:Int,scale:Float,text:(RectF,String)->Unit){
        val split=if(l.option==row)FlatArt.row(r,scale) else null
        val space=split?.first?:r
        val side=min(space)
        val box=RectF(space.centerX()-side/2,space.centerY()-side/2,space.centerX()+side/2,space.centerY()+side/2)
        icon(ctx,c,box,l,ink)
        split?.second?.let{text(it,name(ctx,l))}
    }
    private fun icon(ctx:Context,c:Canvas,box:RectF,l:CanvasLayer,ink:Int,plate:Boolean=true){
        val whole=if(l.app.isBlank() || l.iconFile.isNotBlank())null else when{
            l.value==phone->IconPacks.system(ctx,l.app)
            l.value.startsWith(packed)->IconPacks.icon(ctx,pack(l.value),l.app)?:IconPacks.system(ctx,l.app)
            else->null
        }
        if(whole!=null){
            original(c,box,whole,Color.alpha(ink))
            return
        }
        val icon=if(l.app.isBlank() || l.iconFile.isNotBlank())null else runCatching{ctx.packageManager.getApplicationIcon(l.app)}.getOrNull()
        val custom=if(l.iconFile.isNotBlank())CanvasArt.localImage(ctx,l.iconFile) else null
        val art:(RectF,Int)->Unit={inner,tint->when{
            custom!=null->c.drawBitmap(custom,null,inner,gray(Color.alpha(ink)))
            icon!=null->app(c,box,inner,icon,tint)
            l.glyph.isNotBlank()->FlatArt.glyph(c,inner,l.glyph,tint)
            else->FlatArt.glyph(c,inner,"Plus",Color.argb(Color.alpha(tint)*45/100,Color.red(tint),Color.green(tint),Color.blue(tint)))
        }}
        if(plate)FlatArt.tile(c,box,ink,draw=art) else art(RectF(box).apply{inset(box.width()*.1f,box.height()*.1f)},ink)
    }
    /** The finished icon, with its own shape and colors. */
    internal fun original(c:Canvas,box:RectF,icon:Drawable,alpha:Int){
        val size=box.width().toInt().coerceAtLeast(1)
        val art=Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888)
        icon.setBounds(0,0,size,size)
        icon.draw(Canvas(art))
        c.drawBitmap(art,null,box,Paint(Paint.FILTER_BITMAP_FLAG).apply{this.alpha=alpha})
    }
    private fun min(r:RectF)=minOf(r.width(),r.height())
    private fun gray(alpha:Int)=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply{
        this.alpha=alpha
        colorFilter=ColorMatrixColorFilter(ColorMatrix().apply{setSaturation(0f)})
    }

    private fun swapped(alpha:Int)=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply{
        this.alpha=alpha
        val tones=floatArrayOf(-.27f,-.53f,-.10f,0f,255f)
        colorFilter=ColorMatrixColorFilter(tones+tones+tones+floatArrayOf(0f,0f,0f,1f,0f))
    }

    /** Apps with a themed icon show it in white. Others keep their own artwork without color. */
    private fun app(c:Canvas,box:RectF,inner:RectF,icon:Drawable,ink:Int){
        val adaptive=icon as? AdaptiveIconDrawable
        val themed=if(Build.VERSION.SDK_INT>=33)adaptive?.monochrome else null
        val size=box.width().toInt().coerceAtLeast(1)
        val art=Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888)
        val canvas=Canvas(art)
        // Adaptive layers are 108 units wide with the middle 72 visible.
        val bleed=size/4
        if(themed!=null){
            val mark=themed.mutate()
            mark.setBounds(-bleed,-bleed,size+bleed,size+bleed)
            mark.draw(canvas)
            canvas.drawRect(0f,0f,size.toFloat(),size.toFloat(),Paint().apply{
                xfermode=PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
                shader=LinearGradient(0f,size*.25f,0f,size*.8f,ink,
                    Color.argb(Color.alpha(ink)*72/100,Color.red(ink),Color.green(ink),Color.blue(ink)),Shader.TileMode.CLAMP)
            })
            c.save()
            c.clipPath(Path().apply{addRoundRect(box,size*.34f,size*.34f,Path.Direction.CW)})
            c.drawBitmap(art,null,box,Paint(Paint.FILTER_BITMAP_FLAG))
            c.restore()
        }else if(adaptive!=null){
            listOfNotNull(adaptive.background,adaptive.foreground).forEach{layer->
                layer.setBounds(-bleed,-bleed,size+bleed,size+bleed)
                layer.draw(canvas)
            }
            c.save()
            c.clipPath(Path().apply{addRoundRect(box,size*.34f,size*.34f,Path.Direction.CW)})
            // A white icon plate would be the brightest thing on a dark card, so its tones are swapped.
            val edge=art.getPixel(size/2,size/20)
            val bright=(Color.red(edge)*30+Color.green(edge)*59+Color.blue(edge)*11)/100>170
            c.drawBitmap(art,null,box,if(bright && Color.red(ink)>127)swapped(Color.alpha(ink)) else gray(Color.alpha(ink)))
            c.restore()
        }else{
            icon.setBounds(0,0,size,size)
            icon.draw(canvas)
            inner.inset(-inner.width()*.16f,-inner.height()*.16f)
            c.drawBitmap(art,null,inner,gray(Color.alpha(ink)))
        }
    }
}

/** One searchable list fills every shortcut in the widget. */
@Composable internal fun AppPicker(p:Preset,changed:(Preset)->Unit){
    val c=LocalContext.current
    var open by rememberSaveable(p.id){mutableStateOf(false)}
    var search by rememberSaveable(p.id){mutableStateOf("")}
    val places=AppPicks.places(p).size
    val chosen=AppPicks.chosen(p)
    Button(onClick={search="";open=true},modifier=Modifier.fillMaxWidth().testTag("choose_apps")){Text("Choose apps (${chosen.size}/$places)")}
    if(p.layers.any(AppPicks::drawn))IconSource(p,changed)
    if(open){
        val apps=remember{
            val pm=c.packageManager
            pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0)
                .distinctBy{it.activityInfo.packageName}
                .map{it.activityInfo.packageName to it.loadLabel(pm).toString()}.sortedBy{it.second.lowercase()}
        }
        AlertDialog(onDismissRequest={open=false},title={Text("Choose up to $places apps")},text={
            Column{
                OutlinedTextField(search,{search=it},label={Text("Search apps")},singleLine=true)
                LazyColumn(Modifier.heightIn(max=340.dp)){
                    items(apps.filter{it.second.contains(search,true)},key={it.first}){(app,name)->
                        val on=app in chosen
                        val room=on || chosen.size<places
                        Row(Modifier.fillMaxWidth().heightIn(min=48.dp).testTag("pick_"+app)
                            .toggleable(on,enabled=room,role=Role.Checkbox){changed(AppPicks.toggle(p,app))},
                            verticalAlignment=Alignment.CenterVertically){
                            Checkbox(on,null,enabled=room)
                            Text(name,Modifier.padding(start=12.dp),maxLines=1)
                        }
                    }
                }
            }
        },confirmButton={TextButton(onClick={open=false}){Text("Done")}})
    }
}

@Composable private fun IconSource(p:Preset,changed:(Preset)->Unit){
    val c=LocalContext.current
    val source=AppPicks.source(p)
    val pack=AppPicks.pack(source)
    val packs=remember{IconPacks.installed(c)}
    var browse by rememberSaveable(p.id){mutableStateOf(pack.isNotEmpty())}
    @Composable fun choice(text:String,on:Boolean,tag:String,pick:()->Unit)=FilterChip(on,pick,{Text(text,maxLines=1)},Modifier.testTag(tag))
    Text("Icons")
    Row(Modifier.testTag("icon_sources").horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
        choice("MonoGlass",source.isEmpty() && !browse,"icons_tiles"){browse=false;changed(AppPicks.withSource(p,""))}
        choice("Phone icons",source==AppPicks.phone && !browse,"icons_phone"){browse=false;changed(AppPicks.withSource(p,AppPicks.phone))}
        choice("Icon pack",browse,"icons_pack"){browse=true}
    }
    if(browse){
        if(packs.isEmpty())Text("No icon packs found on this phone.",style=MaterialTheme.typography.bodySmall)
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            packs.forEach{(name,label)->choice(label,pack==name,"pack_"+name){changed(AppPicks.withSource(p,AppPicks.packed(name)))}}
        }
        Text("Apps the pack doesn't cover use the phone's icon.",style=MaterialTheme.typography.bodySmall)
    }else if(source==AppPicks.phone)
        Text("Uses the icons your phone gives to apps. On Samsung phones that can include Theme Park icons.",style=MaterialTheme.typography.bodySmall)
}
