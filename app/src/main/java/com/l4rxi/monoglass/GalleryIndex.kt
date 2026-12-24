package com.l4rxi.monoglass



internal object GalleryIndex {
    val groups=listOf("Clocks & dates","Music & media","Weather & power","Photos & art","Tools & actions")
    val looks=listOf("OLED","Light","Textured","Reflective")
    val backgrounds=listOf("Transparent","Translucent","Opaque")
    val functions=listOf("Time","Music","Weather","Calendar","Power","Interactive")
    private val grid=Regex("""(\d)\s*[x×]\s*(\d)""")
    fun normalize(s:String)=grid.replace(s.lowercase(),"$1x$2").trim()
    data class Entry(val words:String,val tags:Set<String>){
        fun matches(terms:List<String>,q:GalleryQuery)=terms.all{it in words} &&
            (q.size.isEmpty() || q.size in tags) && (q.function.isEmpty() || q.function in tags) &&
            (q.look.isEmpty() || q.look in tags) && (q.opacity.isEmpty() || q.opacity in tags)
    }
    fun entry(d:StudioLibrary.Design,p:Preset):Entry{
        val layers=p.layers.filterNot{it.hidden}
        val tags=mutableSetOf(if(d.wide)"Wide" else "Square")
        looks.filterTo(tags){GalleryQuery(look=it).accepts(d.wide,p)}
        backgrounds.filterTo(tags){GalleryQuery(opacity=it).accepts(d.wide,p)}
        functions.filterTo(tags){GalleryQuery(function=it).accepts(d.wide,p)}
        if("Time" in tags || "Calendar" in tags || layers.any{it.kind=="Date"})tags+=groups[0]
        if("Music" in tags)tags+=groups[1]
        if("Weather" in tags || "Power" in tags || layers.any{it.kind=="System info"})tags+=groups[2]
        if(layers.any{it.kind in listOf("Photo","Photo collage","Slideshow","GIF","Album art")})tags+=groups[3]
        if("Interactive" in tags || tags.none{it in groups})tags+=groups[4]
        val words=listOf(d.title,d.description,d.category,p.glassStyle,p.finish.material,
            InstalledWidgets.recommendation(p).substringBefore(" ·"),tags.filterNot{it in groups}.joinToString(" "),
            layers.joinToString(" "){it.kind+" "+it.option}).joinToString(" ")
        return Entry(normalize(words),tags)
    }
    // Only keep filter flags and search terms for the current appearance.
    class Cache {
        private var key:Pair<String,Boolean>?=null
        private var items=emptyMap<StudioLibrary.Design,Entry>()
        fun entries(a:StudioAppearance):Map<StudioLibrary.Design,Entry>{
            val current=a.style to a.contrast
            if(current!=key){
                items=StudioLibrary.designs.associateWith{entry(it,a.template(it.build()))}
                key=current
            }
            return items
        }
    }
}
