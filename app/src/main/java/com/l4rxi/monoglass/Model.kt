package com.l4rxi.monoglass

import android.content.Context
import android.graphics.*
import android.net.Uri
import org.json.JSONObject
import org.json.JSONArray
import java.io.File
import java.util.UUID

data class GlassFinish(val corners:List<Int> = emptyList(),val start:Int=100,val end:Int=100,
    val zoom:Int=100,val x:Int=0,val y:Int=0,
    val material:String="Plain",val texture:Int=48,val relief:String="Flat",val bevel:Int=40,
    val intensity:Int=100,val contrast:Boolean=false,val pill:Boolean=false){
    fun json()=JSONObject().put("corners",JSONArray(corners)).put("start",start).put("end",end)
        .put("zoom",zoom).put("x",x).put("y",y)
        .put("material",material).put("texture",texture).put("relief",relief).put("bevel",bevel).put("intensity",intensity).put("contrast",contrast).put("pill",pill)
    fun outline(bounds:RectF,radius:Float,scale:Float)=Path().apply{
        if(pill){
            val cap=minOf(bounds.width(),bounds.height())/2f
            addRoundRect(bounds,cap,cap,Path.Direction.CW)
        }else if(corners.size!=4)addRoundRect(bounds,radius,radius,Path.Direction.CW)
        else addRoundRect(bounds,FloatArray(8){corners[it/2]*scale},Path.Direction.CW)
    }
    companion object{
        fun parse(j:JSONObject?):GlassFinish{
            if(j==null)return GlassFinish()
            val a=j.optJSONArray("corners")
            return GlassFinish(if(a!=null && a.length()==4)List(4){a.optInt(it).coerceIn(0,40)}else emptyList(),
                j.optInt("start",100).coerceIn(0,100),j.optInt("end",100).coerceIn(0,100),
                j.optInt("zoom",100).coerceIn(100,250),j.optInt("x").coerceIn(-100,100),j.optInt("y").coerceIn(-100,100),
                j.optString("material").takeIf{it in BlackMaterials.names}?:"Plain",j.optInt("texture",48).coerceIn(0,100),
                j.optString("relief").takeIf{it in BlackMaterials.reliefs}?:"Flat",j.optInt("bevel",40).coerceIn(0,100),
                j.optInt("intensity",100).coerceIn(0,100),j.optBoolean("contrast"),j.optBoolean("pill"))
        }
    }
}

