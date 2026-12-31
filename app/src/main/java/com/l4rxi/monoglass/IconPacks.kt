package com.l4rxi.monoglass

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.util.LruCache
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

/** Icons as the phone shows them, or straight from an installed icon pack. */
internal object IconPacks {
    private val themes=listOf("org.adw.ActivityStarter.THEMES","org.adw.launcher.THEMES","com.novalauncher.THEME")
    // A pack lists thousands of icons, and a widget asks for up to ten at a time.
    private val maps=LruCache<String,Map<String,String>>(2)

    fun installed(ctx:Context):List<Pair<String,String>> {
        val pm=ctx.packageManager
        val queries=themes.map(::Intent)+Intent(Intent.ACTION_MAIN).addCategory("com.novalauncher.THEME")
        return queries.flatMap{runCatching{pm.queryIntentActivities(it,PackageManager.GET_META_DATA)}.getOrDefault(emptyList())}
            .map{it.activityInfo.packageName}.distinct()
            .map{it to runCatching{pm.getApplicationLabel(pm.getApplicationInfo(it,0)).toString()}.getOrDefault(it)}
            .sortedBy{it.second.lowercase()}
    }

    private fun launcher(ctx:Context,app:String):ComponentName?=
        runCatching{ctx.packageManager.getLaunchIntentForPackage(app)?.component}.getOrNull()

    /**
     * Samsung swaps in icons applied with Galaxy Themes or Theme Park when an app asks the package manager.
     * Loading the icon from the app's own resources would skip that. The launcher entry can have its own icon.
     */
    fun system(ctx:Context,app:String):Drawable? {
        val pm=ctx.packageManager
        val entry=launcher(ctx,app)?.let{runCatching{pm.getActivityIcon(it)}.getOrNull()}
        return entry?:runCatching{pm.getApplicationIcon(app)}.getOrNull()
    }

    /** Reads the component to drawable list. The first entry for a component wins. */
    fun parse(xml:XmlPullParser):Map<String,String> {
        val found=HashMap<String,String>()
        while(xml.next()!=XmlPullParser.END_DOCUMENT){
            if(xml.eventType!=XmlPullParser.START_TAG || xml.name!="item")continue
            val component=xml.getAttributeValue(null,"component")?:continue
            val drawable=xml.getAttributeValue(null,"drawable")?:continue
            val key=component.substringAfter("ComponentInfo{","").substringBefore('}').trim()
            if('/' !in key || drawable.isBlank())continue
            val name=key.substringBefore('/')
            val entry=key.substringAfter('/').let{if(it.startsWith("."))name+it else it}
            found.putIfAbsent("$name/$entry",drawable)
        }
        return found
    }

    private fun map(ctx:Context,pack:String):Map<String,String> {
        val version=runCatching{ctx.packageManager.getPackageInfo(pack,0).lastUpdateTime}.getOrNull()?:return emptyMap()
        val key="$pack:$version"
        maps.get(key)?.let{return it}
        val res=ctx.packageManager.getResourcesForApplication(pack)
        fun id(type:String)=res.getIdentifier("appfilter",type,pack)
        val found=runCatching{
            if(id("xml")!=0)res.getXml(id("xml")).use{parse(it)}
            else (if(id("raw")!=0)res.openRawResource(id("raw")) else res.assets.open("appfilter.xml")).use{
                parse(XmlPullParserFactory.newInstance().newPullParser().apply{setInput(it,null)})
            }
        }.getOrDefault(emptyMap())
        maps.put(key,found)
        return found
    }

    /** Null when the pack has no icon for this app. */
    fun icon(ctx:Context,pack:String,app:String):Drawable?=runCatching{
        val entry=launcher(ctx,app)?:return@runCatching null
        val name=map(ctx,pack)["$app/${entry.className}"]?:return@runCatching null
        val res=ctx.packageManager.getResourcesForApplication(pack)
        val id=res.getIdentifier(name,"drawable",pack).takeIf{it!=0}?:res.getIdentifier(name,"mipmap",pack)
        if(id==0)null else res.getDrawable(id,null)
    }.getOrNull()
}
