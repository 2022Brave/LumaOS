package com.lumaos.launcher
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import com.lumaos.launcher.core.*
import kotlin.math.roundToInt

@Composable fun RoutePreferenceControls(options:RouteOptions,onChange:(RouteOptions)->Unit){
    Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text("Route preferences",style=MaterialTheme.typography.titleLarge)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
            Text("Prefer avoiding tolls");Switch(options.avoidTolls,{onChange(options.copy(avoidTolls=it))})
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
            Text("Prefer avoiding highways");Switch(options.avoidHighways,{onChange(options.copy(avoidHighways=it))})
        }
        Text("Routes may still require these roads. Preferences apply to new routes; the fallback is disabled if it cannot honor them.",style=MaterialTheme.typography.bodySmall)
    }
}
@OptIn(ExperimentalLayoutApi::class)
@Composable fun ExternalProviderControls(
    preferred:Provider?,
    onChange:(Provider?)->Unit,
    listenerConnected:Boolean=true,
    onEnableAccess:(()->Unit)?=null
){
    Column(verticalArrangement=Arrangement.spacedBy(6.dp)){
        Text("External guidance source",style=MaterialTheme.typography.titleLarge)
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
            Text(
                if(listenerConnected)"Notification access: Connected" else "Notification access: Not connected",
                style=MaterialTheme.typography.labelMedium,
                color=if(listenerConnected)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
            )
            if(!listenerConnected&&onEnableAccess!=null){
                OutlinedButton(onClick=onEnableAccess){Text("Enable")}
            }
        }
        FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp)){
            FilterChip(preferred==null,{onChange(null)},{Text("Auto")})
            listOf(Provider.GOOGLE,Provider.WAZE,Provider.MAPPLS).forEach{p->FilterChip(preferred==p,{onChange(p)},{Text(p.label)})}
        }
        Text("Only active notification guidance is shown; full external route geometry is not available. Native navigation pauses when any external navigation is detected. Resume from a fresh route when it ends.",style=MaterialTheme.typography.bodySmall)
    }
}
@Composable fun RouteChoicesDialog(preview:LumaViewModel.Preview,onClose:()->Unit,onSelect:(Int)->Unit){
    val base=preview.routes.firstOrNull()
    val nowMs=System.currentTimeMillis()
    val timeFmt=java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT)
    AlertDialog(onDismissRequest=onClose,title={Text(if(preview.pit)"Choose pit-stop route" else "Choose route")},text={
        Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
            preview.routes.forEachIndexed{i,r->
                val eta=timeFmt.format(java.util.Date(nowMs+(r.durationS*1000.0).toLong()))
                val delta=if(i>0&&base!=null)routeComparisonLabel(r.durationS,r.distanceM,base.durationS,base.distanceM) else null
                OutlinedButton(onClick={onSelect(i)},modifier=Modifier.fillMaxWidth()){
                    Column(Modifier.fillMaxWidth()){
                        Text(if(i==0)"Suggested route" else "Alternative $i" + (delta?.let{" · $it"}.orEmpty()),style=MaterialTheme.typography.titleMedium)
                        Text("${compactDistanceLabel(r.distanceM)} · ${(r.durationS/60).roundToInt()} min · ETA $eta · ${r.source}",style=MaterialTheme.typography.bodySmall)
                    }
                }
            }
            Text("Estimated durations, not live traffic. Only available routes are listed.",style=MaterialTheme.typography.bodySmall)
        }
    },confirmButton={TextButton(onClick=onClose){Text("Cancel")}})
}
@OptIn(ExperimentalLayoutApi::class)
@Composable fun PitDialog(state:LumaViewModel.PitState,search:(PitKind)->Unit,select:(Destination)->Unit,close:()->Unit){
    AlertDialog(onDismissRequest=close,title={Text("Pit stops")},text={
        Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
            FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                PitKind.entries.forEach{kind->OutlinedButton(onClick={search(kind)},enabled=!state.busy){Text(kind.label)}}
            }
            if(state.busy)LinearProgressIndicator(Modifier.fillMaxWidth())
            state.error?.let{Text(it)}
            state.candidates.forEach{candidate->
                OutlinedButton(onClick={select(candidate.destination)},modifier=Modifier.fillMaxWidth()){
                    Column(Modifier.fillMaxWidth()){
                        Text(candidate.destination.name,style=MaterialTheme.typography.titleMedium)
                        if(candidate.destination.address.isNotBlank())Text(candidate.destination.address,style=MaterialTheme.typography.bodySmall)
                        Text("${compactDistanceLabel(candidate.aheadM)} ahead · ${compactDistanceLabel(candidate.straightLineFromRouteM)} from route (straight-line)",style=MaterialTheme.typography.labelSmall)
                    }
                }
            }
            Text("Nearby results are biased toward the next 30 km of your route. Road detour may differ. Your original destination and route preferences are preserved.",style=MaterialTheme.typography.bodySmall)
        }
    },confirmButton={TextButton(onClick=close){Text("Close")}})
}
@Composable fun BackupActions(onExport:()->Unit,onImport:()->Unit){
    Column{
        Text("Local backup",style=MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
            OutlinedButton(onClick=onExport){Text("Export")}
            OutlinedButton(onClick=onImport){Text("Import")}
        }
        Text("JSON contains precise coordinates. Import merges new places, never overwrites existing entries.",style=MaterialTheme.typography.bodySmall)
    }
}