data class Preset(val id: String = UUID.randomUUID().toString(), val name: String = "My widget", val type: String = "Clock", val opacity: Int = 85, val radius: Int = 18, val border: Int = 12, val padding: Int = 16, val font: Int = 100, val color: String = "#FFFFFF", val title: String = "Hello", val subtitle: String = "Make it yours", val photo: String = "", val apps: List<String> = emptyList(), val columns: Int = 3, val labels: Boolean = false, val monochrome: Boolean = true, val showArt: Boolean = true, val showProgress: Boolean = true, val showHeader: Boolean = false, val alignment: String = "Left", val borderWidth: Int = 1, val glassStyle: String = "Glass", val layers:List<CanvasLayer> = emptyList(), val folder:String = "", val gradientStart:String="#1C1C1E", val gradientEnd:String="#070709", val gradientAngle:Int=135, val canvasWidth:Int=300, val canvasHeight:Int=200, val highlight:Int=0, val frost:Int=0, val innerShade:Int=0, val edgeGlow:Int=0, val glowColor:String="#FFFFFF", val smart:SmartRule=SmartRule(), val wideAt:Int=0,val kit:Kit=Kit(),val finish:GlassFinish=GlassFinish(),val layout:LayoutStyle=LayoutStyle(),val wideLayout:LayoutStyle?=null) {
    fun json() = JSONObject().apply { put("id",id); put("name",name); put("type",type); put("opacity",opacity); put("radius",radius); put("border",border); put("padding",padding); put("font",font); put("color",color); put("title",title); put("subtitle",subtitle); put("photo",photo); put("apps",JSONArray(apps)); put("columns",columns); put("labels",labels); put("monochrome",monochrome); put("showArt",showArt); put("showProgress",showProgress); put("showHeader",showHeader); put("alignment",alignment); put("borderWidth",borderWidth); put("glassStyle",glassStyle);put("layers",JSONArray(layers.map{it.json()}));put("folder",folder);put("gradientStart",gradientStart);put("gradientEnd",gradientEnd);put("gradientAngle",gradientAngle);put("canvasWidth",canvasWidth);put("canvasHeight",canvasHeight);put("highlight",highlight);put("frost",frost);put("innerShade",innerShade);put("edgeGlow",edgeGlow);put("glowColor",glowColor);put("smart",smart.json());put("wideAt",wideAt);put("kit",kit.json());put("finish",finish.json());put("layout",layout.json());wideLayout?.let{put("wideLayout",it.json())} }
    companion object {
        val types = listOf("Clock", "Photo", "Apps", "App grid", "Music", "Text", "Battery", "Weather", "Custom")
        fun parse(j: JSONObject): Preset = Preset(j.optString("id",UUID.randomUUID().toString()), j.optString("name","My widget").take(80), j.optString("type","Clock").takeIf{it in types} ?: "Clock", j.optInt("opacity",85).coerceIn(0,100), j.optInt("radius",18).coerceIn(0,40), j.optInt("border",12).coerceIn(0,100), j.optInt("padding",16).coerceIn(4,32), j.optInt("font",100).coerceIn(70,140), j.optString("color","#FFFFFF").takeIf{it.matches(Regex("#[0-9a-fA-F]{6}"))} ?: "#FFFFFF", j.optString("title","Hello").take(160), j.optString("subtitle","Make it yours").take(200), j.optString("photo", "").takeIf{it.matches(Regex("[a-f0-9-]+\\.jpg"))} ?: "", j.optJSONArray("apps")?.let { a -> (0 until minOf(a.length(),12)).map{a.optString(it)} } ?: emptyList(), j.optInt("columns",3).coerceIn(2,4), j.optBoolean("labels",false), j.optBoolean("monochrome",true), j.optBoolean("showArt",true), j.optBoolean("showProgress",true), j.optBoolean("showHeader",false), j.optString("alignment","Left").takeIf{it in listOf("Left","Center","Right")} ?: "Left", j.optInt("borderWidth",1).coerceIn(0,5), j.optString("glassStyle","Glass").takeIf{it in QuickStyles.presets || it in listOf("Glass","Solid","Clear","Gradient")} ?: "Glass", j.optJSONArray("layers")?.let{a->(0 until minOf(a.length(),24)).mapNotNull{i->a.optJSONObject(i)?.let{CanvasLayer.parse(it)}}}?:emptyList(),j.optString("folder").trim().take(60),j.optString("gradientStart","#1C1C1E").takeIf{it.matches(Regex("#[0-9a-fA-F]{6}"))}?:"#1C1C1E",j.optString("gradientEnd","#070709").takeIf{it.matches(Regex("#[0-9a-fA-F]{6}"))}?:"#070709",j.optInt("gradientAngle",135).coerceIn(0,360),j.optInt("canvasWidth",300).coerceIn(80,800),j.optInt("canvasHeight",200).coerceIn(80,800),j.optInt("highlight",0).coerceIn(0,100),j.optInt("frost",0).coerceIn(0,100),j.optInt("innerShade",0).coerceIn(0,100),j.optInt("edgeGlow",0).coerceIn(0,100),j.optString("glowColor","#FFFFFF").takeIf{it.matches(Regex("#[0-9a-fA-F]{6}"))}?:"#FFFFFF",SmartRule.parse(j.optJSONObject("smart")),j.optInt("wideAt").takeIf{it in 160..640}?:0,Kit.parse(j.optJSONObject("kit")),GlassFinish.parse(j.optJSONObject("finish")),LayoutStyle.parse(j.optJSONObject("layout")),j.optJSONObject("wideLayout")?.let{LayoutStyle.parse(it)})
    }
}
data class WidgetDraft(
    val preset: Preset,
    val previewSize: String = "Medium",
    val advanced: Boolean = preset.type == "Custom" && preset.layers.isEmpty(),
    val updatedAt: Long = 0L
) {
    fun json() = JSONObject().put("preset", preset.json()).put("previewSize", previewSize)
        .put("advanced", advanced).put("updatedAt", updatedAt)

    companion object {
        fun parse(json: JSONObject): WidgetDraft {
            val draft = WidgetDraft(Preset.parse(json.getJSONObject("preset")))
            return draft.copy(
                previewSize = json.optString("previewSize").takeIf {
                    it in listOf("Short", "Row", "Small", "Medium", "Wide", "Large", "Custom")
                } ?: draft.previewSize,
                advanced = json.optBoolean("advanced", draft.advanced),
                updatedAt = json.optLong("updatedAt")
            )
        }
    }
}

