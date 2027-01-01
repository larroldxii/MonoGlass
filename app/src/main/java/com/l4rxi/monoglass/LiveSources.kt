package com.l4rxi.monoglass

import android.content.Context
import android.os.BatteryManager
import android.provider.CalendarContract
import androidx.work.*
import java.util.concurrent.TimeUnit

/**
 * Refreshes battery widgets when the charge or charger changes, and calendar widgets when an event does,
 * without waiting for the periodic update. Android wakes the app for plugging in and calendar edits.
 * The charge level and unplugging only reach it while the app is running.
 */
internal object LiveSources {
    private const val CHARGING="battery-plugged"
    private const val CALENDAR="calendar-changed"
    private val batteryInfo=setOf("Battery","Battery temperature","Charging status")
    private val batterySmart=setOf("Low battery","Battery colors")

    fun battery(p:Preset)=p.type=="Battery" || p.smart.mode in batterySmart || Regex("\\bbattery\\b").containsMatchIn(p.kit.vars) || p.layers.any{l->
        !l.hidden && (l.kind=="Battery" || l.kind in setOf("Ring","System info") && l.option in batteryInfo || l.option=="Live capsule" ||
            listOf(l.meter,l.condition).any{Regex("\\bbattery\\b").containsMatchIn(it)} ||
            Expressions.token.findAll(l.value).any{"battery" in it.value})
    }
    fun calendar(p:Preset)=p.kit.home.agenda || p.layers.any{l->
        !l.hidden && (l.kind=="Agenda" || l.option=="Live capsule" || l.kind=="Calendar" && l.option in setOf("Week agenda","Agenda switch"))}

    private fun widgets(c:Context,test:(Preset)->Boolean):List<Int> {
        val store=Store(c)
        return GlassWidget.ids(c).filter{id->
            val root=store.widget(id)?:return@filter false
            val page=StackEngine.resolve(c,id,root).design
            test(page) || test(SmartRules.effective(c,page))
        }
    }
    fun render(c:Context,name:String,test:(Preset)->Boolean)=widgets(c,test).forEach{id->
        runCatching{GlassWidget.render(c,id)}.onFailure{StudioDiagnostics.record(c,"$name refresh failed",it)}
    }
    /** Whether any page of any widget, shown now or not, needs the source. */
    private fun wanted(c:Context,test:(Preset)->Boolean):Boolean{
        val store=Store(c)
        val roots=GlassWidget.ids(c).toList().mapNotNull{store.widget(it)}
        if(roots.any(test))return true
        val linked=roots.flatMap{it.kit.pages+listOf(it.smart.alternate,it.smart.night)}.filter{it.isNotBlank()}.toSet()
        return linked.isNotEmpty() && store.presets().any{it.id in linked && test(it)}
    }
    private fun charging(c:Context)=c.getSystemService(BatteryManager::class.java)?.isCharging==true

    /** Waits for the charger. Only set up while unplugged, otherwise it would run at once. */
    fun armCharger(c:Context){
        val work=WorkManager.getInstance(c)
        if(!wanted(c,::battery)){work.cancelUniqueWork(CHARGING);return}
        if(charging(c))return
        work.enqueueUniqueWork(CHARGING,ExistingWorkPolicy.KEEP,OneTimeWorkRequestBuilder<ChargerWorker>()
            .setConstraints(Constraints.Builder().setRequiresCharging(true).build()).build())
    }
    fun watchCalendar(c:Context,policy:ExistingWorkPolicy=ExistingWorkPolicy.KEEP){
        val work=WorkManager.getInstance(c)
        if(!TapTargets.calendarAllowed(c) || !wanted(c,::calendar)){work.cancelUniqueWork(CALENDAR);return}
        work.enqueueUniqueWork(CALENDAR,policy,OneTimeWorkRequestBuilder<CalendarWorker>().setConstraints(Constraints.Builder()
            .addContentUriTrigger(CalendarContract.CONTENT_URI,true)
            .setTriggerContentUpdateDelay(2,TimeUnit.SECONDS).setTriggerContentMaxDelay(15,TimeUnit.SECONDS).build()).build())
    }
    fun arm(c:Context){
        runCatching{armCharger(c);watchCalendar(c)}.onFailure{StudioDiagnostics.record(c,"Live updates unavailable",it)}
    }
}

class ChargerWorker(c:Context,params:WorkerParameters):Worker(c,params){
    override fun doWork():Result{
        LiveSources.render(applicationContext,"Charger",LiveSources::battery)
        return Result.success()
    }
}

class CalendarWorker(c:Context,params:WorkerParameters):Worker(c,params){
    override fun doWork():Result{
        LiveSources.render(applicationContext,"Calendar",LiveSources::calendar)
        // A content trigger fires once. Replacing this finished work sets up the next one.
        LiveSources.watchCalendar(applicationContext,ExistingWorkPolicy.REPLACE)
        return Result.success()
    }
}
