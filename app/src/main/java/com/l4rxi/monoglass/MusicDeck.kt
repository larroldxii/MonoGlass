package com.l4rxi.monoglass

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.*

internal object MusicDeck {
    private val originals=listOf("Afterglow","Turntable","Midnight radio").mapIndexed{index,name->
        StudioLibrary.Design(name,listOf("Soft album backdrop and fading glass","Spinning record in preview","Minimal player with a waveform")[index],"Hi-Fi",false){
            val disc=index==1
            fun layer(kind:String,compact:LayerBox,wide:LayerBox,size:Int=16)=CanvasLayer.create(kind)
                .copy(x=compact.x,y=compact.y,width=compact.width,height=compact.height,wideBox=wide,size=size)
            val art=layer("Album art",LayerBox(.27f,.04f,.46f,.46f),LayerBox(.035f,.10f,.36f,.8f))
                .copy(spin=disc,mask=if(disc)"Circle" else "Rounded",radius=18)
            val items=buildList{
                if(index!=2)add(CanvasLayer.create("Album art").copy(x=0f,y=0f,width=1f,height=1f,blur=13,opacity=34,radius=24))
                add(art)
                if(disc)add(layer("Shape",LayerBox(.47f,.24f,.06f,.06f),LayerBox(.185f,.435f,.06f,.13f)).copy(shapeStyle="Circle",color="#121214"))
                add(layer("Track title",LayerBox(.06f,.51f,.88f,.095f),LayerBox(.43f,.09f,.53f,.17f),19).copy(weight=700))
                add(layer("Artist",LayerBox(.06f,.61f,.88f,.07f),LayerBox(.43f,.265f,.53f,.13f),13).copy(opacity=80))
                add(layer(if(index==2)"Music bars" else "Progress",LayerBox(.08f,.69f,.63f,.075f),LayerBox(.45f,.42f,.34f,.11f)).copy(stroke=4,progressStyle="Dot"))
                add(layer("Text",LayerBox(.72f,.69f,.23f,.075f),LayerBox(.80f,.42f,.17f,.11f),12).copy(value="{remaining}",font="Mono"))
                listOf("Previous","Play / pause","Next").forEachIndexed{i,k->
                    add(layer(k,LayerBox(.08f+i*.28f,.78f,.28f,.19f),LayerBox(.42f+i*.18f,.58f,.18f,.34f),22))
                }
            }
            Preset(type="Custom",name=name,folder="Hi-Fi",opacity=94,radius=24,smart=SmartRule(mode="Album artwork"),layers=items,wideAt=360)
        }
    }
    val designs=originals+listOf("Plexamp","Spotify").mapIndexed{index,player->
        val name=if(index==0)"Plexamp · Vinyl" else "Spotify · Horizon"
        StudioLibrary.Design(name,"Black glass and transport controls for "+player,"Hi-Fi",false){
            val base=originals[1-index].create()
            val tone=if(index==0)"#FFCA74" else "#74EDA8"
            val layers=base.layers.filterNot{it.kind=="Album art" && it.blur>0}.map{l->
                when(l.kind){
                    "Track title","Artist"->l.copy(align=if(index==1)"Left" else "Center")
                    "Progress"->l.copy(progressStyle=if(index==0)"Dot" else "Segments",stroke=5,color=tone)
                    "Play / pause"->l.copy(color=tone)
                    "Album art"->if(index==0)l else l.copy(radius=12,outline=1,outlineColor=tone)
                    else->l
                }
            }
            base.copy(name=name,kit=Kit(player=player),layers=layers,glassStyle="Gradient",
                gradientStart=if(index==0)"#51321F" else "#103A2D",gradientEnd="#090A10",
                gradientAngle=125,highlight=28,innerShade=38,edgeGlow=35,glowColor=tone)
        }
    }
}

@Composable private fun FinishComparison(p:Preset,wide:Boolean,samples:Boolean,selected:String,pick:(String)->Unit){
    val c=LocalContext.current
    Row(Modifier.fillMaxWidth(),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){
        Text("Compare finishes",Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)
        TextButton(onClick={pick("")},enabled=selected.isNotEmpty()){Text("Original")}
    }
    listOf("Crystal","Frost","Smoke","Pure OLED").chunked(2).forEach{pair->
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            pair.forEach{name->
                val frame=remember(p,wide,samples,name){
                    val view=StudioParts.forWidth(QuickStyles.apply(p,name),if(wide)440 else 280)
                    CanvasArt.render(c,view,320,if(wide)146 else 320,if(wide)320f/440 else 320f/280,sample=samples).asImageBitmap()
                }
                OutlinedCard(onClick={pick(name)},modifier=Modifier.weight(1f).testTag("compare_finish_"+name),
                    border=BorderStroke(1.dp,if(selected==name)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)){
                    PreviewScene(Modifier.fillMaxWidth().height(if(wide)88.dp else 126.dp)){
                        Image(frame,null,Modifier.fillMaxSize().padding(6.dp))
                    }
                    Text(if(selected==name)"✓ "+name else name,Modifier.padding(8.dp))
                }
            }
        }
    }
}

