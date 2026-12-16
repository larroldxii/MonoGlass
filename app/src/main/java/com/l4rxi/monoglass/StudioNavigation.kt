package com.l4rxi.monoglass

import androidx.compose.foundation.Image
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// One navigation strip shared by the gallery, all editor modes and Settings.
// It is measured outside the scrollable page, with insets handled by the parent.
@Composable fun StudioNavigation(selected:String,onNavigate:(String)->Unit){
    val width=LocalConfiguration.current.screenWidthDp
    Surface(color=MaterialTheme.colorScheme.surface,tonalElevation=2.dp,modifier=Modifier.fillMaxWidth().testTag("studio_navigation")){
        Column{
            HorizontalDivider(color=MaterialTheme.colorScheme.outlineVariant)
            Row(Modifier.fillMaxWidth().padding(horizontal=if(width>=1000)120.dp else if(width>=600)44.dp else 0.dp).height(62.dp).selectableGroup(),horizontalArrangement=Arrangement.SpaceEvenly){
                listOf(Triple("Gallery","Explore","Search"),Triple("Library","Widgets","Folder"),Triple("Create","Create","Plus"),Triple("Settings","Settings","Settings")).forEach{(page,label,glyph)->
                    val active=selected==page
                    val color=if(active)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    Column(Modifier.weight(1f).fillMaxHeight().testTag("nav_"+page).selectable(selected=active,onClick={onNavigate(page)},role=Role.Tab).padding(vertical=5.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
                        Surface(shape=RoundedCornerShape(16.dp),color=if(active)MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface){
                            Box(Modifier.width(50.dp).height(28.dp),contentAlignment=Alignment.Center){
                                val bitmap=remember(glyph){StudioIcons.bitmap(glyph)}
                                bitmap?.let{Image(it.asImageBitmap(),null,modifier=Modifier.size(20.dp),colorFilter=ColorFilter.tint(color))}
                            }
                        }
                        Text(label,color=color,fontSize=11.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}
