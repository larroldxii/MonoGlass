package com.l4rxi.monoglass

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.*
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import android.util.TypedValue
import android.os.BatteryManager
import android.media.session.*
import android.media.MediaMetadata
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class GlassWidget: AppWidgetProvider() {
    override fun onUpdate(c:Context,m:AppWidgetManager,ids:IntArray){val store=Store(c);val unbound=ids.filter{store.pendingToken()==null&&store.widget(it)==null&&store.pendingForNew(it)!=null};if(unbound.size==1){val id=unbound.first();store.pendingForNew(id)?.let{store.bind(id,it);store.clearPending()}};ids.forEach{runCatching{render(c,it)}.onFailure{e->StudioDiagnostics.record(c,"Launcher update failed",e)}}; Weather.schedule(c);ids.forEach{id->store.widget(id)?.let{if(HomeAssistant.needsRefresh(SmartRules.effective(c,it)))Weather.refreshOne(c,id)}}}
    override fun onAppWidgetOptionsChanged(c:Context,m:AppWidgetManager,id:Int,options:Bundle){runCatching{render(c,id)}.onFailure{StudioDiagnostics.record(c,"Widget resize failed",it);RestoreWidgets.retryResize(c,id)}}
    override fun onDeleted(c:Context,ids:IntArray){ids.forEach{Store(c).remove(it);WidgetHealth.remove(c,it);StackEngine.clear(c,it)};Weather.schedule(c)}
    override fun onDisabled(c:Context){Weather.schedule(c)}
    companion object {
        fun ids(c:Context)=AppWidgetManager.getInstance(c).getAppWidgetIds(ComponentName(c,GlassWidget::class.java))
        fun renderAll(c:Context){ids(c).forEach{runCatching{render(c,it)}}}
        fun render(c:Context,id:Int){
            val started=android.os.SystemClock.elapsedRealtime()
            try {
                submit(c,id)
                runCatching{DayTurn.schedule(c)}
                runCatching{HomeSize.learn(c,id)}
                WidgetHealth.rendered(c,id,true,android.os.SystemClock.elapsedRealtime()-started)
            } catch(e:Exception){
                WidgetHealth.rendered(c,id,false,android.os.SystemClock.elapsedRealtime()-started)
                throw e
            }
        }
        fun preview(c:Context,id:Int,draft:Preset){
            require(id in ids(c) && Store(c).widget(id)!=null)
            submit(c,id,draft)
        }
        private fun submit(c:Context,id:Int,preview:Preset?=null){
            val m=AppWidgetManager.getInstance(c)
            val page=if(preview!=null)StackEngine.Page(preview,0,1,"Dots") else StackEngine.resolve(c,id,Store(c).widget(id)?:Preset())
            val p=preview?:SmartRules.effective(c,page.design)
            fun layout(width:Int?=null,height:Int?=null):RemoteViews{
                val h=height?:m.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,140).takeIf{it>0}?:140
                return StackEngine.wrap(c,id,page,views(c,id,p,width,if(page.total>1)h-36 else h,preview!=null))
            }
            // Some launcher/display transitions supply unusable size lists or reject size-map RemoteViews.
            // A failed responsive update must not prevent the ordinary single-layout update.
            if(android.os.Build.VERSION.SDK_INT>=31){
                try{
                    val sizes=FoldOptions.sizes(m.getAppWidgetOptions(id).getParcelableArrayList<android.util.SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES).orEmpty(),p.wideAt)
                    if(!sizes.isNullOrEmpty()){
                        m.updateAppWidget(id,RemoteViews(sizes.associateWith{layout(it.width.toInt(),it.height.toInt())}))
                        return
                    }
                }catch(e:RuntimeException){StudioDiagnostics.record(c,"Responsive widget update failed; trying single layout",e)}
            }
            try{
                m.updateAppWidget(id,layout())
            }catch(e:RuntimeException){
                if(!p.kit.home.live)throw e
                StudioDiagnostics.record(c,"Retrying widget without motion",e)
                val still=p.copy(kit=p.kit.copy(home=p.kit.home.copy(live=false)))
                val h=m.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,140)
                m.updateAppWidget(id,StackEngine.wrap(c,id,page,views(c,id,still,null,if(page.total>1)h-36 else h,preview!=null)))
            }
        }
        fun views(c:Context,id:Int,p:Preset,overrideW:Int?=null,overrideH:Int?=null,previewOnly:Boolean=false):RemoteViews {
            val m=AppWidgetManager.getInstance(c); val o=if(id>=0)m.getAppWidgetOptions(id) else Bundle(); val wdp=(overrideW?:o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,200).takeIf{it>0}?:200).coerceIn(36,1200); val hdp=(overrideH?:o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,140).takeIf{it>0}?:140).coerceIn(24,1200)
            val (w,h)=HomeSize.card(wdp,hdp,HomeSize.span(o));val density=c.resources.displayMetrics.density
            val x=((wdp-w)*density/2).toInt();val y=((hdp-h)*density/2).toInt()
            return draw(c,id,p,w,h,previewOnly).apply{setViewPadding(android.R.id.background,x,y,x,y)}
        }
        private fun draw(c:Context,id:Int,p:Preset,wdp:Int,hdp:Int,previewOnly:Boolean):RemoteViews {
            val density=c.resources.displayMetrics.density
            if(p.type=="Custom"){
                val layout=StudioParts.forSize(p,wdp,hdp,id>=0 && StackEngine.expanded(c,id,p))
                val steps=if(id>=0)HomePanels.current(c,id,p) else emptyMap()
                return CanvasArt.views(c,id,HomePanels.project(layout,steps),wdp,hdp,previewOnly)
            }
            val p=BlackStyle.display(p,c)
            val d=minOf(density,480f/maxOf(wdp,hdp));val w=(wdp*d).toInt().coerceAtLeast(1);val h=(hdp*d).toInt().coerceAtLeast(1)
            val v=RemoteViews(c.packageName,R.layout.glass_widget); val color=(Color.parseColor(p.color) and 0xffffff) or ((255*p.layout.alpha/100) shl 24); val secondary=Color.argb(185*p.layout.alpha/100,Color.red(color),Color.green(color),Color.blue(color)); val pad=(p.padding*density).toInt()
            v.setImageViewBitmap(R.id.glass,WidgetImages.background(w,h,d,p)); v.setViewPadding(R.id.content,pad,pad,pad,pad)
            fun faded(src:android.graphics.Bitmap):android.graphics.Bitmap{
                if(p.layout.alpha==100)return src
                val out=android.graphics.Bitmap.createBitmap(src.width,src.height,android.graphics.Bitmap.Config.ARGB_8888)
                android.graphics.Canvas(out).drawBitmap(src,0f,0f,android.graphics.Paint().apply{alpha=255*p.layout.alpha/100})
                return out
            }
            fun visible(view:Int,yes:Boolean=true)=v.setViewVisibility(view,if(yes)View.VISIBLE else View.GONE)
            fun text(view:Int,s:String)=v.setTextViewText(view,s)
            fun size(view:Int,sp:Float)=v.setTextViewTextSize(view,TypedValue.COMPLEX_UNIT_SP,sp*p.font/100f)
            listOf(R.id.title,R.id.clock,R.id.button1,R.id.button2,R.id.button3).forEach{v.setTextColor(it,color)}; listOf(R.id.eyebrow,R.id.subtitle,R.id.date).forEach{v.setTextColor(it,secondary)}
            size(R.id.title,if(hdp<115)20f else 26f); size(R.id.clock,minOf(if(hdp<115)28f else 40f,((wdp-2*p.padding).coerceAtLeast(24)/3.15f)*100f/p.font/c.resources.configuration.fontScale)); size(R.id.subtitle,13f)
            val edit=Intent(c,WidgetEditorActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,id).putExtra("editing",true).setData(android.net.Uri.parse("monoglass://edit/$id")); v.setOnClickPendingIntent(R.id.root,TapTargets.classic(p)?.takeIf{!previewOnly && id>=0}?.let{TapTargets.pending(c,id,it,p.kit.player)}?:PendingIntent.getActivity(c,id,edit,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            visible(R.id.eyebrow,p.showHeader); val gravity=when(p.alignment){"Center"->android.view.Gravity.CENTER_HORIZONTAL;"Right"->android.view.Gravity.RIGHT;else->android.view.Gravity.LEFT}; listOf(R.id.title,R.id.subtitle,R.id.clock,R.id.date,R.id.eyebrow,R.id.music_time).forEach{v.setInt(it,"setGravity",gravity)}; text(R.id.eyebrow,p.type.uppercase()); text(R.id.title,p.title); text(R.id.subtitle,p.subtitle)
            when(p.type){
                "Clock"->{visible(R.id.clock); visible(R.id.date); visible(R.id.title,false); visible(R.id.subtitle,false); if(hdp<100)visible(R.id.eyebrow,false)}
                "Photo"->{val image=GlassArt.photo(c,p,w,h,d); if(image!=null){v.setImageViewBitmap(R.id.photo,faded(image)); visible(R.id.photo); visible(R.id.content,false)} else{text(R.id.title,"Choose a photo");text(R.id.subtitle,"Tap to edit")}}
                "Apps"->{visible(R.id.title,false);visible(R.id.subtitle,false);visible(R.id.apps);v.removeAllViews(R.id.apps); val count=((hdp-p.padding*2-20)/36).coerceIn(1,4);p.apps.take(count).forEach{ pkg -> runCatching{ val pm=c.packageManager; val i=pm.getApplicationInfo(pkg,0); val row=RemoteViews(c.packageName,R.layout.app_row);row.setTextViewText(R.id.app_name,pm.getApplicationLabel(i));row.setTextColor(R.id.app_name,color);row.setImageViewBitmap(R.id.app_icon,faded(GlassArt.icon(pm.getApplicationIcon(i),p.monochrome)));pm.getLaunchIntentForPackage(pkg)?.let{launch-> row.setOnClickPendingIntent(R.id.app_row,PendingIntent.getActivity(c,(id.toString()+pkg).hashCode(),launch,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))};v.addView(R.id.apps,row) } }; if(p.apps.isEmpty()){visible(R.id.subtitle);text(R.id.subtitle,"Tap to choose apps")}}
                "App grid"->{
                    visible(R.id.title,false);visible(R.id.subtitle,false);visible(R.id.apps);v.removeAllViews(R.id.apps)
                    val cols=minOf(p.columns,((wdp-p.padding*2)/42).coerceAtLeast(1))
                    val rows=((hdp-p.padding*2-(if(p.showHeader)16 else 0))/(if(p.labels)58 else 44)).coerceAtLeast(1)
                    p.apps.take(cols*rows).chunked(cols).forEach{packages->
                        val row=RemoteViews(c.packageName,R.layout.app_grid_row)
                        packages.forEach{pkg->
                            val cell=RemoteViews(c.packageName,R.layout.app_grid_cell)
                            runCatching{val pm=c.packageManager;val info=pm.getApplicationInfo(pkg,0);cell.setImageViewBitmap(R.id.grid_icon,faded(GlassArt.icon(pm.getApplicationIcon(info),p.monochrome)));cell.setTextViewText(R.id.grid_label,pm.getApplicationLabel(info));cell.setTextColor(R.id.grid_label,color);cell.setViewVisibility(R.id.grid_label,if(p.labels)View.VISIBLE else View.GONE);pm.getLaunchIntentForPackage(pkg)?.let{launch->cell.setOnClickPendingIntent(R.id.grid_cell,PendingIntent.getActivity(c,(id.toString()+pkg).hashCode(),launch,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))}}
                            row.addView(R.id.grid_row,cell)
                        }
                        repeat(cols-packages.size){row.addView(R.id.grid_row,RemoteViews(c.packageName,R.layout.app_grid_empty))}
                        v.addView(R.id.apps,row)
                    }
                    if(p.apps.isEmpty()){visible(R.id.subtitle);text(R.id.subtitle,"Tap to choose apps")}
                }
                "Music"->{val ctrl=Music.controller(c,p.kit.player); val meta=ctrl?.metadata; val playing=ctrl?.playbackState?.state==PlaybackState.STATE_PLAYING; size(R.id.title,19f);text(R.id.title,meta?.getString(MediaMetadata.METADATA_KEY_TITLE)?:"Nothing playing");text(R.id.subtitle,meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)?:if(ctrl==null && !Music.allowed(c))"Enable notification access" else "Media controls");val art=if(p.showArt&&hdp>=160)Music.art(ctrl) else null;if(art!=null){v.setImageViewBitmap(R.id.album_art,faded(art));visible(R.id.album_art)}
                    val duration=meta?.getLong(MediaMetadata.METADATA_KEY_DURATION)?:0L;val pos=Music.position(ctrl,duration)
                    if(p.layout.alpha>0&&p.showProgress&&duration>0&&hdp>=115){visible(R.id.music_progress);visible(R.id.music_time);v.setProgressBar(R.id.music_progress,1000,(pos.toDouble()/duration*1000).toInt().coerceIn(0,1000),false);text(R.id.music_time,Music.format(pos)+"   −"+Music.format(duration-pos));v.setTextColor(R.id.music_time,secondary)}
                    visible(R.id.buttons); listOf(R.id.button1 to "previous",R.id.button2 to "toggle",R.id.button3 to "next").forEach{(view,action)->v.setOnClickPendingIntent(view,WidgetActions.pending(c,id,action))};listOf(R.id.button1 to "Previous track",R.id.button2 to if(playing)"Pause" else "Play",R.id.button3 to "Next track").forEach{(view,label)->v.setContentDescription(view,label)};text(R.id.button1,"◀");text(R.id.button2,if(playing)"Ⅱ" else "▶");text(R.id.button3,"▶▶")}
                "Battery"->{val n=c.getSystemService(BatteryManager::class.java)?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1;text(R.id.title,if(n in 0..100)"$n%" else "—");text(R.id.subtitle,"Battery level · periodic update")}
                "Weather"->{val data=Weather.cached(c,p);text(R.id.title,data?.first?:"—°");text(R.id.subtitle,data?.second?:if(Weather.located(p))"Tap ↻ to load weather" else "Tap to set a location");visible(R.id.buttons);text(R.id.button2,"↻");v.setContentDescription(R.id.button2,"Refresh weather");v.setOnClickPendingIntent(R.id.button2,WidgetActions.pending(c,id,"weather"))}
            }
            return v
        }
    }
}
class WidgetActions: BroadcastReceiver(){
    override fun onReceive(c:Context,i:Intent){val action=i.getStringExtra("action")?:return;val id=i.getIntExtra("id",-1); if(action=="pin"){val widgetId=i.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,-1);val presetId=i.getStringExtra("preset");val store=Store(c);if(widgetId in GlassWidget.ids(c) && store.claimPin(widgetId,i.getStringExtra("token"),presetId)!=null){runCatching{GlassWidget.render(c,widgetId)}.onSuccess{StudioDiagnostics.record(c,"Launcher pin callback applied")}.onFailure{StudioDiagnostics.record(c,"Pin callback render failed",it)};Weather.schedule(c);if(HomeAssistant.needsRefresh(SmartRules.effective(c,store.widget(widgetId)?:return)))Weather.refreshOne(c,widgetId)} else StudioDiagnostics.record(c,"Skipped stale or already configured pin callback");return}; if(action.startsWith("details:")){
            if(id !in GlassWidget.ids(c))return
            val page=StackEngine.resolve(c,id,Store(c).widget(id)?:return)
            val design=SmartRules.effective(c,page.design)
            if(action!="details:"+design.id || design.layers.none{it.action=="Toggle details"})return
            StackEngine.toggleDetails(c,id,design)
            runCatching{GlassWidget.render(c,id)}.onFailure{StudioDiagnostics.record(c,"Details update failed",it)}
            return
        }
        if(action.startsWith("panel:")){
            if(id !in GlassWidget.ids(c))return
            val page=StackEngine.resolve(c,id,Store(c).widget(id)?:return)
            val design=SmartRules.effective(c,page.design)
            val prefix="panel:"+design.id+":"
            if(action.startsWith(prefix) && HomePanels.advance(c,id,design,action.removePrefix(prefix))){
                runCatching{GlassWidget.render(c,id)}.onFailure{StudioDiagnostics.record(c,"Panel update failed",it)}
            }
            return
        }
        if(action=="stackNext" || action=="stackPrevious"){
            if(id !in GlassWidget.ids(c))return
            val root=Store(c).widget(id)?:return
            val page=StackEngine.resolve(c,id,root,advance=action=="stackNext",previous=action=="stackPrevious")
            runCatching{GlassWidget.render(c,id)}.onFailure{StudioDiagnostics.record(c,"Stack navigation failed",it)}
            if(HomeAssistant.needsRefresh(page.design))Weather.refreshOne(c,id)
            return
        }
        if(action.startsWith("task:") || action.startsWith("switch:")){
            if(id !in GlassWidget.ids(c))return
            val store=Store(c)
            val page=StackEngine.resolve(c,id,store.widget(id)?:return)
            val original=page.design
            if(SmartRules.effective(c,original).id!=original.id)return
            val expanded=StackEngine.expanded(c,id,original)
            val visible=Expressions.resolve(c,original).layers
            if(visible.none{it.id==action.split(":").getOrNull(1) && WidgetInteraction.active(it,expanded)})return
            val updated=WidgetInteraction.applyTap(original,action)?:return
            if(page.index==0)store.bind(id,updated) else StackEngine.storeTap(c,id,original,updated)
            runCatching{GlassWidget.render(c,id)}.onFailure{StudioDiagnostics.record(c,"Interactive widget update failed",it)}
            return
        }
        if(action=="weather"){if(id in GlassWidget.ids(c))Weather.refreshOne(c,id,true) else Weather.refreshAll(c);return};if(id !in GlassWidget.ids(c))return
        val page=StackEngine.resolve(c,id,Store(c).widget(id)?:return)
        if(action=="noClock"){
            android.widget.Toast.makeText(c,"Install or enable a Clock app with timer support.",android.widget.Toast.LENGTH_SHORT).show()
            return
        }
        val design=SmartRules.effective(c,page.design)
        val mode=if(action.startsWith("mode:")){
            val expanded=StackEngine.expanded(c,id,design)
            Expressions.resolve(c,design).layers.singleOrNull{
                it.action in PlayerTools.modes && WidgetInteraction.active(it,expanded) &&
                    action=="mode:"+design.id+":"+it.id+":"+it.action
            }?.action?:return
        }else null
        val target=design.kit.player
        val controller=Music.controller(c,target)
        if(controller==null){
            android.widget.Toast.makeText(c,"Start music or check notification access in Widget health.",android.widget.Toast.LENGTH_SHORT).show()
            return
        }
        controller.let{ ctrl->runCatching{
            if(mode!=null){
                if(!PlayerTools.send(ctrl,mode))android.widget.Toast.makeText(c,"$mode is unavailable in this player session.",android.widget.Toast.LENGTH_SHORT).show()
            }else when(action){
            "seekBack","seekForward"->{
                val duration=ctrl.metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION)?:0L
                val state=ctrl.playbackState
                if(duration>0 && state!=null && (state.actions and PlaybackState.ACTION_SEEK_TO)!=0L){
                    ctrl.transportControls.seekTo(WidgetInteraction.seek(Music.position(ctrl,duration),duration,action=="seekForward"))
                }else android.widget.Toast.makeText(c,"This player does not support seeking.",android.widget.Toast.LENGTH_SHORT).show()
            }
            "previous","next"->{
                val kind=if(action=="previous")"Previous" else "Next"
                if(!PlaybackStyle.supports(kind,ctrl.playbackState?.actions?:0L))
                    android.widget.Toast.makeText(c,"$kind is unavailable in this player session.",android.widget.Toast.LENGTH_SHORT).show()
                else if(action=="previous")ctrl.transportControls.skipToPrevious() else ctrl.transportControls.skipToNext()
            }
            "toggle"->if(ctrl.playbackState?.state==PlaybackState.STATE_PLAYING)ctrl.transportControls.pause() else ctrl.transportControls.play();else->Unit}}.onFailure{StudioDiagnostics.record(c,"Playback command failed",it)}};if(id>=0)runCatching{GlassWidget.render(c,id)}.onFailure{StudioDiagnostics.record(c,"Media action render failed",it)} }
    companion object{fun pending(c:Context,id:Int,action:String):PendingIntent {val i=Intent(c,WidgetActions::class.java).putExtra("action",action).putExtra("id",id).setData(android.net.Uri.parse("monoglass://widget/$id/$action"));return PendingIntent.getBroadcast(c,0,i,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)}}
}
object Music {
    /** Whether Android lets MonoGlass see what is playing. */
    fun allowed(c:Context)=android.provider.Settings.Secure.getString(c.contentResolver,"enabled_notification_listeners")
        .orEmpty().split(':').any{ComponentName.unflattenFromString(it)==ComponentName(c,MusicListener::class.java)}
    fun art(ctrl:MediaController?):android.graphics.Bitmap? { val m=ctrl?.metadata?:return null;val b=m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)?:m.getBitmap(MediaMetadata.METADATA_KEY_ART)?:m.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)?:return null;return WidgetImages.art(b) }
    fun position(ctrl:MediaController?,duration:Long)=positionAt(ctrl?.playbackState,duration)
    fun positionAt(state:PlaybackState?,duration:Long):Long { if(state==null)return 0;val elapsed=if(state.state==PlaybackState.STATE_PLAYING&&state.lastPositionUpdateTime>0)(android.os.SystemClock.elapsedRealtime()-state.lastPositionUpdateTime).coerceAtLeast(0) else 0L;return (state.position+(elapsed*state.playbackSpeed).toLong()).coerceIn(0L,duration.coerceAtLeast(0L)) }
    fun format(ms:Long):String {val sec=ms/1000;return java.lang.String.format(java.util.Locale.ROOT,"%d:%02d",sec/60,sec%60)}
    fun manager(c:Context)=requireNotNull(c.getSystemService(MediaSessionManager::class.java)); fun sessions(c:Context):List<MediaController> = runCatching{manager(c).getActiveSessions(ComponentName(c,MusicListener::class.java))}.getOrDefault(emptyList());fun controller(c:Context,player:String="Auto"):MediaController? {
        val list=sessions(c)
        val target=when(player){
            "Plexamp"->"tv.plex.labs.plexamp"
            "Spotify"->"com.spotify.music"
            else->null
        }
        if(target!=null)return list.firstOrNull{it.packageName==target && it.playbackState?.state==PlaybackState.STATE_PLAYING}
            ?:list.firstOrNull{it.packageName==target}
        val favorite=c.getSharedPreferences("player",0).getString("package","")
        return list.firstOrNull{it.packageName==favorite && it.playbackState?.state==PlaybackState.STATE_PLAYING}?:list.firstOrNull{it.playbackState?.state==PlaybackState.STATE_PLAYING}?:list.firstOrNull{it.packageName==favorite}?:list.firstOrNull()}}
