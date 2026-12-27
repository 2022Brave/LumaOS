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
    val labels=mapOf("Map" to "Navigation","Phone" to "Phone","Music" to "Music & audio","Cockpit" to "Drive","Vehicle" to "Vehicle","Apps" to "All apps")
    V4Backdrop(Modifier.fillMaxSize()){
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text("Home layout",style=MaterialTheme.typography.headlineMedium)
            Text("Arrange shortcuts while parked. Changes save immediately for this theme and orientation.")
            normalizeHomeOrder(order).forEachIndexed{i,page->
                Row(Modifier.fillMaxWidth().heightIn(min=56.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    Text(labels.getValue(page),Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)
                    FilledTonalButton(onClick={onOrder(moveHomeTile(order,i,-1))},enabled=i>0,modifier=Modifier.heightIn(min=48.dp)){Text("↑")}
                    FilledTonalButton(onClick={onOrder(moveHomeTile(order,i,1))},enabled=i<5,modifier=Modifier.heightIn(min=48.dp)){Text("↓")}
                }
            }
            Text("Tile height · ${(scale*100).roundToInt()}%")
            Slider(value=scale,onValueChange=onScale,valueRange=.8f..1.25f,steps=8)
            Text("Larger tiles may scroll. All six shortcuts remain available.",style=MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                OutlinedButton(onClick={onOrder(defaultHomeOrder);onScale(1f)},modifier=Modifier.heightIn(min=48.dp)){Text("Reset")}
                Button(onClick=onDone,modifier=Modifier.heightIn(min=48.dp)){Text("Done")}
            }
        }
    }
}
