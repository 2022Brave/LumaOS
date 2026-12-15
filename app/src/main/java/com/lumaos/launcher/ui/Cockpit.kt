package com.lumaos.launcher.ui
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lumaos.launcher.LumaViewModel
import com.lumaos.launcher.MediaSnapshot
import com.lumaos.launcher.core.*
import kotlin.math.roundToInt

@Composable
fun CockpitScreen(
    config:CockpitConfig,fix:Fix?,native:LumaViewModel.NativeState,guidance:Guidance?,media:MediaSnapshot,dashboard:DashboardSettings,dashboardInfo:DashboardInfo,
    canEdit:Boolean,editEnabled:Boolean,onChange:(CockpitConfig)->Unit,onCustomize:()->Unit,onFinishEdit:()->Unit,onSearch:()->Unit,onMap:()->Unit,
    onMusic:()->Unit,onStop:()->Unit,onPermission:()->Unit,onLocation:()->Unit,onPin:(Coordinates)->Unit,
    onPit:()->Unit,original:Destination?,onResume:()->Unit,recovery:Destination?,onRecover:()->Unit,
    onDiscard:()->Unit,pinnedName:String?,onPinned:()->Unit,modifier:Modifier=Modifier
){
    val rich=LocalMotionBudget.current.continuous
    // Retain one live map and media composition as their parent changes with available space.
    val latestMap by rememberUpdatedState<@Composable (Modifier)->Unit>({m->LiveMap(fix,native.route,m,onPin)})
    val latestMedia by rememberUpdatedState<@Composable (Modifier,Boolean)->Unit>({m,compact->MusicPanel(media,config.music,rich,compact,onPermission,m.orientationReflow(horizontal=false))})
    val retainedMap=remember{movableContentOf<Modifier>{m->latestMap(m)}}
    val retainedMedia=remember{movableContentOf<Modifier,Boolean>{m,compact->latestMedia(m,compact)}}
    Column(modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
            Text("LumaOS",style=MaterialTheme.typography.titleLarge,modifier=Modifier.weight(1f))
            Column(horizontalAlignment=Alignment.End){
                Text(dashboardInfo.clock,style=MaterialTheme.typography.titleMedium)
                Text(dashboard.corrected(fix?.speedKmh)?.let{"${it.roundToInt()} km/h"}?:"GPS —",style=MaterialTheme.typography.titleMedium,color=if(dashboardInfo.overspeed)MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
            }
            if(fix==null)TextButton(onClick=onLocation){Text("GPS")}
            if(canEdit)TextButton(onClick=onCustomize){Text("Customize")}
            if(editEnabled)TextButton(onClick=onFinishEdit){Text("Done")}
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
            Text(dashboardInfo.date,style=MaterialTheme.typography.labelSmall)
            dashboardInfo.weather?.let{Text(it+" · Open-Meteo",style=MaterialTheme.typography.labelSmall,maxLines=1,overflow=TextOverflow.Ellipsis)}
        }
        if(dashboardInfo.overspeed)Text("Personal speed threshold exceeded: ${dashboard.warningKmh} km/h",style=MaterialTheme.typography.titleMedium,color=MaterialTheme.colorScheme.error)
        NavigationIsland(native,guidance,onSearch,onStop,onPit,original,onResume)
        if(recovery!=null&&native.route==null&&!native.busy){
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                Text("Resume "+recovery.name,modifier=Modifier.weight(1f),maxLines=1,overflow=TextOverflow.Ellipsis)
                TextButton(onClick=onRecover,enabled=fix!=null){Text("Resume")}
                TextButton(onClick=onDiscard){Text("Discard")}
            }
        }else if(pinnedName!=null&&native.route==null&&!native.busy&&guidance==null){
            TextButton(onClick=onPinned){Text("★ "+pinnedName,maxLines=1,overflow=TextOverflow.Ellipsis)}
        }
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)){
            val wide=maxWidth>=540.dp&&maxHeight>=200.dp
            when(config.layout){
                CockpitLayout.MAP->retainedMap(Modifier.fillMaxSize())
                CockpitLayout.MUSIC->retainedMedia(Modifier.fillMaxSize(),false)
                CockpitLayout.INSTRUMENTS->InstrumentPanel(fix,native,Modifier.fillMaxSize(),dashboard,dashboardInfo.overspeed)
                CockpitLayout.SPLIT->{
                    if(wide){
                        val density=LocalDensity.current
                        val widthPx=with(density){maxWidth.toPx()}.coerceAtLeast(1f)
                        var localFraction by remember(config.mapFraction){mutableFloatStateOf(config.mapFraction)}
                        val mapWeight=localFraction.coerceIn(0.50f,0.73f)
                        val mapPane: @Composable () -> Unit = {
                            Column(Modifier.fillMaxSize()){
                                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
                                    Text("Navigation",style=MaterialTheme.typography.titleMedium)
                                    TextButton(onClick=onMap){Text("Expand")}
                                }
                                retainedMap(Modifier.weight(1f).fillMaxWidth())
                            }
                        }
                        val mediaPane: @Composable () -> Unit = {
                            Column(Modifier.fillMaxSize()){
                                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
                                    Text("Music",style=MaterialTheme.typography.titleMedium)
                                    TextButton(onClick=onMusic){Text("Expand")}
                                }
                                retainedMedia(Modifier.fillMaxWidth().weight(1f),true)
                                JourneyMetrics(native,Modifier.fillMaxWidth())
                            }
                        }
                        Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                            Box(Modifier.weight(if(config.mapFirst)mapWeight else 1f-mapWeight).fillMaxHeight()){if(config.mapFirst)mapPane()else mediaPane()}
                            Box(Modifier.width(24.dp).fillMaxHeight().draggable(
                                state=rememberDraggableState{delta->if(editEnabled)localFraction=(localFraction+(if(config.mapFirst)delta else -delta)/widthPx).coerceIn(0.50f,0.73f)},
                                orientation=Orientation.Horizontal,enabled=editEnabled,
                                onDragStopped={if(editEnabled)onChange(config.copy(mapFraction=localFraction))}
                            ),contentAlignment=Alignment.Center){
                                Surface(Modifier.width(5.dp).height(52.dp),shape=RoundedCornerShape(5.dp),color=MaterialTheme.colorScheme.outlineVariant){}
                            }
                            Box(Modifier.weight(if(config.mapFirst)1f-mapWeight else mapWeight).fillMaxHeight()){if(config.mapFirst)mediaPane()else mapPane()}
                        }
                    }else{
                        Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(8.dp)){
                            Box(Modifier.weight(0.62f).fillMaxWidth()){retainedMap(Modifier.fillMaxSize())}
                            Box(Modifier.weight(0.38f).fillMaxWidth()){retainedMedia(Modifier.fillMaxSize(),true)}
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(5.dp)){
            CockpitLayout.entries.forEach{layout->FilterChip(selected=config.layout==layout,onClick={onChange(config.copy(layout=layout))},label={Text(layout.label,maxLines=1)})}
        }
    }
}
@Composable fun NavigationIsland(native:LumaViewModel.NativeState,guidance:Guidance?,onSearch:()->Unit,onStop:()->Unit,onPit:()->Unit,original:Destination?,onResume:()->Unit){
    val p=native.progress
    val hasNative=native.route!=null||native.busy
    Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.primaryContainer),shape=RoundedCornerShape(24.dp)){
        Row(Modifier.fillMaxWidth().padding(horizontal=14.dp,vertical=6.dp),verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.weight(1f)){
                Text(if(hasNative)"LumaOS navigation" else guidance?.provider?.label?:"Navigation",style=MaterialTheme.typography.labelMedium)
                val title=when{
                    native.busy->"Calculating route…"
                    p?.arrived==true->"Arrived"
                    p?.gpsLost==true->"GPS unavailable — guidance paused"
                    p?.offRoute==true->"Off route — recalculating when possible"
                    hasNative&&p?.turnDistanceM!=null->p.nextInstruction
                    hasNative->"Waiting for route match"
                    guidance!=null->guidance.title
                    else->"Choose a destination"
                }
                Text(title,style=MaterialTheme.typography.titleMedium,maxLines=2,overflow=TextOverflow.Ellipsis)
                if(hasNative&&!native.busy&&p?.turnDistanceM!=null&&!p.gpsLost&&!p.offRoute&&!p.arrived)Text(distanceLabel(p.turnDistanceM)+" to manoeuvre",style=MaterialTheme.typography.labelMedium)
                else if(!hasNative)guidance?.detail?.takeIf{it.isNotBlank()}?.let{Text(it,maxLines=1,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.labelMedium)}
                native.error?.let{Text(it,style=MaterialTheme.typography.labelSmall,maxLines=2,overflow=TextOverflow.Ellipsis)}
            }
            if(hasNative){
                if(original!=null)TextButton(onClick=onResume,enabled=!native.busy){Text("Resume")}
                else if(p?.remainingM!=null&&!p.arrived&&!native.busy)TextButton(onClick=onPit){Text("Pit stop")}
                TextButton(onClick=onStop){Text("Stop")}
            }else TextButton(onClick=onSearch){Text("Search")}
        }
    }
}
@Composable private fun JourneyMetrics(native:LumaViewModel.NativeState,modifier:Modifier=Modifier){
    val p=native.progress
    val valid=!native.busy&&p!=null&&!p.gpsLost&&!p.offRoute
    val sec=if(valid)p?.remainingS else null
    val remaining=sec?.let{"${(it/60).roundToInt()} min"}?:"—"
    val distance=if(valid)p?.remainingM?.let(::distanceLabel)?:"—" else "—"
    val arrival=sec?.let{java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(java.util.Date(System.currentTimeMillis()+(it*1000).toLong()))}?:"—"
    Card(modifier.padding(top=6.dp),shape=RoundedCornerShape(22.dp)){
        Column(Modifier.padding(10.dp),verticalArrangement=Arrangement.spacedBy(3.dp)){
            listOf("Remaining" to remaining,"Distance" to distance,"Arrival" to arrival).forEach{(name,value)->
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(name,style=MaterialTheme.typography.labelMedium);Text(value,style=MaterialTheme.typography.titleMedium)}
            }
        }
    }
}
@Composable private fun InstrumentPanel(fix:Fix?,native:LumaViewModel.NativeState,modifier:Modifier=Modifier,dashboard:DashboardSettings=DashboardSettings(),overspeed:Boolean=false){
    val speed=dashboard.corrected(fix?.speedKmh)
    val accent=if(overspeed)MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    val muted=MaterialTheme.colorScheme.surfaceVariant
    Column(modifier,horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
        Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center){
            Canvas(Modifier.fillMaxSize().padding(20.dp)){
                val side=size.minDimension*0.85f
                val top=androidx.compose.ui.geometry.Offset((size.width-side)/2,(size.height-side)/2)
                val bounds=androidx.compose.ui.geometry.Size(side,side)
                drawArc(muted,140f,260f,false,top,bounds,style=Stroke(13.dp.toPx(),cap=androidx.compose.ui.graphics.StrokeCap.Round))
                if(speed!=null)drawArc(accent,140f,260f*(speed/180f).coerceIn(0f,1f),false,top,bounds,style=Stroke(13.dp.toPx(),cap=androidx.compose.ui.graphics.StrokeCap.Round))
            }
            Column(horizontalAlignment=Alignment.CenterHorizontally){Text(speed?.roundToInt()?.toString()?:"—",style=MaterialTheme.typography.displayLarge);Text("km/h");Text(fix?.let{"GPS ±${it.accuracyM.roundToInt()} m"}?:"No reliable fix",style=MaterialTheme.typography.labelMedium)}
        }
        JourneyMetrics(native,Modifier.fillMaxWidth())
    }
}
private fun distanceLabel(m:Double)=if(m>=1000)String.format(java.util.Locale.getDefault(),"%.1f km",m/1000)else "${m.roundToInt()} m"
@OptIn(ExperimentalLayoutApi::class)
@Composable fun CockpitEditor(config:CockpitConfig,onChange:(CockpitConfig)->Unit,onPreset:(CockpitPreset)->Unit,onSavePersonal:()->Unit,onResize:()->Unit,onClose:()->Unit){
    AlertDialog(onDismissRequest=onClose,title={Text("Customize cockpit")},text={
        Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text("Presets")
            FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp)){CockpitPreset.entries.forEach{p->OutlinedButton(onClick={onPreset(p)}){Text(p.label)}}}
            TextButton(onClick=onSavePersonal){Text("Save as Personal")}
            Text("Music style",style=MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp)){MusicStyle.entries.forEach{s->FilterChip(config.music==s,{onChange(config.copy(music=s))},{Text(s.label)})}}
            Text("Dock placement")
            FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp)){DockSide.entries.forEach{s->FilterChip(config.dock==s,{onChange(config.copy(dock=s))},{Text(s.label)})}}
            Text("Split layout")
            TextButton(onClick={onChange(config.copy(mapFirst=!config.mapFirst))}){Text("Swap map and music")}
            Slider(config.mapFraction,{onChange(config.copy(mapFraction=it))},valueRange=0.50f..0.73f)
            TextButton(onClick=onResize){Text("Resize split by dragging")}
            Text("Motion")
            FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp)){MotionMode.entries.forEach{m->FilterChip(config.motion==m,{onChange(config.copy(motion=m))},{Text(m.label)})}}
            Text("Editing ends if GPS reports movement or becomes unreliable.",style=MaterialTheme.typography.bodySmall)
        }
    },confirmButton={TextButton(onClick=onClose){Text("Done")}})
}