/** The original layout and its alternatives, drawn at the shape being previewed. */
@Composable private fun VariationPicker(cards:List<StudioLibrary.Design>,chosen:Int,wide:Boolean,pick:(Int)->Unit){
    val c=LocalContext.current
    val appearance=LocalAppearance.current
    Text("Variations",style=MaterialTheme.typography.titleMedium)
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).testTag("variation_row"),horizontalArrangement=Arrangement.spacedBy(8.dp)){
        cards.forEachIndexed{i,card->
            val name=if(i==0)"Original" else card.title.substringAfterLast(" · ")
            val image=remember(card.title,wide,appearance.style,appearance.contrast){
                val view=StudioParts.forSize(appearance.template(card.build()),if(wide)350 else 220,if(wide)160 else 220)
                CanvasArt.render(c,view,if(wide)350 else 220,if(wide)160 else 220,1f,sample=true).asImageBitmap()
            }
            OutlinedCard(onClick={pick(i)},modifier=Modifier.width(if(wide)190.dp else 124.dp).testTag("variation_pick_"+i)
                    .semantics{selected=i==chosen},
                border=BorderStroke(1.dp,if(i==chosen)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)){
                PreviewScene(Modifier.fillMaxWidth().height(if(wide)88.dp else 118.dp)){
                    Image(image,null,Modifier.fillMaxSize().padding(6.dp),contentScale=ContentScale.Fit)
                }
                Text(if(i==chosen)"✓ "+name else name,Modifier.padding(8.dp),maxLines=1)
            }
        }
    }
}

