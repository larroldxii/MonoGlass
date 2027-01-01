package com.l4rxi.monoglass

import android.content.Context
import android.net.Uri
import android.graphics.BitmapFactory
import android.graphics.Typeface
import org.json.JSONArray
import org.json.JSONObject
import java.io.*
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

internal object StudioArchive {
    private const val LIMIT=128L*1024*1024
    private val safeName=Regex("[a-f0-9-]{1,80}\\.(jpg|png|font|gif)")
    data class Restored(val presets:List<Preset>,val theme:String?,val styles:Map<String,String> = emptyMap(), val drafts:List<WidgetDraft> = emptyList(),val setup:SetupPack?=null){
        fun install(c:Context):Int{
            drafts.sortedBy { it.updatedAt }.forEach { Store(c).saveDraft(it) }
            if(presets.isNotEmpty())Store(c).merge(presets)
            setup?.let{
                val data=it.json(presets).put("designs",JSONArray(presets.map{p->p.json()}))
                c.getSharedPreferences("mockups",0).edit().putString("Imported "+presets.first().id.take(8),data.toString()).apply()
            }
            val prefs=c.getSharedPreferences("personal_styles_v1",0)
            val existing=mutableMapOf<String,Any?>().apply{putAll(prefs.all)}
            val editor=prefs.edit()
            var count=0
            for((name,value) in styles){
                var key=name
                var i=2
                while(key in existing && existing[key]!=value){
                    val suffix=" ("+(i++)+")"
                    key=name.take(40-suffix.length)+suffix
                }
                if(key !in existing){
                    existing[key]=value
                    editor.putString(key,value)
                    count++
                }
            }
            if(count>0)editor.apply()
            Vault.changed(c)
            return count
        }
    }
    private fun cleanStyle(raw:String)=PersonalStyle.encode(Preset.parse(JSONObject(raw)))
    internal fun assets(p:Preset)=buildList {
        add(p.photo);p.layers.forEach{l->add(l.photo);add(l.iconFile);add(l.fontFile);add(l.gifFile);addAll(l.photos)}
    }.filter{it.matches(safeName)}.distinct()
    fun shareCopy(p:Preset)=p.copy(folder="",kit=p.kit.copy(pages=emptyList()),smart=if(p.smart.mode=="Saved styles")SmartRule() else p.smart.remap(emptyMap()).copy(dayLook="",nightLook=""),layers=p.layers.map{l->l.copy(componentId="",componentLayer="",latitude="",longitude="",url="",value=if(l.kind=="HA control")"" else l.value,action=if(l.action in listOf("Home Assistant","Open URL"))"None" else l.action)}).let{if(it.type=="Weather")it.copy(title="",subtitle="")else it}
    /** Copies for a pack. Links between the designs in it are kept, and everything else private is left out. */
    fun packCopies(items:List<Preset>,folders:Boolean):List<Preset> {
        val ids=items.associate{it.id to it.id}
        return items.map{p->
            val smart=if(p.smart.mode=="Saved styles")SmartRule() else p.smart.remap(ids).copy(dayLook="",nightLook="")
            shareCopy(p).copy(folder=if(folders)p.folder else "",kit=p.kit.copy(pages=p.kit.pages.filter{it in ids}),smart=smart)
        }
    }
    fun all(c:Context):List<Preset> {
        val store=Store(c)
        val saved=store.presets()
        val installed=GlassWidget.ids(c).asSequence().mapNotNull{store.widget(it)}.toList()
        return saved+installed.filter{p->saved.none{it.json().toString()==p.json().toString()}}.map{it.copy(id=UUID.randomUUID().toString(),name=(it.name+" (installed)").take(80))}
    }
    fun write(c:Context,out:OutputStream,presets:List<Preset>,theme:String?=null,previews:Boolean=false,setup:SetupPack?=null){
        val styles=JSONObject()
        if(theme!=null && !previews){
            c.getSharedPreferences("personal_styles_v1",0).all.forEach{(key,value)->
                if(value is String && key.isNotBlank())styles.put(key,JSONObject(cleanStyle(value)))
            }
        }
        val drafts = if (theme != null && !previews) Store(c).drafts() else emptyList()
        val entries = presets + drafts.map { it.preset }
        require(entries.size<=250 && (entries.isNotEmpty() || styles.length()>0)){"Choose up to 250 designs or save a personal style first"}
        val files=entries.flatMap{assets(it)}.distinct().map{File(c.filesDir,it)}.filter{it.isFile}
        require(files.size<=1000&&files.sumOf{it.length()}<=LIMIT){"Backup exceeds 128 MB"}
        val header=JSONObject().put("format","MonoGlass").put("version",1).put("presets",JSONArray(presets.map{it.json()}))
        if(setup!=null)header.put("setup",setup.json(presets))
        if (drafts.isNotEmpty()) header.put("drafts",JSONArray(drafts.map { it.json() }))
        if(theme!=null)header.put("theme",theme)
        if(styles.length()>0)header.put("personalStyles",styles)
        val bytes=header.toString().toByteArray(Charsets.UTF_8);require(bytes.size<=4*1024*1024)
        ZipOutputStream(BufferedOutputStream(out)).use{zip->
            zip.putNextEntry(ZipEntry("manifest.json"));zip.write(bytes);zip.closeEntry()
            if(previews){
                var left=LIMIT-files.sumOf{it.length()}
                // Theme extras are standalone files for launchers, never installed as widget assets.
                fun extra(name:String,data:ByteArray) {
                    require(data.size<=left){"Theme pack exceeds 128 MB"}
                    zip.putNextEntry(ZipEntry(name))
                    zip.write(data)
                    zip.closeEntry()
                    left-=data.size
                }
                val radius=(presets.first().radius*3).coerceIn(0,128)
                StudioIcons.names.forEach { name->
                    val bytes=ByteArrayOutputStream()
                    StudioIcons.tile(name,radius).compress(android.graphics.Bitmap.CompressFormat.PNG,100,bytes)
                    extra("icons/"+name+".png",bytes.toByteArray())
                }
                val wallpaper=presets.asSequence().flatMap{it.layers.asSequence()}
                    .firstOrNull{it.label=="Wallpaper" && it.photo.endsWith(".jpg")}?.photo
                if(setup!=null){
                    val bytes=ByteArrayOutputStream()
                    StudioPaper.bitmap(setup.paper,1080,2160).compress(android.graphics.Bitmap.CompressFormat.JPEG,98,bytes)
                    extra("wallpaper.jpg",bytes.toByteArray())
                }else files.find{it.name==wallpaper && it.length()<=15L*1024*1024}?.let{extra("wallpaper.jpg",it.readBytes())}
                presets.forEachIndexed{index,p->
                    if(p.type=="Custom" && left>0){
                        val preview=p.copy(layers=p.layers.map{l->
                            if(l.kind in listOf("Shape","Photo","Text","Icon","Button") && !Expressions.active(l))l.copy(accent=false)
                            else CanvasLayer.create("Text").copy(x=l.x,y=l.y,width=l.width,height=l.height,hidden=l.hidden,value=l.kind,size=11)
                        })
                        val out=ByteArrayOutputStream()
                        CanvasArt.render(c,preview,360,240,1f).compress(android.graphics.Bitmap.CompressFormat.PNG,100,out)
                        if(out.size()<=left){
                            zip.putNextEntry(ZipEntry("previews/"+index+".png"));zip.write(out.toByteArray());zip.closeEntry()
                            left-=out.size()
                        }
                    }
                }
            }
            files.forEach{f->zip.putNextEntry(ZipEntry("assets/"+f.name));f.inputStream().use{it.copyTo(zip)};zip.closeEntry()}
        }
    }
    fun write(c:Context,uri:Uri,presets:List<Preset>,theme:String?=null,previews:Boolean=false,setup:SetupPack?=null){
        val out=c.contentResolver.openOutputStream(uri,"wt")?:error("Cannot open destination")
        out.use{write(c,it,presets,theme,previews,setup)}
    }
    data class Selection(val indices: Set<Int>, val settings: Boolean, val manifest: String)
    data class Preview(val entries: List<Preset>, val savedCount: Int, val files: Set<String>,
        val styleCount: Int, val theme: String?, val manifest: String)

