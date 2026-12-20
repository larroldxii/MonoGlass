package com.l4rxi.monoglass

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.Rating
import android.media.session.MediaController
import android.media.session.PlaybackState
import android.provider.AlarmClock

internal object PlayerTools {
    val modes=listOf("Shuffle","Repeat","Favorite")
    val timers=listOf(1,5,10,15,25,30,60).associateBy{"Timer · $it min"}
    private val names=mapOf(
        "Shuffle" to setOf("shuffle","toggleshuffle","shufflemode","toggleshufflemode","enableshuffle","disableshuffle"),
        "Repeat" to setOf("repeat","togglerepeat","repeatmode","cyclerepeat","cyclerepeatmode","togglerepeatmode","enablerepeat","disablerepeat"),
        "Favorite" to setOf("favorite","favourite","like","liketrack","likecurrenttrack","addtofavorites","addtofavourites","savetolibrary","savetoyourlibrary","heart")
    )
    fun matches(mode:String,id:String,label:String):Boolean{
        val keys=names[mode]?:return false
        fun key(s:String)=s.lowercase().filter{it.isLetterOrDigit()}
        val tail=key(id.substringAfterLast('.').substringAfterLast('/')).removePrefix("action")
        val title=key(label)
        if(mode=="Favorite" && listOf(tail,title).any{it.startsWith("remove") || it.startsWith("unlike") || it.startsWith("unfavorite") || it.startsWith("toggle") || it.startsWith("dislike")})return false
        return title in keys || tail in keys
    }
    private fun custom(ctrl:MediaController,mode:String)=ctrl.playbackState?.customActions?.firstOrNull{
        matches(mode,it.action,it.name.toString())
    }
    private fun heart(ctrl:MediaController)=ctrl.ratingType==Rating.RATING_HEART &&
        ((ctrl.playbackState?.actions?:0L) and PlaybackState.ACTION_SET_RATING)!=0L
    fun available(ctrl:MediaController?,mode:String)=ctrl!=null &&
        (custom(ctrl,mode)!=null || mode=="Favorite" && heart(ctrl))
    fun send(ctrl:MediaController,mode:String):Boolean{
        val command=custom(ctrl,mode)
        if(command!=null)ctrl.transportControls.sendCustomAction(command.action,null)
        else if(mode=="Favorite" && heart(ctrl))ctrl.transportControls.setRating(Rating.newHeartRating(true))
        else return false
        return true
    }
    private fun timer(minutes:Int)=Intent(AlarmClock.ACTION_SET_TIMER)
        .putExtra(AlarmClock.EXTRA_LENGTH,minutes*60)
        .putExtra(AlarmClock.EXTRA_MESSAGE,"MonoGlass")
        .putExtra(AlarmClock.EXTRA_SKIP_UI,false)
    fun hasClock(c:Context)=timer(1).resolveActivity(c.packageManager)!=null
    fun timerAction(c:Context,id:Int,l:CanvasLayer):PendingIntent {
        val intent=timer(timers.getValue(l.action))
        if(intent.resolveActivity(c.packageManager)==null)return WidgetActions.pending(c,id,"noClock")
        return PendingIntent.getActivity(c,"$id/${l.id}/${l.action}".hashCode(),intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
}
