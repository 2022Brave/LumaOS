package com.lumaos.launcher.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.animation.core.spring
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.lumaos.launcher.core.*
import kotlin.math.roundToInt

@Composable fun V4HomeEditor(order:List<String>,scale:Float,onOrder:(List<String>)->Unit,onScale:(Float)->Unit,onDone:()->Unit){
    var draftOrder by remember(order){mutableStateOf(normalizeHomeOrder(order))}
    var draftScale by remember(scale){mutableFloatStateOf(scale)}
    val rowStep=with(LocalDensity.current){64.dp.toPx()}
    val canAnimate=interactionMotionAllowed()
    val labels=mapOf("Map" to "Navigation","Phone" to "Phone","Music" to "Music & audio","Cockpit" to "Drive","Vehicle" to "Vehicle","Apps" to "All apps")
    V4Backdrop(Modifier.fillMaxSize()){
        Column(Modifier.fillMaxSize().padding(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            LazyColumn(Modifier.weight(1f).fillMaxWidth().testTag("home-editor-list"),verticalArrangement=Arrangement.spacedBy(8.dp)){
                item{Text("Home layout",style=MaterialTheme.typography.headlineMedium);Text("Hold and drag a handle, or use the arrows. Changes apply to this theme and orientation when saved.")}
                itemsIndexed(draftOrder,key={_,page->page}){i,page->
                    Row(Modifier.fillMaxWidth().heightIn(min=56.dp)
                        .then(if(canAnimate)Modifier.animateItem(fadeInSpec=null,fadeOutSpec=null,placementSpec=spring(dampingRatio=.88f,stiffness=500f)) else Modifier),
                        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        Box(Modifier.size(48.dp).testTag("home-drag-$page").semantics{contentDescription="Hold to rearrange ${labels.getValue(page)}"}
                            .pointerInput(page,rowStep){
                                var delta=0f
                                detectDragGesturesAfterLongPress(onDragStart={delta=0f},onDragEnd={delta=0f},onDragCancel={delta=0f}){change,amount->
                                    change.consume()
                                    delta+=amount.y
                                    if(kotlin.math.abs(delta)>=rowStep*.65f){
                                        val from=draftOrder.indexOf(page)
                                        val direction=if(delta>0f)1 else -1
                                        if(from>=0&&from+direction in draftOrder.indices)draftOrder=moveHomeTile(draftOrder,from,direction)
                                        delta=0f
                                    }
                                }
                            },contentAlignment=Alignment.Center){
                            Text("≡",style=MaterialTheme.typography.headlineMedium)
                        }
                        Text(labels.getValue(page),Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)
                        FilledTonalButton(onClick={draftOrder=moveHomeTile(draftOrder,i,-1)},enabled=i>0,modifier=Modifier.heightIn(min=48.dp)){Text("↑")}
                        FilledTonalButton(onClick={draftOrder=moveHomeTile(draftOrder,i,1)},enabled=i<draftOrder.lastIndex,modifier=Modifier.heightIn(min=48.dp)){Text("↓")}
                    }
                }
                item{Text("Priority row size · ${(draftScale*100).roundToInt()}%");Slider(value=draftScale,onValueChange={draftScale=it},valueRange=.8f..1.25f,steps=8)}
            }
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
                TextButton(onClick={draftOrder=defaultHomeOrder;draftScale=1f},modifier=Modifier.heightIn(min=48.dp)){Text("Reset")}
                TextButton(onClick=onDone,modifier=Modifier.heightIn(min=48.dp)){Text("Cancel")}
                Button(onClick={onOrder(draftOrder);onScale(draftScale);onDone()},modifier=Modifier.heightIn(min=48.dp)){Text("Save layout")}
            }
        }
    }
}