class Store(private val ctx: Context) {
    private val prefs = ctx.getSharedPreferences("monoglass", Context.MODE_PRIVATE)
    fun presets(): List<Preset> = runCatching { val a=JSONArray(prefs.getString("presets","[]")); (0 until a.length()).map{Preset.parse(a.getJSONObject(it))} }.getOrDefault(emptyList())
    fun save(p: Preset) {
        val previous = presets()
        val old = previous.find { it.id == p.id }
        if (old == p) return
        val list = previous.filterNot { it.id == p.id }.map { StudioParts.syncStyles(it,p) } + p
        val editor = prefs.edit().putString("presets", JSONArray(list.map { it.json() }).toString())
        val changed = mutableListOf<Int>()
        if (old != null) {
            for (id in GlassWidget.ids(ctx)) {
                val installed = widget(id) ?: continue
                val next = StudioParts.syncStyles(installed,p)
                if (installed != next) {
                    editor.putString("widget:$id",next.json().toString())
                    changed.add(id)
                }
            }
            drafts().forEach { draft ->
                val next = StudioParts.syncStyles(draft.preset,p)
                if (next != draft.preset) editor.putString("draft:" + next.id,draft.copy(preset=next).json().toString())
            }
        }
        editor.apply()
        changed.forEach { id -> runCatching { GlassWidget.render(ctx,id) } }
        Vault.changed(ctx,old)
    }
    fun merge(items:List<Preset>){val list=(presets()+items).distinctBy{it.id};prefs.edit().putString("presets",JSONArray(list.map{it.json()}).toString()).apply()}
    fun theme():String=prefs.getString("studioTheme","Obsidian").orEmpty().takeIf{it in StudioThemes.names}?:"Obsidian"
    fun setTheme(value:String){if(value in StudioThemes.names)prefs.edit().putString("studioTheme",value).apply()}
    private fun legacyDraft() = prefs.getString("unfinished", null)?.let { raw ->
        runCatching { WidgetDraft(Preset.parse(JSONObject(raw))) }.getOrNull()
    }

    internal fun drafts(): List<WidgetDraft> {
        val saved = prefs.all.mapNotNull { (key, value) ->
            val raw = value as? String
            if (key.startsWith("draft:") && raw != null) {
                runCatching { WidgetDraft.parse(JSONObject(raw)) }.getOrNull()
            } else null
        }.sortedByDescending { it.updatedAt }
        return (saved + listOfNotNull(legacyDraft())).distinctBy { it.preset.id }
    }

    internal fun saveDraft(draft: WidgetDraft, at: Long = System.currentTimeMillis()) {
        val key = "draft:" + draft.preset.id
        val current = prefs.getString(key, null)?.let { raw ->
            runCatching { WidgetDraft.parse(JSONObject(raw)) }.getOrNull()
        }
        if (current?.copy(updatedAt = draft.updatedAt) == draft) return
        val editor = prefs.edit().putString(key, draft.copy(updatedAt = at).json().toString())
        if (legacyDraft()?.preset?.id == draft.preset.id) editor.remove("unfinished")
        editor.apply()
    }