@Composable internal fun TemplatePage(design:StudioLibrary.Design,close:()->Unit,startWide:Boolean,live:Boolean=false,edit:(Preset,String)->Unit){
    val c=LocalContext.current
    val appearance=LocalAppearance.current
    val variations=remember(design.title){listOf(design)+Variations.of(design.title)}
    var chosen by rememberSaveable(design.title){mutableIntStateOf(0)}
    val card=variations.getOrElse(chosen){design}
    val base=remember(card.title,appearance.style,appearance.contrast){appearance.template(card.build())}
    var styleKey by rememberSaveable(design.title){mutableStateOf(GalleryLook.original.joinToString(","))}
    val style=GalleryLook.decode(styleKey)?:GalleryLook.original
    var finish by rememberSaveable(design.title){mutableStateOf("")}
    var tone by rememberSaveable(design.title){mutableStateOf("")}
    var family by rememberSaveable(design.title){mutableStateOf("")}
    var spacing by rememberSaveable(design.title){mutableStateOf("")}
    val styled=remember(base,styleKey,tone,family,spacing){
        adjustedPreview(GalleryLook.apply(base,style),tone,family,spacing)
    }
    val p=remember(styled,finish){QuickStyles.apply(styled,finish)}
    var wide by rememberSaveable(design.title){mutableStateOf(if(base.wideAt>0)startWide else design.wide)}
    val size=if(wide)"Wide" else "Large"
    var samples by remember(design.title){mutableStateOf(!live)}
    var preview by rememberSaveable(design.title){mutableStateOf(false)}
    if(preview)InteractivePreview(p,size,wide,0){preview=false}
    val active=foregroundPreview()
    val spin=p.layers.any{it.spin}
    val playback=rememberPlayback(p,active && !preview && !samples)
    val motion=motionAllowed() && if(samples)p.motionLayers() else p.animatedNow(playback)
    var ms by remember{mutableLongStateOf(0L)}
    LaunchedEffect(motion,active,preview){if(motion&&active&&!preview)while(true){ms=android.os.SystemClock.elapsedRealtime();kotlinx.coroutines.delay(125)}}
    Dialog(onDismissRequest=close,properties=DialogProperties(usePlatformDefaultWidth=false)){
        Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background){
            Column(Modifier.fillMaxSize().systemBarsPadding().padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
                AdaptiveEditorBody(Modifier.weight(1f).fillMaxWidth(),preview={
                    Text(design.category.uppercase(),color=MaterialTheme.colorScheme.primary,letterSpacing=2.sp)
                    Text(design.title,style=MaterialTheme.typography.headlineLarge,modifier=Modifier.testTag("template_detail"))
                    Text(card.description)
                    Text("Suggested size · "+InstalledWidgets.recommendation(p),style=MaterialTheme.typography.bodySmall)
                    Options(listOf("Square","Wide"),if(wide)"Wide" else "Square"){wide=it=="Wide"}
                    FilterChip(samples,{samples=!samples},{Text(if(samples)"Sample content" else "Device content")})
                    val projected=remember(p,wide,samples,playback){
                        StudioParts.forSize(if(samples)p else SmartRules.effective(c,p),if(wide)440 else 280,if(wide)200 else 280)
                    }
                    val image=remember(projected,ms,samples,playback){
                        CanvasArt.render(c,projected,640,if(wide)292 else 640,if(wide)1.45f else 2.25f,animationMs=if(motion)ms else 0L,sample=samples,playback=if(samples)null else playback)
                    }
                    PreviewScene(Modifier.fillMaxWidth()){
                        Image(image.asImageBitmap(),design.title,Modifier.fillMaxWidth().heightIn(max=520.dp).padding(10.dp),contentScale=ContentScale.Fit)
                    }
                    if(variations.size>1)VariationPicker(variations,chosen,wide){chosen=it;finish="";styleKey=GalleryLook.original.joinToString(",")}
                },controls={
                    PreviewAdjustments(base,tone,family,spacing){t,f,s->tone=t;family=f;spacing=s}
                    FinishComparison(styled,wide,samples,finish){finish=it}
                    OutlinedButton(onClick={preview=true},modifier=Modifier.fillMaxWidth().testTag("try_template")){Text("Try on wallpaper")}
                    OutlinedButton(onClick={edit(p.copy(id=java.util.UUID.randomUUID().toString(),name=(p.name.take(32)+" copy")),size)},
                        modifier=Modifier.fillMaxWidth().testTag("custom_copy")){Text("Duplicate and customize")}
                    LookPanel(design,style){finish="";styleKey=it.joinToString(",")}
                    LockPreview(p)
                    Text(p.layers.map{it.kind}.distinct().joinToString("  ·  "))
                    if(p.wideAt>0)Text("Changes layout at "+p.wideAt+" dp of widget width.")
                    if(WidgetHealth.media(p))Text("Allow notification access for music and start playback.")
                    if(Weather.locations(p).isNotEmpty())Text("Search for your city in Content before placing.")
                    if(p.kit.player!="Auto")Text("Start "+p.kit.player+" to connect this widget. Change the player under Advanced → Background.")
                    if(p.layers.any{it.kind=="HA control"})Text("Select a tile and browse rooms and devices to connect it.")
                    if(spin)Text("Record animation plays in the preview. The launcher shows still artwork.")
                })
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    OutlinedButton(onClick=close){Text("Back")}
                    Button(onClick={edit(p,size)},modifier=Modifier.weight(1f)){Text("Use design")}
                }
            }
        }
    }
}

@Composable internal fun TemplatePair(cards:List<StudioLibrary.Design>,startWide:Boolean,close:()->Unit,use:(StudioLibrary.Design,Boolean)->Unit){
    val c=LocalContext.current
    var wide by rememberSaveable{mutableStateOf(startWide)}
    Dialog(onDismissRequest=close,properties=DialogProperties(usePlatformDefaultWidth=false)){
        Surface(Modifier.fillMaxSize().testTag("gallery_pair")){
            Column(Modifier.systemBarsPadding().padding(14.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(16.dp)){
                Text("Compare designs · Sample content",style=MaterialTheme.typography.headlineSmall)
                Options(listOf("Cover","Unfolded"),if(wide)"Unfolded" else "Cover"){wide=it=="Unfolded"}
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)){
                    cards.forEach{card->
                        val base=remember(card.title){card.build()}
                        val bitmap=remember(base,wide){
                            val projected=StudioParts.forWidth(base,if(wide)440 else 280)
                            CanvasArt.render(c,projected,560,if(wide)256 else 560,if(wide)1.27f else 2f,sample=true)
                        }
                        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(10.dp)){
                            Image(bitmap.asImageBitmap(),card.title,Modifier.fillMaxWidth().aspectRatio(if(wide)2.1875f else 1f))
                            Text(card.title,style=MaterialTheme.typography.titleMedium)
                            Button(onClick={use(card,wide)},modifier=Modifier.fillMaxWidth()){Text("Edit copy")}
                            Text(card.description,style=MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                OutlinedButton(onClick=close,modifier=Modifier.fillMaxWidth()){Text("Choose another")}
            }
        }
    }
}