class MusicListener: NotificationListenerService(){
    private var controllers=emptyList<MediaController>();private val handler=android.os.Handler(android.os.Looper.getMainLooper())
    private var queued=false
    private val mediaRender=Runnable{
        queued=false
        val store=Store(this)
        GlassWidget.ids(this).forEach{id->
            val root=store.widget(id)?:return@forEach
            runCatching{
                val page=StackEngine.resolve(this,id,root).design
                val visible=if(page.smart.mode in SmartRule.switches)SmartRules.effective(this,page) else page
                if(page.smart.mode=="Playing music" || visible.hasCapsule() || WidgetHealth.onMediaChange(root,visible))GlassWidget.render(this,id)
            }.onFailure{StudioDiagnostics.record(this,"Music update failed",it)}
        }
    }
    private fun queueMediaRender(){if(!queued)queued=handler.postDelayed(mediaRender,250);handler.removeCallbacks(tick);handler.postDelayed(tick,if(savingPower(this))60000L else 15000L)}
    private val callback=object:MediaController.Callback(){override fun onMetadataChanged(metadata:MediaMetadata?){queueMediaRender()};override fun onPlaybackStateChanged(state:PlaybackState?){queueMediaRender()}}
    private val listener=MediaSessionManager.OnActiveSessionsChangedListener{connect()}
    private val tick=object:Runnable{
        override fun run(){
            val c=this@MusicListener
            val power=getSystemService(android.os.PowerManager::class.java)
            if(power?.isInteractive==true && !power.isPowerSaveMode){
                val store=Store(c)
                val playing=mutableMapOf<String,Boolean>()
                var concealedProgress=false
                GlassWidget.ids(c).forEach{id->
                    val root=store.widget(id)?:return@forEach
                    runCatching{
                        val design=StackEngine.resolve(c,id,root).design
                        val p=if(design.smart.mode in SmartRule.switches)SmartRules.effective(c,design) else design
                        val expanded=p.type=="Custom" && StackEngine.expanded(c,id,p)
                        if(!WidgetHealth.needsProgress(p,expanded)){
                            if(WidgetHealth.needsProgress(p))concealedProgress=true
                            return@runCatching
                        }
                        if(playing.getOrPut(p.kit.player){
                            Music.controller(c,p.kit.player)?.playbackState?.state==PlaybackState.STATE_PLAYING
                        })GlassWidget.render(c,id)
                    }.onFailure{StudioDiagnostics.record(c,"Progress update failed",it)}
                }
                if ((playing.isEmpty() && !concealedProgress) || controllers.none { it.playbackState?.state == PlaybackState.STATE_PLAYING }) return
                if (playing.values.none { it }) { handler.postDelayed(this,60000); return }
            }else{
                if(controllers.any{it.playbackState?.state==PlaybackState.STATE_PLAYING})handler.postDelayed(this,60000)
                return
            }
            handler.postDelayed(this,if(savingPower(this@MusicListener))60000L else 15000L)
        }
    }
    private fun connect(){controllers.forEach{it.unregisterCallback(callback)};controllers=Music.sessions(this);controllers.forEach{it.registerCallback(callback,handler)};queueMediaRender()}
    override fun onListenerConnected(){runCatching{Music.manager(this).addOnActiveSessionsChangedListener(listener,ComponentName(this,MusicListener::class.java),handler)};connect();handler.removeCallbacks(tick);handler.postDelayed(tick,if(savingPower(this))60000L else 15000L)}
    override fun onListenerDisconnected(){queued=false;handler.removeCallbacks(tick);handler.removeCallbacks(mediaRender);runCatching{Music.manager(this).removeOnActiveSessionsChangedListener(listener)};controllers.forEach{it.unregisterCallback(callback)};controllers=emptyList()}
}

