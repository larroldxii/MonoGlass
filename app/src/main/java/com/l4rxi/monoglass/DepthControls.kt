package com.l4rxi.monoglass

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Alignment

@Composable internal fun DepthControls(p:Preset,original:Preset,change:(Preset)->Unit){
    val live by rememberUpdatedState(p)
    val edit by rememberUpdatedState(change)
    val f=p.finish
    FilterChip(f.adaptiveCorners,{
        edit(live.copy(finish=live.finish.copy(adaptiveCorners=!live.finish.adaptiveCorners)))
    },{Text("Adaptive corners")},Modifier.testTag("depth_corners"))
    if(f.adaptiveCorners)Text("Corners follow the widget’s proportions. Turn this off to use your previous radius.",style=MaterialTheme.typography.bodySmall)
    if(p.glassStyle!="Clear")QuickSlider("Glass intensity (%)",f.intensity,0..100){
        edit(live.copy(finish=live.finish.copy(intensity=it)))
    }else Text("The background is transparent. Choose a finish to enable intensity.")
    DepthStyles.names.chunked(2).forEach{pair->
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            pair.forEach{name->
                val chip=remember(name,p.radius,f.adaptiveCorners,f.corners,f.pill){
                    val sample=DepthStyles.apply(p.copy(finish=f.copy(depth="")),name)
                    WidgetImages.background(256,104,1f,sample).asImageBitmap()
                }
                OutlinedCard(onClick={edit(DepthStyles.apply(live,name))},
                    modifier=Modifier.weight(1f).testTag("depth_"+name)){
                    PreviewScene(Modifier.fillMaxWidth().height(70.dp)){
                        Image(chip,null,Modifier.fillMaxSize().padding(6.dp))
                    }
                    Text(if(f.depth==name)"✓ "+name else name,
                        Modifier.align(Alignment.CenterHorizontally).padding(6.dp),style=MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
    TextButton({edit(QuickStyles.resetSurface(live,original))}){Text("Restore original finish")}
    Text("Highlights and grain simulate glass. Full-bleed artwork can cover the surface. Smart rules may change it on refresh.",style=MaterialTheme.typography.bodySmall)
}
