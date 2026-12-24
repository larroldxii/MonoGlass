package com.l4rxi.monoglass

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

internal object InstalledWidgets {
    data class Snapshot(val time:Long,val preset:Preset)
    private fun prefs(c:Context)=c.getSharedPreferences("monoglass",0)
    fun history(c:Context,id:Int):List<Snapshot>{
        val list=runCatching{JSONArray(prefs(c).getString("layouts:$id","[]"))}.getOrNull()?:return emptyList()
        return (0 until list.length()).mapNotNull{i->runCatching{
            val entry=list.getJSONObject(i)
            Snapshot(entry.getLong("time"),Preset.parse(entry.getJSONObject("design")))
        }.getOrNull()}
    }

    fun record(c:Context,id:Int,previous:Preset?,next:Preset){
        if(previous==null || previous==next)return
        val items=listOf(Snapshot(System.currentTimeMillis(),previous))+history(c,id).take(4)
        val data=JSONArray(items.map{JSONObject().put("time",it.time).put("design",it.preset.json())})
        prefs(c).edit().putString("layouts:$id",data.toString()).apply()
    }

    fun recommendation(p:Preset):String{
        val layers=p.layers.filterNot{it.hidden}
        return when{
            layers.any{it.kind in setOf("Agenda","Calendar","Checklist") || it.option in setOf("Seven days","Forecast switch")} ->
                "4 × 4 · room for rows and dates"
            layers.any{it.kind=="Analog clock"} || p.type=="Photo" || layers.singleOrNull()?.kind in listOf("Photo","Ring","Slideshow") ->
                "2 × 2 · square face"
            WidgetHealth.media(p) || layers.size>=4 || p.type=="Weather" ->
                "4 × 2 · wide controls and labels"
            else -> "3 × 2 · compact layout"
        }
    }

    fun duplicate(p:Preset)=p.copy(id=UUID.randomUUID().toString(),name=p.name.take(75)+" copy")
    fun styled(source:Preset,target:Preset)=PersonalStyle.copy(source,target).copy(
        layout=target.layout,wideLayout=target.wideLayout,padding=target.padding,font=target.font)

    private fun group(c:Context,id:Int)=prefs(c).getString("link:$id",null)
    fun peers(c:Context,id:Int):List<Int>{
        val key=group(c,id)?:return emptyList()
        return GlassWidget.ids(c).filter{it!=id && group(c,it)==key}
    }
    fun unlink(c:Context,id:Int){
        val others=peers(c,id)
        val edit=prefs(c).edit().remove("link:$id")
        if(others.size==1)edit.remove("link:"+others.first())
        edit.apply()
    }

    // Submit first. A failed render must not advance the restore history.
    private fun applyOne(c:Context,id:Int,old:Preset,next:Preset):Boolean{
        val store=Store(c)
        if(id !in GlassWidget.ids(c) || store.widget(id)!=old)return false
        if(old==next)return true
        return try{
            store.bind(id,next)
            GlassWidget.render(c,id)
            record(c,id,old,next)
            true
        }catch(e:Exception){
            if(id in GlassWidget.ids(c)){
                store.bind(id,old)
                runCatching{GlassWidget.render(c,id)}
            }
            StudioDiagnostics.record(c,"Widget manager update failed",e)
            false
        }
    }

    fun replace(c:Context,id:Int,old:Preset,next:Preset):Boolean{
        if(!applyOne(c,id,old,next))return false
        unlink(c,id)
        runCatching{
            Weather.schedule(c)
            Weather.refreshOne(c,id)
        }.onFailure{StudioDiagnostics.record(c,"Refresh scheduling failed",it)}
        return true
    }

    fun link(c:Context,sourceId:Int,ids:Set<Int>):Int{
        val store=Store(c)
        val source=store.widget(sourceId)?:return 0
        if(sourceId !in GlassWidget.ids(c))return 0
        val key=group(c,sourceId)?:UUID.randomUUID().toString()
        val edit=prefs(c).edit()
        var count=0
        for(id in ids-sourceId){
            if(group(c,id)!=null && peers(c,id).isNotEmpty())continue
            val old=store.widget(id)?:continue
            if(applyOne(c,id,old,styled(source,old))){
                edit.putString("link:$id",key)
                count++
            }
        }
        if(count>0)edit.putString("link:$sourceId",key).apply()
        return count
    }

    fun afterEdit(c:Context,id:Int,old:Preset?,next:Preset):Int{
        record(c,id,old,next)
        if(old==null || styled(next,old)==styled(old,old))return 0
        val store=Store(c)
        return peers(c,id).count{other->
            val target=store.widget(other)?:return@count true
            !applyOne(c,other,target,styled(next,target))
        }
    }
}
