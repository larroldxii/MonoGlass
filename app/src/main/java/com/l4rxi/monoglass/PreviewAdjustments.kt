package com.l4rxi.monoglass

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

internal fun adjustedPreview(base:Preset,tone:String,font:String,spacing:String):Preset{
    val ink=if(tone in BlackStyle.ink)QuickStyles.color(base,tone) else base
    val spaced=if(spacing in FrameStyle.densities)FrameStyle.density(ink,spacing) else ink
    return if(font in LayoutStyle.families)
        FrameStyle.spacing(spaced){it.copy(heading=font,caption=font)}
    else spaced
}

@OptIn(ExperimentalLayoutApi::class)
@Composable private fun AdjustmentOptions(values:List<String>,selected:String,choose:(String)->Unit){
    FlowRow(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
        values.forEach{item->FilterChip(item==selected,{choose(item)},{Text(item)})}
    }
}

@Composable internal fun PreviewAdjustments(p:Preset,tone:String,font:String,spacing:String,set:(String,String,String)->Unit){
    var open by rememberSaveable(p.name){mutableStateOf(false)}
    OutlinedButton({open=!open},Modifier.fillMaxWidth().testTag("quick_adjust")){
        Text(if(open)"Hide quick edits" else "Quick edits")
    }
    if(!open)return
    val tones=listOf("Original","White","Pearl","Silver","Gray")
    Text("Text tone")
    AdjustmentOptions(tones,tones[BlackStyle.ink.indexOf(tone)+1]){
        set(BlackStyle.ink.getOrNull(tones.indexOf(it)-1).orEmpty(),font,spacing)
    }
    if(p.layers.any{it.kind in LayoutStyle.textKinds}){
        Text("Text font · native clocks and dates stay unchanged",style=MaterialTheme.typography.bodySmall)
        AdjustmentOptions(listOf("Original")+LayoutStyle.families,font.ifEmpty{"Original"}){
            set(tone,it.takeUnless{it=="Original"}.orEmpty(),spacing)
        }
    }
    Text("Spacing")
    AdjustmentOptions(listOf("Original")+FrameStyle.densities.keys,spacing.ifEmpty{"Original"}){
        set(tone,font,it.takeUnless{it=="Original"}.orEmpty())
    }
    TextButton({set("","","")}){Text("Reset quick edits")}
}
