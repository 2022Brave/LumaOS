package com.lumaos.launcher.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lumaos.launcher.Gps

/** Read-only diagnostics. No position history, coordinates, or uploads. */
@Composable fun GpsDiagnosticsPanel(gps:Gps,onPermission:()->Unit){
    val d by gps.diagnostics.collectAsStateWithLifecycle()
    Card(Modifier.fillMaxWidth()){
        Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
            Text("GPS signal diagnostics",style=MaterialTheme.typography.titleMedium)
            Text(when{
                !d.precisePermission->"Precise location permission required"
                !d.locationEnabled->"Android location is disabled"
                d.selected==null->"Waiting for a usable measurement"
                else->"Active provider: ${d.selected}"
            },style=MaterialTheme.typography.bodyMedium)
            if(!d.precisePermission)TextButton(onClick=onPermission){Text("Location access")}
            Text("Listeners: "+d.registered.joinToString().ifBlank{"None"},style=MaterialTheme.typography.labelMedium)
            d.accuracyM?.let{Text("Horizontal accuracy: ±${it.toInt()} m · age ${(d.fixAgeMs?:0)/1000}s",style=MaterialTheme.typography.labelMedium)}
            Text(if(d.courseAvailable)"Measured course available" else "No reliable moving course",style=MaterialTheme.typography.labelMedium)
            d.observations.forEach{o->
                val age=(d.now-o.measuredAt).coerceAtLeast(0)/1000
                val detail=if(age>10&&o.reason=="Usable")"Expired" else o.reason
                Text("${o.name}: ${o.accuracyM?.let{"±${it.toInt()} m · "}.orEmpty()}${age}s · $detail",style=MaterialTheme.typography.bodySmall)
            }
            Text("Only live, valid measurements can drive guidance. No location history is stored by this panel.",style=MaterialTheme.typography.bodySmall)
        }
    }
}
