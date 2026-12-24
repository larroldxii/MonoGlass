package com.l4rxi.monoglass

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlin.math.floor
import kotlin.math.roundToInt

internal object FrameStyle {
    val densities=linkedMapOf("Compact" to 1,"Balanced" to 4,"Spacious" to 8)
    val corners=linkedMapOf("Sharp" to 0,"Soft" to 12,"Rounded" to 26,"Pill" to 40)
    fun spacing(p:Preset,update:(LayoutStyle)->LayoutStyle)=p.copy(
        layout=update(p.layout),wideLayout=p.wideLayout?.let(update))
    fun density(p:Preset,name:String):Preset {
        val gap=densities.getValue(name)
        return spacing(p){it.copy(horizontal=gap,vertical=gap,edge=false,readable=true)}
    }
    fun corner(p:Preset,name:String)=p.copy(radius=corners.getValue(name),
        finish=p.finish.copy(corners=emptyList(),adaptiveCorners=false,pill=name=="Pill"))

    // Only the resolved view sees negative margins. Bound the centered expansion by
    // the nearest visible edge so the same transform works for content and actions.
    fun resolveEdges(view:Preset):Preset{
        if(!view.layout.edge)return view
        val layers=view.layers.filterNot{it.hidden}
        fun inset(margin:Float):Int {
            val free=(margin-.012f).coerceIn(0f,.06f)
            return -floor(100f*free/(1f-2f*margin.coerceIn(0f,.06f))).toInt()
        }
        val x=layers.minOfOrNull{minOf(it.x,1f-it.x-it.width)}?:0f
        val y=layers.minOfOrNull{minOf(it.y,1f-it.y-it.height)}?:0f
        return view.copy(layout=view.layout.copy(horizontal=inset(x),vertical=inset(y)))
    }

    private val labels=setOf("Text","Battery","Weather","System info","Artist","Track title","Date","Clock","World clock","Network","Countdown")
    fun readable(view:Preset,width:Int,height:Int):Preset{
        if(!view.layout.readable || width<=0 || height<=0)return view
        val compact=maxOf((360-width)/160f,(200-height)/100f).coerceIn(0f,1f)
        if(compact==0f)return view
        return view.copy(layers=view.layers.map{l->
            if(l.hidden || l.kind !in labels || l.fontFile.isNotEmpty() || l.value.contains('{') || l.option in listOf("Arc","Circle","Matrix","Segments"))l
            else {
                val boost=if(l.size<18) .16f else .08f
                l.copy(size=(l.size*(1f+boost*compact)).roundToInt().coerceAtMost(maxOf(l.size,80)),
                    tracking=if(l.size<18)minOf(l.tracking,2) else l.tracking)
            }
        })
    }
}

@Composable internal fun FrameControls(p:Preset,change:(Preset)->Unit){
    val a=p.layout
    Text("Surface",style=MaterialTheme.typography.titleSmall)
    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
        listOf("Borderless" to "Invisible","Pure OLED" to "Pure OLED","Glass" to "Crystal").forEach{(label,style)->
            FilterChip(p.glassStyle==if(style=="Invisible")"Clear" else style,
                {change(QuickStyles.apply(p,style))},{Text(label)},Modifier.testTag("surface_"+label))
        }
    }
    Text("Density",style=MaterialTheme.typography.titleSmall)
    Options(FrameStyle.densities.keys.toList(),FrameStyle.densities.entries.firstOrNull{
        !a.edge && a.horizontal==it.value && a.vertical==it.value
    }?.key.orEmpty()){change(FrameStyle.density(p,it))}
    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
        FilterChip(a.edge,{change(FrameStyle.spacing(p){it.copy(edge=!a.edge)})},{Text("Edge to edge")},Modifier.testTag("edge_fit"))
        FilterChip(a.readable,{change(FrameStyle.spacing(p){it.copy(readable=!a.readable)})},{Text("Adaptive text")})
    }
    Text("Edge to edge uses spare margins. Adaptive text enlarges labels on small widgets.",style=MaterialTheme.typography.bodySmall)
    Text("Corners",style=MaterialTheme.typography.titleSmall)
    val selected=if(p.finish.pill)"Pill" else FrameStyle.corners.entries.firstOrNull{
        it.key!="Pill" && it.value==p.radius && p.finish.corners.isEmpty()
    }?.key.orEmpty()
    Options(FrameStyle.corners.keys.toList(),selected){change(FrameStyle.corner(p,it))}
    if(p.glassStyle=="Clear")Text("Corners are visible on filled surfaces. Photos and foreground shapes stay in place.",style=MaterialTheme.typography.bodySmall)
}
