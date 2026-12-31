package com.lumaos.launcher.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
    val labels=mapOf("Map" to "Navigation","Phone" to "Phone","Music" to "Music & audio","Cockpit" to "Drive","Vehicle" to "Vehicle","Apps" to "All apps")
    V4Backdrop(Modifier.fillMaxSize()){
        Column(Modifier.fillMaxSize().padding(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text("Home layout",style=MaterialTheme.typography.headlineMedium)
            Text("Arrange shortcuts while parked. The first row is the priority row. Changes apply to this theme and orientation only when saved.")
            draftOrder.forEachIndexed{i,page->
                Row(Modifier.fillMaxWidth().heightIn(min=56.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    Text(labels.getValue(page),Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)
                    FilledTonalButton(onClick={draftOrder=moveHomeTile(draftOrder,i,-1)},enabled=i>0,modifier=Modifier.heightIn(min=48.dp)){Text("↑")}
                    FilledTonalButton(onClick={draftOrder=moveHomeTile(draftOrder,i,1)},enabled=i<5,modifier=Modifier.heightIn(min=48.dp)){Text("↓")}
                }
            }
            Text("Priority row size · ${(draftScale*100).roundToInt()}%")
            Slider(value=draftScale,onValueChange={draftScale=it},valueRange=.8f..1.25f,steps=8)
            Text("The remaining rows automatically fill available space. On very short screens, scrolling preserves safe touch targets.",style=MaterialTheme.typography.bodySmall)
        }
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
                TextButton(onClick={draftOrder=defaultHomeOrder;draftScale=1f},modifier=Modifier.heightIn(min=48.dp)){Text("Reset")}
                TextButton(onClick=onDone,modifier=Modifier.heightIn(min=48.dp)){Text("Cancel")}
                Button(onClick={onOrder(draftOrder);onScale(draftScale);onDone()},modifier=Modifier.heightIn(min=48.dp)){Text("Save layout")}
            }
        }
    }
}
