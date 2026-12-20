package com.l4rxi.monoglass

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

@Composable internal fun ComponentShelf(source:Preset,selection:Set<String>,store:Store,close:()->Unit,insert:(Preset)->Unit){
    var name by rememberSaveable{mutableStateOf("")}
    var items by remember{mutableStateOf(store.presets().filter{it.type=="Custom"&&it.folder=="Components"&&it.layers.isNotEmpty()})}
    AlertDialog(onDismissRequest=close,title={Text("Components")},text={
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text("Save selected layers in Library → Components. Inserted copies can be edited independently.",fontSize=13.sp)
            if(selection.isEmpty())Text("Select layers using Multi to save a component.")
            else {
                OutlinedTextField(name,{name=it.take(70)},label={Text("Component name")},singleLine=true,modifier=Modifier.testTag("component_name"))
                Button(enabled=name.isNotBlank(),onClick={
                    val component=StudioParts.component(source,selection,name)
                    store.save(component);items=listOf(component)+items;name=""
                }){Text("Save selection")}
            }
            items.forEach{item->
                val fits=source.layers.size+item.layers.size<=24
                OutlinedButton(enabled=fits,onClick={insert(item)},modifier=Modifier.fillMaxWidth()){
                    Text(item.name+" · "+item.layers.size+if(fits)" layers" else " · exceeds 24 layers")
                }
            }
        }
    },confirmButton={TextButton(onClick=close){Text("Done")}})
}

@Composable internal fun InteractivePreview(source:Preset,sizeName:String,startWide:Boolean,tick:Int,close:()->Unit){
    val context=LocalContext.current
    var wide by rememberSaveable(source.id){mutableStateOf(startWide)}
    var simulate by rememberSaveable(source.id){mutableStateOf(true)}
    var draft by remember(source){mutableStateOf(source)}
    var hint by remember{mutableStateOf("Try checklist rows and switches. Other taps show their action.")}
    val effective=remember(draft,simulate,tick){if(simulate)SmartRules.effective(context,draft) else draft}
    var expanded by rememberSaveable(source.id){mutableStateOf(false)}
    val p=StudioParts.visible(if(wide && effective.wideAt>0)StudioParts.swap(effective)else effective,wide,expanded)
    val flash=remember{androidx.compose.animation.core.Animatable(0f)}
    var hit by remember{mutableStateOf<CanvasLayer?>(null)}
    var taps by remember{mutableIntStateOf(0)}
    LaunchedEffect(taps){
        if(taps>0){
            flash.snapTo(.26f)
            flash.animateTo(0f,androidx.compose.animation.core.tween(280))
        }
    }
    val ratio=when{
        source.wideAt>0 -> if(wide)2.2f else 1f
        sizeName=="Wide"->2.2f
        sizeName=="Custom"->p.canvasWidth.toFloat()/p.canvasHeight.coerceAtLeast(1)
        sizeName in listOf("Small","Large")->1f
        else->1.5f
    }.coerceIn(.25f,6f)
    Dialog(onDismissRequest=close,properties=DialogProperties(usePlatformDefaultWidth=false)){
        Surface(modifier=Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background){
            Column(Modifier.fillMaxSize().systemBarsPadding().padding(16.dp),horizontalAlignment=Alignment.CenterHorizontally){
                Row(Modifier.horizontalScroll(rememberScrollState()),verticalAlignment=Alignment.CenterVertically){
                    if(source.wideAt>0){
                        FilterChip(selected=!wide,onClick={wide=false},label={Text("Cover")})
                        FilterChip(selected=wide,onClick={wide=true},label={Text("Unfolded")})
                    }
                    if(source.smart.mode!="Off")FilterChip(selected=simulate,onClick={simulate=!simulate},label={Text("Smart appearance")})
                    TextButton(onClick={draft=source;expanded=false;hint="Preview reset"}){Text("Reset")}
                    Button(onClick=close){Text("Done")}
                }
                BoxWithConstraints(Modifier.fillMaxWidth().weight(1f),contentAlignment=Alignment.Center){
                    val w=minOf(maxWidth,maxHeight*ratio)
                    if(p.type=="Custom"){
                        val bitmap=remember(p,ratio,tick){
                            val px=minOf(840,(900*ratio).toInt())
                            CanvasArt.render(context,p,px,(px/ratio).toInt().coerceAtLeast(1),px/(if(ratio>1.8f)440f else 300f),animationMs=tick*125L)
                        }
                        Image(bitmap.asImageBitmap(),"Interactive preview",contentScale=ContentScale.FillBounds,
                            modifier=Modifier.size(w,w/ratio).testTag("interactive_preview").drawWithContent{
                                drawContent()
                                hit?.let{l->if(flash.value>0f)drawRoundRect(
                                    color=androidx.compose.ui.graphics.Color.White.copy(alpha=flash.value),
                                    topLeft=androidx.compose.ui.geometry.Offset(size.width*l.x,size.height*l.y),
                                    size=androidx.compose.ui.geometry.Size(size.width*l.width,size.height*l.height),
                                    cornerRadius=androidx.compose.ui.geometry.CornerRadius(10.dp.toPx()))}
                            }.pointerInput(p){
                            detectTapGestures { point->
                                val x=point.x/size.width
                                val y=point.y/size.height
                                val l=Expressions.resolve(context,p).layers.lastOrNull{!it.hidden && (it.action!="None"||it.kind in listOf("Checklist","Switch")) &&
                                    x in it.x..it.x+it.width && y in it.y..it.y+it.height}
                                hit=l;if(l!=null)taps++
                                if(l==null)hint="No action at this position"
                                else if(l.kind=="Switch"||l.kind=="Checklist"){
                                    val count=UtilityElements.tasks(l.value).size
                                    val index=(((y-l.y)/l.height)*count).toInt().coerceIn(0,(count-1).coerceAtLeast(0))
                                    val action=if(l.kind=="Switch")"switch:"+l.id else "task:"+l.id+":"+index
                                    val next=WidgetInteraction.applyTap(draft,action)
                                    if(next!=null){draft=next;hint="Preview only · "+l.kind+" updated"}else hint="No active row"
                                }else if(l.action=="Toggle details"){
                    expanded=!expanded
                    hint=if(expanded)"Expanded" else "Collapsed"
                }else hint="Tap action · "+l.action+when(l.action){
                                    "Open app"->" · "+l.app
                                    "Open settings"->" · "+l.option
                                    else->""
                                }
                            }
                        })
                    } else Preview(p,sizeName)
                }
                Text(hint,fontSize=13.sp)
                Text("Preview changes are discarded when closed.",fontSize=12.sp,color=MaterialTheme.colorScheme.secondary)
            }
        }
    }
}
