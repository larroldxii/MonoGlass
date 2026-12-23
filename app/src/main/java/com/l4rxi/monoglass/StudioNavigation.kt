package com.l4rxi.monoglass

import androidx.compose.foundation.Image
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// One navigation strip shared by the gallery, all editor modes and Settings.
// It is measured outside the scrollable page, with insets handled by the parent.
@Composable fun StudioNavigation(selected:String,onNavigate:(String)->Unit){
    val reduced=LocalAppearance.current.reduced
    val feedback=androidx.compose.ui.platform.LocalHapticFeedback.current
    Surface(color=MaterialTheme.colorScheme.surface,shape=RoundedCornerShape(40.dp),border=androidx.compose.foundation.BorderStroke(1.dp,MaterialTheme.colorScheme.outlineVariant),modifier=Modifier.fillMaxWidth().padding(horizontal=14.dp,vertical=6.dp).testTag("studio_navigation")){
        Column{
            BoxWithConstraints(Modifier.fillMaxWidth()){
            val short=androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp<480
            val compact=short || maxWidth<420.dp
            val barHeight=if(short)48.dp else if(compact)64.dp else 68.dp
            val horizontalPadding=when{maxWidth>=1000.dp->120.dp;maxWidth>=600.dp->44.dp;else->0.dp}
            Row(Modifier.fillMaxWidth().padding(horizontal=horizontalPadding).heightIn(min=barHeight).selectableGroup(),horizontalArrangement=Arrangement.SpaceEvenly){
                listOf(Triple("Gallery","Gallery","Grid"),Triple("Library","Widgets","Folder"),Triple("Create","Create","Plus"),Triple("Settings","Settings","Settings")).forEach{(page,label,glyph)->
                    val active=selected==page
                    val ink=if(active)MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                    val color=if(reduced)ink else animateColorAsState(ink,label="Navigation ink").value
                    val surface=if(active)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
                    val fill=if(reduced)surface else animateColorAsState(surface,label="Navigation surface").value
                    val width=if(active)if(compact)48.dp else 62.dp else 36.dp
                    val size=if(reduced)width else animateDpAsState(width,label="Navigation width").value
                    Column(Modifier.weight(1f).heightIn(min=barHeight).testTag("nav_"+page).selectable(selected=active,onClick={
                        if (!active) feedback.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                        onNavigate(page)
                    },role=Role.Tab).padding(vertical=if(compact)2.dp else 6.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
                        // Keep the icon purely decorative: only the parent tab handles touch.
                        Box(Modifier.width(size).height(if(short)22.dp else 28.dp).background(fill,RoundedCornerShape(16.dp)),contentAlignment=Alignment.Center){
                            val bitmap=remember(glyph){StudioIcons.bitmap(glyph)}
                            bitmap?.let{Image(it.asImageBitmap(),null,modifier=Modifier.size(20.dp),colorFilter=ColorFilter.tint(color))}
                        }
                        Text(fontWeight=if(active)androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.Normal,text=if(page=="Gallery")"Gallery" else if(page=="Library")"Library" else label,color=if(active)MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,fontSize=11.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                    }
                }
            }
            }
        }
    }
}

@Composable internal fun StudioWelcome(done:()->Unit){
    AlertDialog(onDismissRequest=done,title={Text("Welcome to MonoGlass")},text={
        Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)){
            val sample=remember{PremiumGallery.edition.first().build()}
            val image=liveCanvasImage(sample,"Wide")
            Image(image.asImageBitmap(),null,Modifier.fillMaxWidth().height(104.dp))
            listOf("01   Choose a design" to "Start in Gallery or create a widget from scratch.",
                "02   Make it yours" to "Change the finish and content. Use Advanced to position layers.",
                "03   Place your widget" to "Tap Add to home screen and confirm. On a Fold, check both layouts first."
            ).forEach{(title,body)->
                Column{
                    Text(title,style=MaterialTheme.typography.titleSmall)
                    Text(body,style=MaterialTheme.typography.bodySmall)
                }
            }
        }
    },confirmButton={Button(done){Text("Get started")}})
}