    fun read(c:Context,uri:Uri, selection: Selection? = null, inspect: ((Preview)->Unit)? = null):Restored {
        val temp=File(c.cacheDir,"restore-"+UUID.randomUUID()).apply{mkdirs()}
        val moved=mutableListOf<File>()
        try{
            var manifest:JSONObject?=null;var total=0L;var count=0
            val source=c.contentResolver.openInputStream(uri)?:error("Cannot open archive")
            ZipInputStream(BufferedInputStream(source)).use{zip->
                while(true){
                    val e=zip.nextEntry?:break;count++;require(count<=1276&&!e.isDirectory){"Invalid archive"}
                    val name=e.name
                    val extra=name=="wallpaper.jpg" || (name.startsWith("icons/") && name.endsWith(".png") &&
                        name.removePrefix("icons/").removeSuffix(".png") in StudioIcons.names)
                    require(extra || name.matches(Regex("previews/[0-9]{1,3}[.]png"))||name=="manifest.json"||(name.startsWith("assets/")&&name.removePrefix("assets/").matches(safeName))){"Unexpected archive entry"}
                    val file=File(temp,if(extra)"extra-"+name.substringAfterLast("/") else if(name.startsWith("previews/"))"preview-"+name.substringAfter("/") else if(name=="manifest.json")name else name.removePrefix("assets/"))
                    require(!file.exists()){"Duplicate archive entry"}
                    val cap=if(name=="manifest.json")4L*1024*1024 else 15L*1024*1024
                    var size=0L
                    file.outputStream().use{out->val buffer=ByteArray(8192);while(true){val n=zip.read(buffer);if(n<0)break;size+=n;total+=n;require(size<=cap&&total<=LIMIT+4L*1024*1024){"Archive too large"};out.write(buffer,0,n)}}
                    if(name=="manifest.json")manifest=JSONObject(file.readText(Charsets.UTF_8))
                    zip.closeEntry()
                }
            }
            val header=manifest?:error("Missing manifest");require(header.optString("format")=="MonoGlass"&&header.optInt("version")==1){"Unsupported archive"}
            val styles=mutableMapOf<String,String>()
            header.optJSONObject("personalStyles")?.let{data->
                data.keys().forEach{key->
                    require(key.length in 1..40 && key.isNotBlank())
                    val raw=data.getJSONObject(key)
                    require(raw.has("finish") && raw.has("layout"))
                    styles[key]=cleanStyle(raw.toString())
                }
            }
            val arr=header.getJSONArray("presets")
            val draftArray = header.optJSONArray("drafts") ?: JSONArray()
            val countEntries = arr.length() + draftArray.length()
            require(countEntries <= 250 && (countEntries > 0 || styles.isNotEmpty()))
            val drafts = List(draftArray.length()) { WidgetDraft.parse(draftArray.getJSONObject(it)) }
            val saved = List(arr.length()) { Preset.parse(arr.getJSONObject(it)) }
            val entries = saved + drafts.map { it.preset }
            val theme = header.optString("theme").takeIf { it in StudioThemes.names }
            val manifestText = header.toString()
            if (inspect != null) {
                val files = entries.flatMap { assets(it) }.filter { File(temp,it).isFile }.toSet()
                inspect(Preview(entries,saved.size,files,styles.size,theme,manifestText))
                return Restored(emptyList(),null)
            }
            require(selection == null || selection.manifest == manifestText) { "Archive changed. Open it again." }
            val selected = saved.filterIndexed { i,_ -> selection == null || i in selection.indices }
            val selectedDrafts = drafts.filterIndexed { i,_ -> selection == null || i + saved.size in selection.indices }
            val designs = selected + selectedDrafts.map { it.preset }
            val remap=HashMap<String,String>()
            designs.flatMap{assets(it)}.distinct().forEach{name->
                val old=File(temp,name)
                if(old.isFile){
                    val ext=name.substringAfterLast('.')
                    if(ext=="font")Typeface.createFromFile(old) else if(ext=="gif")require(AnimatedAssets.valid(old)){"Invalid GIF"} else {
                        val opts=BitmapFactory.Options().apply{inJustDecodeBounds=true};BitmapFactory.decodeFile(old.path,opts)
                        require(opts.outWidth in 1..2048&&opts.outHeight in 1..2048){"Invalid image dimensions"}
                    }
                    val new=UUID.randomUUID().toString()+"."+ext;val dest=File(c.filesDir,new);moved.add(dest);old.copyTo(dest);remap[name]=new
                }
            }
            fun asset(name:String)=remap[name].orEmpty()
            val ids=designs.associate{it.id to UUID.randomUUID().toString()}
            val savedIds = ids.filterKeys { key -> selected.any { it.id == key } }
            fun restore(p: Preset) = p.copy(id=ids.getValue(p.id),kit=p.kit.copy(pages=p.kit.pages.mapNotNull{savedIds[it]}),smart=p.smart.remap(savedIds),photo=asset(p.photo),layers=p.layers.map{l->l.copy(componentId=savedIds[l.componentId].orEmpty(),photo=asset(l.photo),fontFile=asset(l.fontFile),iconFile=asset(l.iconFile),gifFile=asset(l.gifFile),photos=l.photos.mapNotNull{remap[it]})})
            val settings = selection?.settings != false
            val restored=selected.map(::restore)
            val setup=if(selected.size==saved.size)header.optJSONObject("setup")?.let{SetupPack.read(it,restored)} else null
            return Restored(restored, theme.takeIf { settings },
                if (settings) styles else emptyMap(), selectedDrafts.map { it.copy(preset=restore(it.preset)) },setup)
        }catch(e:Exception){moved.forEach{it.delete()};throw e}finally{temp.deleteRecursively()}
    }
}
