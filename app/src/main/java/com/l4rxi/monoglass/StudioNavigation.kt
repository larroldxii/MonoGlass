package com.l4rxi.monoglass

import androidx.compose.foundation.Image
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
    val feedback=androidx.compose.ui.platform.LocalHapticFeedback.current
    Surface(color=MaterialTheme.colorScheme.surface,tonalElevation=2.dp,modifier=Modifier.fillMaxWidth().testTag("studio_navigation")){
        Column{
            HorizontalDivider(color=MaterialTheme.colorScheme.outlineVariant)
            BoxWithConstraints(Modifier.fillMaxWidth()){
            val short=androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp<480
            val compact=short || maxWidth<420.dp
            val barHeight=if(short)48.dp else if(compact)56.dp else 64.dp
            val horizontalPadding=when{maxWidth>=1000.dp->120.dp;maxWidth>=600.dp->44.dp;else->0.dp}
            Row(Modifier.fillMaxWidth().padding(horizontal=horizontalPadding).heightIn(min=barHeight).selectableGroup(),horizontalArrangement=Arrangement.SpaceEvenly){
                listOf(Triple("Gallery","Explore","Search"),Triple("Library","Widgets","Folder"),Triple("Create","Create","Plus"),Triple("Settings","Settings","Settings")).forEach{(page,label,glyph)->
                    val active=selected==page
                    val color=if(active)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    Column(Modifier.weight(1f).heightIn(min=barHeight).testTag("nav_"+page).selectable(selected=active,onClick={
                        if (!active) feedback.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                        onNavigate(page)
                    },role=Role.Tab).padding(vertical=if(compact)2.dp else 6.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
                        // Keep the icon purely decorative: only the parent tab handles touch.
                        Box(Modifier.width(if(compact)42.dp else 56.dp).height(if(short)22.dp else 28.dp).background(if(active)MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,RoundedCornerShape(16.dp)),contentAlignment=Alignment.Center){
                            val bitmap=remember(glyph){StudioIcons.bitmap(glyph)}
                            bitmap?.let{Image(it.asImageBitmap(),null,modifier=Modifier.size(20.dp),colorFilter=ColorFilter.tint(color))}
                        }
                        Text(if(page=="Gallery")"Gallery" else if(page=="Library")"Library" else label,color=color,fontSize=11.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                    }
                }
            }
            }
        }
    }
}
