package com.l4rxi.monoglass

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag

internal object LiveGallery {
    private fun live(index:Int,title:String,description:String)=StudioLibrary.Design(title,description,"Live",index!=3){
        val base=Lumen.designs[index].create()
        val home=base.kit.home.copy(live=true,stats=index==7,record=index==2)
        base.copy(name=title,folder="Live",kit=base.kit.copy(home=home),
            smart=if(index==0)SmartRule(mode="Daily light") else base.smart,
            layers=base.layers.map{l->when{
                index==2 && l.kind=="Album art"->l.copy(mask="Circle",spin=true,option="Vinyl")
                index==2 && l.kind=="Progress"->l.copy(kind="Music bars",label="Signal",option="Mirror",
                    y=.57f,height=.11f,wideBox=LayerBox(.47f,.445f,.49f,.11f))
                else->l
            }})
    }
    val designs=listOf(
        live(0,"Pulse clock","Light sweep with a finish that changes through the day"),
        live(1,"Moving skies","Set a location for animated local conditions"),
        live(2,"Signal player","Tap the record for artwork and waveform views"),
        live(3,"Charge loop","Light flows around the dial while charging"),
        live(7,"Shift dashboard","Tap a reading to cycle device statistics"))
}

@Composable internal fun LiveControls(p:Preset,change:(Preset)->Unit){
    if(!p.layers.any(LiveMotion::supports) || p.kit.home.sizes in listOf("Cover","Sleeve") && SizeForms.follows(p))return
    val h=p.kit.home
    FilterChip(h.live,{change(p.copy(kit=p.kit.copy(home=h.copy(live=!h.live))))},
        {Text("Home screen motion")},Modifier.testTag("live_motion"))
    if(h.live){
        Text("Short loops on compatible launchers. Motion pauses on refresh with Reduce motion, Battery Saver or low charge.",style=MaterialTheme.typography.bodySmall)
        if(p.layers.any{it.kind=="Music bars"})Text("Home bars follow play and pause. Live spectrum uses audio only in this editor.",style=MaterialTheme.typography.bodySmall)
    }
    if(p.smart.mode in listOf("Off","Daily light")){
        val auto=p.smart.mode=="Daily light"
        FilterChip(auto,{change(p.copy(smart=p.smart.copy(mode=if(auto)"Off" else "Daily light")))},
            {Text("Adaptive glass")},Modifier.testTag("adaptive_glass"))
        if(auto)Text("Frost at 6 am, matte at 9 am, rim lighting at 5 pm and OLED at 10 pm. Changes apply on refresh.",style=MaterialTheme.typography.bodySmall)
    }
}
