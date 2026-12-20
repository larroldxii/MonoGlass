package com.l4rxi.monoglass

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

internal object GalleryLook {
    // Keep the index ranges so favorites from older builds remain usable.
    val colors=List(30){i->"#"+(255-3*i).toString(16).uppercase().repeat(3)}
    val gradients=List(15){i->listOf("Soft","Medium","Deep")[i/5]+" "+listOf("right","down","diagonal","left","up")[i%5]}
    val finishes=listOf("Crystal","Obsidian","Frozen","Mercury","Prism","Smoke","Dew","Pearl","Onyx","Mist")
    fun glass(p:Preset,i:Int):Preset{
        val fade=listOf(34,95,72,90,68,82,44,67,99,54)[i]
        return p.copy(glassStyle="Glass",gradientStart=BlackStyle.black,gradientEnd=BlackStyle.black,
            opacity=fade,highlight=listOf(42,8,36,40,34,12,28,30,4,22)[i],
            frost=listOf(2,4,48,18,6,24,9,12,1,46)[i],edgeGlow=if(i==4)52 else 40-i*3,
            glowColor="#FFFFFF",innerShade=14+i*5,borderWidth=if(i==0)2 else 1,gradientAngle=115+i*23)
    }
    val original=listOf(0,-1,-1,-1,-1)
    val modes=listOf("Original","Black glass","Matte black","AMOLED")
    fun apply(base:Preset,s:List<Int>):Preset{
        var p=if(s[3]>=0)glass(base,s[3]) else base
        if(s[2]>=0){
            val i=s[2]
            p=p.copy(glassStyle="Gradient",gradientAngle=listOf(0,90,45,180,270)[i%5],
                finish=p.finish.copy(start=100,end=listOf(85,65,40)[i/5]))
        }
        p=when(s[0]){
            1->QuickStyles.apply(p,"Black glass")
            2->BlackSeries.finish(p,"Matte")
            3->BlackSeries.finish(p,"OLED")
            else->p
        }
        if(s[1]>=0)p=QuickStyles.color(p,colors[s[1]]).copy(glowColor=colors[s[1]])
        if(s[4]>=0)p=p.copy(opacity=s[4])
        return BlackStyle.display(p)
    }
    fun decode(key:String):List<Int>?{
        val a=key.split(",").mapNotNull{it.toIntOrNull()}
        return a.takeIf{it.size==5 && it[0] in modes.indices && it[1] in -1..colors.lastIndex &&
            it[2] in -1..gradients.lastIndex && it[3] in -1..finishes.lastIndex && it[4] in -1..100}
    }
}

@Composable internal fun LookPanel(design:StudioLibrary.Design,style:List<Int>,change:(List<Int>)->Unit){
    val c=LocalContext.current
    val prefs=remember{c.getSharedPreferences("gallery_looks",0)}
    var favorites by remember{mutableStateOf(prefs.getStringSet("styles",emptySet()).orEmpty().toSet())}
    val key=style.joinToString(",")
    var open by rememberSaveable{mutableStateOf(false)}
    var message by remember{mutableStateOf("")}
    fun set(index:Int,v:Int){
        val next=style.toMutableList()
        next[index]=v
        if(index in 2..3){next[0]=0;next[4]=-1}
        if(index==3 || index==0)next[2]=-1
        if(index==0)next[4]=-1
        change(next)
    }
    Row(Modifier.horizontalScroll(rememberScrollState())){
        FilledTonalButton(onClick={open=!open},modifier=Modifier.testTag("gallery_style")){Text(if(open)"Close styles" else "Style")}
        TextButton(onClick={change(listOf(0,(6..29).random(),(0..14).random(),(0..9).random(),(65..100).random()))}){Text("Randomize")}
        TextButton(onClick={change(GalleryLook.original)}){Text("Reset")}
    }
    if(!open)return
    Options(GalleryLook.modes,GalleryLook.modes[style[0]]){set(0,GalleryLook.modes.indexOf(it))}
    Text("Text brightness · "+(GalleryLook.colors.getOrNull(style[1])?:"Original"))
    val scroll=rememberScrollState()
    Column(Modifier.horizontalScroll(scroll)){
        GalleryLook.colors.chunked(10).forEachIndexed{r,row->
            Row{
                row.forEachIndexed{k,hex->
                    val idx=r*10+k
                    Box(Modifier.size(42.dp).clip(CircleShape).clickable(onClickLabel="Text brightness "+hex){set(1,if(style[1]==idx)-1 else idx)}
                        .padding(4.dp).border(if(style[1]==idx)3.dp else 1.dp,MaterialTheme.colorScheme.primary,CircleShape)
                        .padding(4.dp).background(Color(android.graphics.Color.parseColor(hex)),CircleShape))
                }
            }
        }
    }
    Text("Glass finish")
    Options(GalleryLook.finishes,GalleryLook.finishes.getOrNull(style[3]).orEmpty()){set(3,GalleryLook.finishes.indexOf(it))}
    Text("Black opacity fade")
    Options(GalleryLook.gradients,GalleryLook.gradients.getOrNull(style[2]).orEmpty()){set(2,GalleryLook.gradients.indexOf(it))}
    val opacity=remember(style,design.title){GalleryLook.apply(design.build(),style).opacity}
    Text("Opacity · "+opacity+"%")
    Slider(opacity.toFloat(),{set(4,it.toInt())},valueRange=0f..100f)
    OutlinedButton(onClick={
        favorites=if(key in favorites)favorites-key else favorites+key
        prefs.edit().putStringSet("styles",favorites).apply()
    }){Text(if(key in favorites)"Remove favorite style" else "Favorite style")}
    if(favorites.isNotEmpty())Row(Modifier.horizontalScroll(rememberScrollState())){
        favorites.sorted().forEachIndexed{i,v->GalleryLook.decode(v)?.let{saved->
            TextButton(onClick={change(saved)}){Text("★ "+(i+1)+" · "+(GalleryLook.gradients.getOrNull(saved[2])?:GalleryLook.modes[saved[0]]))}
        }}
    }
    val group=(DesignLibrary.designs+PremiumGallery.designs+BlackEdition.designs).filter{it.category==design.category}
    if(group.size==6 && design in group){
        OutlinedButton(onClick={
            val store=Store(c)
            val folder=design.category+" · "+System.currentTimeMillis().toString().takeLast(6)
            val look=style
            val target=GalleryLook.apply(design.build(),look)
            store.merge(group.map{
                val item=GalleryLook.apply(it.build(),look)
                QuickStyles.color(item,target.color).copy(folder=folder,glassStyle=target.glassStyle,opacity=target.opacity,
                    gradientStart=target.gradientStart,gradientEnd=target.gradientEnd,highlight=target.highlight,
                    gradientAngle=target.gradientAngle,finish=item.finish.copy(start=target.finish.start,end=target.finish.end),
                    innerShade=target.innerShade,frost=target.frost,edgeGlow=target.edgeGlow,glowColor=target.glowColor)
            })
            Vault.changed(c)
            message="Saved six designs in Library · "+folder
        }){Text("Save matching set · 6 designs")}
    }
    if(message.isNotBlank())Text(message)
}
