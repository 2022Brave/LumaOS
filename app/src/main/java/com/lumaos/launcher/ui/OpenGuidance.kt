package com.lumaos.launcher.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lumaos.launcher.core.OpenGuidancePhase
import com.lumaos.launcher.core.OpenGuidanceSnapshot
import com.lumaos.launcher.core.OpenManeuverDirection
import com.lumaos.launcher.core.openDirectionSymbol
import com.lumaos.launcher.ui.design.LumaAction
import java.util.Locale
import kotlin.math.roundToInt

@Composable internal fun OpenManeuverGlyph(direction:OpenManeuverDirection){
    val symbol=openDirectionSymbol(direction)?:return
    Text(symbol,style=MaterialTheme.typography.headlineLarge,color=MaterialTheme.colorScheme.primary)
}
private fun openDistance(m:Double?):String?=m?.takeIf{it.isFinite()&&it>=0}?.let{
    if(it>=1000)String.format(Locale.getDefault(),"%.1f km",it/1000)else "${it.roundToInt()} m"
}
private fun openDuration(seconds:Double?):String?=seconds?.takeIf{it.isFinite()&&it in 0.0..604800.0}?.let{
    val mins=kotlin.math.ceil(it/60).toInt()
    if(mins>=60)"${mins/60} h ${mins%60} min" else "$mins min"
}
private fun openStatus(snapshot:OpenGuidanceSnapshot,trust:Boolean)=when{
    trust->snapshot.instruction?: "Waiting for next instruction"
    snapshot.phase==OpenGuidancePhase.STARTING->"Starting navigation…"
    snapshot.phase==OpenGuidancePhase.REROUTING->"Recalculating route…"
    snapshot.phase==OpenGuidancePhase.OFF_ROUTE->snapshot.status?:"Off route · awaiting recalculation"
    else->"Waiting for current GPS guidance"
}

internal fun openGuidanceBandHeight(fontScale:Float)=if(fontScale>1.3f)96.dp else 76.dp

/** A single stable, opaque instrument band; not a second map or a notification simulation. */
@Composable internal fun OpenGuidanceBand(snapshot:OpenGuidanceSnapshot,now:Long,onOpen:()->Unit,modifier:Modifier=Modifier){
    if(!snapshot.active)return
    val trust=snapshot.trustedAt(now)
    val remaining=if(trust)openDistance(snapshot.remainingM) else null
    val next=if(trust)openDistance(snapshot.nextDistanceM) else null
    val time=if(trust)openDuration(snapshot.remainingSeconds) else null
    Row(modifier.fillMaxWidth().height(openGuidanceBandHeight(LocalDensity.current.fontScale)).background(MaterialTheme.colorScheme.surfaceContainerHighest)
        .padding(horizontal=12.dp).testTag("open-guidance-band"),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
        if(trust)OpenManeuverGlyph(snapshot.direction)
        Column(Modifier.weight(1f),verticalArrangement=Arrangement.Center){
            Text(listOfNotNull(next,openStatus(snapshot,trust)).joinToString(" · "),style=MaterialTheme.typography.titleMedium,
                maxLines=1,overflow=TextOverflow.Ellipsis)
            Text(listOfNotNull(remaining?.let{"$it remaining"},time,snapshot.destination.takeIf{it.isNotBlank()}).joinToString(" · "),
                style=MaterialTheme.typography.bodySmall,maxLines=1,overflow=TextOverflow.Ellipsis,
                color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
        LumaAction("Map",onOpen,Modifier.heightIn(min=48.dp).testTag("open-guidance-return"),primary=true)
    }
}

/** When open guidance owns the trip, do not show an unrelated Google renderer as its map. */
@Composable internal fun OpenGuidanceReturnPanel(snapshot:OpenGuidanceSnapshot,onOpen:()->Unit,modifier:Modifier=Modifier){
    Box(modifier.fillMaxSize().padding(20.dp),contentAlignment=Alignment.Center){
        Column(Modifier.widthIn(max=420.dp),horizontalAlignment=Alignment.Start,verticalArrangement=Arrangement.spacedBy(16.dp)){
            Text("Open navigation",style=MaterialTheme.typography.headlineMedium)
            Text(snapshot.destination,style=MaterialTheme.typography.titleLarge,maxLines=2,overflow=TextOverflow.Ellipsis)
            LumaAction("Return to route",onOpen,Modifier.fillMaxWidth().heightIn(min=56.dp),primary=true)
        }
    }
}