// The cache only holds immutable render outputs. RemoteViews may still own an evicted bitmap.
internal object WidgetImages {
    private val panels=object:android.util.LruCache<List<Any>,android.graphics.Bitmap>(3*1024*1024){
        override fun sizeOf(key:List<Any>,value:android.graphics.Bitmap)=value.allocationByteCount
    }
    fun background(w:Int,h:Int,d:Float,p:Preset):android.graphics.Bitmap {
        val key=listOf<Any>(w,h,d,p.glassStyle,p.opacity,p.radius,p.border,p.borderWidth,p.color,
            p.gradientStart,p.gradientEnd,p.gradientAngle,p.finish,p.highlight,p.frost,p.innerShade,p.edgeGlow,p.glowColor)
        return panels.get(key) ?: GlassArt.background(w,h,d,p).also{panels.put(key,it)}
    }
    @Synchronized fun clearCache(){
        panels.evictAll()
        covers.clear()
    }
    private class Cover(b:android.graphics.Bitmap,val image:android.graphics.Bitmap){
        val source=java.lang.ref.WeakReference(b)
        val generation=b.generationId
    }
    private val covers=java.util.ArrayDeque<Cover>()
    @Synchronized fun art(b:android.graphics.Bitmap):android.graphics.Bitmap {
        val found=covers.firstOrNull{it.source.get()===b && it.generation==b.generationId && !it.image.isRecycled}
        if(found!=null){
            covers.remove(found)
            covers.addFirst(found)
            return found.image
        }
        val scale=minOf(1f,144f/maxOf(b.width,b.height))
        val image=android.graphics.Bitmap.createScaledBitmap(b,(b.width*scale).toInt().coerceIn(1,144),(b.height*scale).toInt().coerceIn(1,144),true)
        if(covers.size>=4)covers.removeLast()
        covers.addFirst(Cover(b,image))
        return image
    }
}

