package com.l4rxi.monoglass

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch

@Composable internal fun FeaturedCollections(select:(String)->Unit){
    val c=LocalContext.current
    Text("Featured collections",style=MaterialTheme.typography.titleMedium)
    LazyRow(horizontalArrangement=Arrangement.spacedBy(12.dp)){
        items(PremiumGallery.collections,key={it}){group->
            val designs=remember(group){(PremiumGallery.designs + PremiumGallery.additions + PremiumGallery.studio + PremiumGallery.edition).filter{it.category==group}}
            val d=designs.first()
            val sample=remember(group){StudioParts.forWidth(d.build(),440)}
            val image=StudioThumbnails.preview(c,d.title+"|true",sample,true)
            Card(onClick={select(group)},modifier=Modifier.width(218.dp).testTag("featured_"+group),
                shape=RoundedCornerShape(20.dp)){
                Column(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xff303030),Color(0xff131313)))).padding(13.dp)){
                    Row(verticalAlignment=Alignment.CenterVertically){
                        Text(group,Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)
                        Text("06   ›",color=Color.LightGray,letterSpacing=1.sp)
                    }
                    Box(Modifier.fillMaxWidth().height(98.dp).padding(top=8.dp),contentAlignment=Alignment.Center){
                        if(image!=null)Image(image.asImageBitmap(),null,Modifier.fillMaxSize(),contentScale=ContentScale.Fit)
                    }
                }
            }
        }
    }
}

@Composable internal fun GalleryStage(d:StudioLibrary.Design,wide:Boolean,modifier:Modifier,details:()->Unit,edit:()->Unit){
    val item=remember(d.title){d.build()}
    val image=liveCanvasImage(item,if(wide)"Wide" else "Large")
    Surface(modifier.testTag("gallery_stage"),shape=RoundedCornerShape(24.dp)){
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
            Text(if(wide)"UNFOLDED" else "COVER",fontSize=11.sp,letterSpacing=2.sp,color=Color.LightGray)
            Text(d.title,style=MaterialTheme.typography.headlineSmall)
            Image(image.asImageBitmap(),d.title,Modifier.fillMaxWidth().aspectRatio(if(wide)2.2f else 1f)
                .background(Color(0xff303030),RoundedCornerShape(18.dp)).clickable(onClick=details).padding(12.dp),contentScale=ContentScale.Fit)
            Text(d.description,style=MaterialTheme.typography.bodyMedium)
            Button(edit,Modifier.fillMaxWidth()){Text("Edit design")}
            OutlinedButton(details,Modifier.fillMaxWidth()){Text("Full preview")}
        }
    }
}

internal object StudioBundle {
    fun build(group:String,stack:Boolean):List<Preset>{
        val cards=(PremiumGallery.designs + PremiumGallery.additions + PremiumGallery.studio + PremiumGallery.edition).filter{it.category==group}.map{it.build()}
        require(cards.size==6 && cards.all{StackEngine.allowed(it)})
        val folder=group+" · "+cards.first().id.take(6)
        val items=cards.map{it.copy(folder=folder)}
        if(!stack)return items
        val root=items.first()
        return listOf(root.copy(name=group+" stack",kit=root.kit.copy(pages=items.drop(1).map{it.id})))+items.drop(1)
    }
}

@Composable internal fun BundlePreview(group:String,wideStart:Boolean,close:()->Unit,save:(List<Preset>)->Unit){
    val cards=remember(group){StudioBundle.build(group,false)}
    val pager=rememberPagerState(pageCount={cards.size})
    val scope=rememberCoroutineScope()
    var wide by rememberSaveable(group){mutableStateOf(wideStart)}
    Dialog(onDismissRequest=close,properties=DialogProperties(usePlatformDefaultWidth=false)){
        Surface(Modifier.fillMaxSize().testTag("bundle_preview"),color=MaterialTheme.colorScheme.background){
            val short=androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp<480
            Column(Modifier.fillMaxSize().systemBarsPadding().padding(if(short)6.dp else 16.dp),verticalArrangement=Arrangement.spacedBy(if(short)0.dp else 8.dp)){
                Row(verticalAlignment=Alignment.CenterVertically){
                    Text(group,Modifier.weight(1f),style=MaterialTheme.typography.titleLarge)
                    if(short)TextButton(onClick={wide=!wide}){Text(if(wide)"Cover" else "Unfolded")}
                    TextButton(onClick=close){Text("Close")}
                }
                if(!short)Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    FilterChip(!wide,{wide=false},{Text("Cover")})
                    FilterChip(wide,{wide=true},{Text("Unfolded")})
                }
                HorizontalPager(state=pager,modifier=Modifier.weight(1f).fillMaxWidth().testTag("bundle_swipe")){i->
                    val b=liveCanvasImage(cards[i],if(wide)"Wide" else "Large")
                    Image(b.asImageBitmap(),cards[i].name,Modifier.fillMaxSize().background(Color(0xff252525),RoundedCornerShape(24.dp)).padding(14.dp),contentScale=ContentScale.Fit)
                }
                Row(verticalAlignment=Alignment.CenterVertically){
                    TextButton(onClick={scope.launch{pager.animateScrollToPage((pager.currentPage+cards.lastIndex)%cards.size)}}){Text("‹")}
                    Text(cards[pager.currentPage].name+" · "+(pager.currentPage+1)+" / 6",Modifier.weight(1f))
                    TextButton(onClick={scope.launch{pager.animateScrollToPage((pager.currentPage+1)%cards.size)}},modifier=Modifier.testTag("bundle_next")){Text("›")}
                }
                if(!short)Text("Swipe here to preview. On your home screen, tap the arrows to change pages.",style=MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    OutlinedButton(onClick={save(cards)},modifier=Modifier.weight(1f)){Text("Save set")}
                    Button(onClick={save(StudioBundle.build(group,true))},modifier=Modifier.weight(1f)){Text("Save stack")}
                }
            }
        }
    }
}