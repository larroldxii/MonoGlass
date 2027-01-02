package com.l4rxi.monoglass

/**
 * Decides which templates lead the gallery. Everything else stays in the archive: still searchable,
 * still in its own collection, and still available to favorites, recents and sets.
 */
internal object GalleryShelf {
    const val archive="Archive"

    /** The first page, in order. */
    val opening=listOf("Time / mono","Turntable","Weather station","Orbit","Now playing","System monitor",
        "Month at a glance","Until then","Photo frame","Vinyl player","Daily dashboard","Upcoming agenda")

    private val rest=listOf(
        "Battery",
        "Nocturne time","Nocturne player","Nocturne weather","Nocturne power","Nocturne vitals","Nocturne month",
        "Nocturne agenda","Nocturne hands",
        "Today's checklist","Across the world","Photo mosaic","Usage today","Quick controls","App list","App grid","Room dashboard",
        // Motion and tap panels
        "Pulse clock","Moving skies","Signal player","Charge loop","Shift dashboard",
        // Clocks and dates
        "Time / summit","Split flap","Pixel desk","Quartz 24","Dot grid","Minute marks","Brushed steel","Void",
        "Monolith","Kage","Steel calendar","First and last","Fog bank","Midnight dial",
        // Music
        "Sleeve / full bleed","Now playing · Lumen","Afterglow","Master tape","Waveform",
        "Digital dusk","Night wave","Eclipse play","Needle strip","Plexamp / Compact disc","Plexamp / Cassette",
        "Spotify / Spectrum","Spotify / Sleeve",
        // Weather, power and device
        "Weather / hourly","Power rings","Charge dial","Block party","Radial power","Triple reserve",
        // Photos
        "Photo frame · Lumen","Gallery","Collage","Paper trail",
        // Planning, tools and home
        "Day view","Month at a glance · Lumen","Day planner","Daily sweep","Small wins","Focus","Commute desk",
        "Dual Panel","Everything","Pixel launch","Scene Deck","Bedside")

    val picks=opening+rest
    private val rank=picks.withIndex().associate{it.value to it.index}

    fun archived(d:StudioLibrary.Design)=d.title !in rank

    /** Search reaches the whole library. Collections stay complete, with the strongest cards first. */
    fun shows(d:StudioLibrary.Design,category:String,searching:Boolean)=when(category){
        archive->archived(d)
        "All"->searching || !archived(d)
        in GalleryIndex.groups->searching || !archived(d)
        else->true
    }
    fun order(designs:List<StudioLibrary.Design>)=designs.sortedBy{rank[it.title]?:picks.size}

    /** Chips worth a place in the scrolling row. The category browser still lists every collection. */
    fun chips(categories:List<String>):List<String>{
        val counts=StudioLibrary.designs.filterNot(::archived).groupingBy{it.category}.eachCount()
        val always=listOf("All","Favorites","Recent","Recent favorites","Classic",archive)+GalleryIndex.groups
        return categories.filter{it in always || (counts[it]?:0)>1}
    }
}