internal object WidgetInteraction {
    fun seek(position:Long,duration:Long,forward:Boolean)=
        (position+(if(forward)10000L else -10000L)).coerceIn(0L,duration.coerceAtLeast(0L))

    fun active(layer:CanvasLayer,expanded:Boolean)=!layer.hidden &&
        (layer.showWhen=="Always" || layer.showWhen==(if(expanded)"Expanded" else "Collapsed"))
    fun applyTap(p:Preset,action:String):Preset? {
        val parts=action.split(":")
        val id=parts.getOrNull(1)?:return null
        val layer=p.layers.singleOrNull{it.id==id}?.today()?:return null
        if(p.type!="Custom" || layer.hidden || layer.rotation!=0)return null
        val next=when(parts.first()){
            "switch"->{
                if(parts.size!=2 || layer.kind!="Switch")return null
                if(layer.value=="On")"Off" else "On"
            }
            "task"->{
                if(parts.size !in 3..4 || layer.kind!="Checklist")return null
                val index=parts[2].toIntOrNull()?:return null
                val row=UtilityElements.tasks(layer.value).getOrNull(index)?:return null
                if(parts.size==4 && parts[3].toIntOrNull()!=UtilityElements.taskLabel(row).hashCode())return null
                UtilityElements.toggle(layer.value,index)
            }
            else->return null
        }
        return p.copy(layers=p.layers.map{if(it.id==id)layer.copy(value=next) else it})
    }
}

internal object FoldOptions {
    fun sizes(raw:List<android.util.SizeF>,threshold:Int):List<android.util.SizeF>{
        val all=raw.filter{it.width.isFinite()&&it.height.isFinite()&&it.width in 36f..1200f&&it.height in 24f..1200f}
            .distinctBy{it.width.toInt() to it.height.toInt()}.sortedBy{it.width}
        if(all.size<=4)return all
        // On grids with one width, keep the shortest and tallest variants for both orientations.
        if (all.first().width==all.last().width) {
            val sorted=all.sortedBy { it.height }
            return listOf(sorted.first(),sorted[sorted.size/3],sorted[2*sorted.size/3],sorted.last())
        }
        val choices=listOfNotNull(all.first(),all.last(),all.lastOrNull{it.width<threshold},
            all.firstOrNull{it.width>=threshold},all.minByOrNull{it.height},all.maxByOrNull{it.height})
        return (choices+all).distinct().take(4)
    }
}