    internal fun discardDraft(id: String) {
        val editor = prefs.edit().remove("draft:$id")
        if (legacyDraft()?.preset?.id == id) editor.remove("unfinished")
        editor.apply()
    }
    fun hasSeenTutorial()=prefs.getBoolean("tutorialSeen",false)
    fun seenTutorial(){prefs.edit().putBoolean("tutorialSeen",true).apply()}
    fun delete(id:String){moveToTrash(setOf(id))}
    private fun library()=JSONArray(prefs.getString("presets","[]")).let{a->
        List(a.length()){Preset.parse(a.getJSONObject(it))}
    }
    fun bulk(ids:Set<String>,change:(Preset)->Preset):Int{
        val all=library()
        val next=all.map{if(it.id in ids)change(it).also{edited->require(edited.id==it.id)} else it}
        val count=all.indices.count{all[it]!=next[it]}
        if(count>0){
            prefs.edit().putString("presets",JSONArray(next.map{it.json()}).toString()).apply()
            Vault.changed(ctx)
        }
        return count
    }
    /** Unfinished edits of a moved design follow it. Saving them would otherwise move it back. */
    fun move(ids:Set<String>,folder:String):Int{
        drafts().filter{it.preset.id in ids}.forEach{saveDraft(it.copy(preset=it.preset.copy(folder=folder)),it.updatedAt)}
        return bulk(ids){it.copy(folder=folder)}
    }
    /** Puts these designs back as they were in [before], in their old order. Other designs keep later changes. */
    fun undo(before:List<Preset>,ids:Set<String>){
        val now=library()
        val current=now.associateBy{it.id}
        val old=before.filter{it.id in ids}.associateBy{it.id}
        drafts().forEach{draft->
            val was=old[draft.preset.id]?:return@forEach
            val folder=current[was.id]?.folder?:return@forEach
            if(draft.preset.folder==folder && folder!=was.folder)
                saveDraft(draft.copy(preset=draft.preset.copy(folder=was.folder)),draft.updatedAt)
        }
        val known=before.map{it.id}.toSet()
        val saved=before.mapNotNull{old[it.id]?:current[it.id]}+now.filter{it.id !in known}
        // The latest deletion is first. An older one with the same id stays recoverable.
        val missing=(old.keys-current.keys).toMutableSet()
        replaceLists(saved,deleted().filterNot{missing.remove(it.id)})
    }
    fun emptyTrash(){prefs.edit().remove("deleted").apply()}
    fun deleted():List<Preset>{
        val a=JSONArray(prefs.getString("deleted","[]"))
        return List(a.length()){Preset.parse(a.getJSONObject(it))}
    }
    private fun replaceLists(saved:List<Preset>,removed:List<Preset>){
        prefs.edit().putString("presets",JSONArray(saved.map{it.json()}).toString())
            .putString("deleted",JSONArray(removed.map{it.json()}).toString()).apply()
        Vault.changed(ctx)
    }
    fun moveToTrash(ids:Set<String>):Int{
        val (removed,kept)=library().partition{it.id in ids}
        if(removed.isNotEmpty())replaceLists(kept,removed+deleted())
        return removed.size
    }
    fun recover(index:Int?=null):Int{
        val all=library()
        val trash=deleted()
        val selected=trash.filterIndexed{i,_->index==null || i==index}
        if(selected.isEmpty())return 0
        val used=all.map{it.id}.toMutableSet()
        val assigned=selected.map{if(used.add(it.id))it.id else UUID.randomUUID().toString().also{new->used.add(new)}}
        val links=all.associate{it.id to it.id}.toMutableMap()
        selected.indices.reversed().forEach{i->links[selected[i].id]=assigned[i]}
        val copies=selected.mapIndexed{i,item->
            item.copy(id=assigned[i],kit=item.kit.copy(pages=item.kit.pages.map{links[it]?:it}),
                smart=item.smart.copy(alternate=links[item.smart.alternate]?:item.smart.alternate,night=links[item.smart.night]?:item.smart.night))
        }
        replaceLists(all+copies,trash.filterIndexed{i,_->index!=null && i!=index})
        return copies.size
    }
    fun bind(widget: Int, p: Preset) { prefs.edit().putString("widget:$widget",p.json().toString()).apply() }
    fun widget(id: Int): Preset? = prefs.getString("widget:$id",null)?.let{runCatching{Preset.parse(JSONObject(it))}.getOrNull()}
    fun setPending(p:Preset, token:String?=null){prefs.edit().putString("pinToken",token).putString("pendingPin",p.json().toString()).putLong("pendingTime",System.currentTimeMillis()).putStringSet("pendingExisting",GlassWidget.ids(ctx).map{it.toString()}.toSet()).apply()}
    fun pending():Preset? = if(System.currentTimeMillis()-prefs.getLong("pendingTime",0L) in 0..300000L) prefs.getString("pendingPin",null)?.let{runCatching{Preset.parse(JSONObject(it))}.getOrNull()} else null
    fun pendingForNew(id:Int):Preset? = if(id.toString() !in (prefs.getStringSet("pendingExisting",emptySet())?:emptySet()))pending() else null
    fun pendingToken():String? = prefs.getString("pinToken",null)
    fun claimPin(id:Int, token:String?, presetId:String?):Preset? {
        if(id<=0 || token==null || token!=pendingToken() || widget(id)!=null) return null
        val snapshot=pendingForNew(id)?.takeIf{it.id==presetId} ?: return null
        bind(id,snapshot)
        clearPending()
        return snapshot
    }
    fun clearPending(){prefs.edit().remove("pinToken").remove("pendingPin").remove("pendingTime").remove("pendingExisting").apply()}
    fun remove(id: Int) { prefs.edit().remove("widget:$id").remove("layouts:$id").remove("link:$id").apply() }
    fun copyPhoto(uri: Uri): String {
        val image = if(android.os.Build.VERSION.SDK_INT>=28) ImageDecoder.decodeBitmap(ImageDecoder.createSource(ctx.contentResolver,uri)) { decoder, info, _ -> val scale=minOf(1f,1000f/maxOf(info.size.width,info.size.height)); decoder.setTargetSize((info.size.width*scale).toInt().coerceAtLeast(1),(info.size.height*scale).toInt().coerceAtLeast(1)); decoder.allocator=ImageDecoder.ALLOCATOR_SOFTWARE } else {
            val opts=BitmapFactory.Options().apply{inJustDecodeBounds=true}; ctx.contentResolver.openInputStream(uri)?.use{BitmapFactory.decodeStream(it,null,opts)}; var sample=1; while(maxOf(opts.outWidth,opts.outHeight)/sample>1200) sample*=2; ctx.contentResolver.openInputStream(uri)?.use{BitmapFactory.decodeStream(it,null,BitmapFactory.Options().apply{inSampleSize=sample})} ?: error("Cannot decode image")
        }
        val name="${UUID.randomUUID()}.jpg"; File(ctx.filesDir,name).outputStream().use{image.compress(Bitmap.CompressFormat.JPEG,90,it)}; return name
    }
}
object GlassArt {
    fun background(w:Int,h:Int,density:Float,p:Preset): Bitmap {
        val b=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888); val c=Canvas(b); val paint=Paint(Paint.ANTI_ALIAS_FLAG); val r=p.radius*density; val a=if(p.glassStyle=="Clear")0 else p.opacity*255/100
        val rect=RectF(1f,1f,w-1f,h-1f)
        val nocturne=p.glassStyle==NocturneArt.surface
        if(nocturne){
            NocturneArt.panel(c,rect,r,density,p)
        }else if(p.glassStyle=="Gradient"){
            val angle=Math.toRadians(p.gradientAngle.toDouble());val dx=kotlin.math.cos(angle).toFloat()*w/2;val dy=kotlin.math.sin(angle).toFloat()*h/2
            fun tint(opacity:Int)=(a*opacity/100) shl 24
            paint.shader=LinearGradient(w/2f-dx,h/2f-dy,w/2f+dx,h/2f+dy,intArrayOf(tint(p.finish.start),tint(p.finish.end)),null,Shader.TileMode.CLAMP)
        }else if(p.glassStyle=="Silver"){
            paint.shader=LinearGradient(0f,0f,w.toFloat(),h*.45f,
                intArrayOf(180,252,192,236).map{Color.argb(a,it,it,it)}.toIntArray(),
                floatArrayOf(0f,.28f,.68f,1f),Shader.TileMode.CLAMP)
        }else{
            val gray=when(p.glassStyle){
                "Frost"->238
                "Graphite"->53
                "Smoke"->24
                FlatArt.surface->FlatArt.gray
                "Obsidian"->8
                else->0
            }
            paint.color=Color.argb(a,gray,gray,gray)
        }
        if(!nocturne)c.drawPath(p.finish.outline(rect,r,density),paint)
        paint.shader=null
        // Nocturne brings its own light. Texture, frost, shade and glow controls still apply.
        GlassEffects.decorate(c,rect,r,density,if(nocturne)p.copy(highlight=0) else p)
        if(nocturne)NocturneArt.rim(c,rect,r,density,p)
        paint.style=Paint.Style.STROKE; paint.strokeWidth=(density*p.borderWidth).coerceAtLeast(1f); paint.color=Color.argb(p.border*255/100,255,255,255); if(p.borderWidth>0 && !nocturne)c.drawPath(p.finish.outline(rect,r,density),paint)
        if(p.finish.intensity<100)c.drawColor(Color.argb(p.finish.intensity*255/100,0,0,0),PorterDuff.Mode.DST_IN)
        return b
    }
    fun photo(ctx:Context,p:Preset,w:Int,h:Int,density:Float): Bitmap? {
        if(p.photo.isEmpty())return null; val src=CanvasArt.localImage(ctx,p.photo)?:return null
        val b=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888); val c=Canvas(b); val r=p.radius*density; val path=p.finish.outline(RectF(0f,0f,w.toFloat(),h.toFloat()),r,density); c.clipPath(path)
        val s=maxOf(w.toFloat()/src.width,h.toFloat()/src.height)*p.finish.zoom/100f; val dw=src.width*s; val dh=src.height*s
        val left=(w-dw)*(100-p.finish.x)/200f;val top=(h-dh)*(100-p.finish.y)/200f
        c.drawBitmap(src,null,RectF(left,top,left+dw,top+dh),Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)); return b
    }
    fun icon(drawable: android.graphics.drawable.Drawable, monochrome:Boolean=true): Bitmap { val b=Bitmap.createBitmap(96,96,Bitmap.Config.ARGB_8888); drawable.setBounds(0,0,96,96); drawable.draw(Canvas(b)); if(!monochrome)return b; val out=Bitmap.createBitmap(96,96,Bitmap.Config.ARGB_8888); Canvas(out).drawBitmap(b,0f,0f,Paint().apply{colorFilter=ColorMatrixColorFilter(ColorMatrix().apply{setSaturation(0f)})}); return out }
}
