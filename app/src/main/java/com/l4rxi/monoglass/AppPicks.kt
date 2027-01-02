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
    /** Designs with this many shortcuts are filled from one list instead of one button per app. */
    const val group=4

    /** Where icons come from, kept in the shortcut's value: MonoGlass tiles by default. */
    const val phone="phone"
    private const val packed="pack:"
    fun source(p:Preset)=p.layers.firstOrNull(::drawn)?.value.orEmpty()
    fun pack(source:String)=if(source.startsWith(packed))source.removePrefix(packed) else ""
    fun packed(name:String)=packed+name
    fun withSource(p:Preset,source:String)=p.copy(layers=p.layers.map{if(drawn(it))it.copy(value=source) else it})

    fun drawn(l:CanvasLayer)=l.kind=="App shortcut" && l.option in listOf(tile,row)
    fun grouped(p:Preset)=p.layers.count{it.kind=="App shortcut"}>=group
    fun chosen(p:Preset)=p.layers.filter{it.kind=="App shortcut" && it.app.isNotBlank()}.map{it.app}

    /** Removes a chosen app, or puts a new one in the first empty place. The other apps stay where they are. */
    fun toggle(p:Preset,app:String):Preset {
        val index=p.layers.indexOfFirst{it.kind=="App shortcut" && it.app==app}
        val slot=if(index>=0)index else p.layers.indexOfFirst{it.kind=="App shortcut" && it.app.isBlank()}
        if(slot<0)return p
        return p.copy(layers=p.layers.mapIndexed{i,l->if(i!=slot)l else l.copy(app=if(index>=0)"" else app,action="Open app")})
    }

    fun name(ctx:Context,l:CanvasLayer):String=if(l.app.isBlank())l.glyph.ifBlank{"Choose app"} else runCatching{
        val pm=ctx.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(l.app,0)).toString()
    }.getOrDefault("App removed")

    fun draw(ctx:Context,c:Canvas,r:RectF,l:CanvasLayer,ink:Int,scale:Float,text:(RectF,String)->Unit){
        val split=if(l.option==row)FlatArt.row(r,scale) else null
        val space=split?.first?:r
        val side=min(space)
        val box=RectF(space.centerX()-side/2,space.centerY()-side/2,space.centerX()+side/2,space.centerY()+side/2)
        val whole=if(l.app.isBlank() || l.iconFile.isNotBlank())null else when{
            l.value==phone->IconPacks.system(ctx,l.app)
            l.value.startsWith(packed)->IconPacks.icon(ctx,pack(l.value),l.app)?:IconPacks.system(ctx,l.app)
            else->null
        }
        if(whole!=null){
            original(c,box,whole,Color.alpha(ink))
            split?.second?.let{text(it,name(ctx,l))}
            return
        }
        val icon=if(l.app.isBlank() || l.iconFile.isNotBlank())null else runCatching{ctx.packageManager.getApplicationIcon(l.app)}.getOrNull()
        val custom=if(l.iconFile.isNotBlank())CanvasArt.localImage(ctx,l.iconFile) else null
        FlatArt.tile(c,box,ink){inner,tint->when{
            custom!=null->c.drawBitmap(custom,null,inner,gray(Color.alpha(ink)))
            icon!=null->app(c,box,inner,icon,tint)
            l.glyph.isNotBlank()->FlatArt.glyph(c,inner,l.glyph,tint)
            else->FlatArt.glyph(c,inner,"Plus",Color.argb(Color.alpha(tint)*45/100,Color.red(tint),Color.green(tint),Color.blue(tint)))
        }}
        split?.second?.let{text(it,name(ctx,l))}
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
    val places=p.layers.count{it.kind=="App shortcut"}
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
    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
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
