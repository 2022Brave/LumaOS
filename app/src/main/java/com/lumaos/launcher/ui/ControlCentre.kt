package com.lumaos.launcher.ui
import android.Manifest
import android.app.Activity
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.testTag
import com.lumaos.launcher.ui.design.*
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.lumaos.launcher.*
import com.lumaos.launcher.core.*
import kotlinx.coroutines.delay
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable fun ControlCentre(
    activity:Activity,fix:Fix?,canEdit:Boolean,automotive:AutomotiveStatus,catalog:com.lumaos.launcher.data.LauncherCatalog,modifier:Modifier=Modifier,
    mapNightDim:Int=0,onMapNightDim:((Int)->Unit)?=null
){
    val controls=remember(activity){VehicleCapabilities(activity)}
    var state by remember{mutableStateOf(controls.snapshot())}
    var volume by remember{mutableFloatStateOf(controls.volume().toFloat())}
    val volumeInteraction=remember{androidx.compose.foundation.interaction.MutableInteractionSource()}
    val draggingVolume by volumeInteraction.collectIsDraggedAsState()
    var brightness by remember{mutableFloatStateOf(controls.brightness().takeIf{it>=0}?:0.5f)}
    var systemBrightness by remember{mutableStateOf(controls.brightness()<0f)}
    var message by remember{mutableStateOf<String?>(null)}
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    val bluetooth=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){state=controls.snapshot()}
    val currentDrag by rememberUpdatedState(draggingVolume)
    LaunchedEffect(lifecycle){lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED){while(true){state=controls.snapshot();if(!currentDrag)volume=controls.volume().toFloat();delay(3000)}}}
    val style=LocalShellStyle.current
    val c=MaterialTheme.colorScheme
    val reportedMaxVolume=remember(state){controls.maxVolume()}
    val maxVolume=reportedMaxVolume.coerceAtLeast(1)
    val audio:@Composable (Modifier)->Unit={m->
        ControlSection("Media volume",m,hero=true){
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
                Text(if(reportedMaxVolume>0)volume.toInt().toString()else "—",style=MaterialTheme.typography.displaySmall,color=c.primary,fontWeight=FontWeight.Bold)
                Text(if(reportedMaxVolume>0)" / $maxVolume"else "Unavailable",style=MaterialTheme.typography.titleMedium,color=c.onSurfaceVariant)
            }
            LumaSlider(volume.coerceIn(0f,maxVolume.toFloat()),{volume=it;controls.setVolume(it.toInt())},
                0f..maxVolume.toFloat(),"Media volume",Modifier.fillMaxWidth().testTag("control-volume"),enabled=reportedMaxVolume>0,interactionSource=volumeInteraction)
            Text("Active system media stream",style=MaterialTheme.typography.bodySmall,color=c.onSurfaceVariant)
        }
    }
    val display:@Composable (Modifier)->Unit={m->
        ControlSection("Display",m,hero=true){
            Text(if(systemBrightness)"System"else "${(brightness*100).toInt()}%",style=MaterialTheme.typography.displaySmall,color=c.primary,fontWeight=FontWeight.Bold)
            LumaSlider(brightness.coerceIn(.05f,1f),{brightness=it;systemBrightness=false;controls.setBrightness(it)},.05f..1f,
                "LumaOS display brightness",Modifier.fillMaxWidth().testTag("control-brightness"))
            LumaAction("Use system brightness",{controls.resetBrightness();systemBrightness=true;brightness=.5f},Modifier.fillMaxWidth())
        }
    }
    val connectivity:@Composable (Modifier)->Unit={m->
        ControlSection("Connectivity",m){
            val wifi=when(state.wifi){true->"Active";false->"Not active";null->"Unknown"}
            if(style!=ShellStyle.EXPRESSIVE){
                ControlStatusRow("Bluetooth",state.bluetooth)
                ControlStatusRow("Wi-Fi transport",wifi)
            }else Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                ControlStatusTile("Bluetooth",state.bluetooth,Modifier.weight(1f))
                ControlStatusTile("Wi-Fi",wifi,Modifier.weight(1f))
            }
            FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                if(Build.VERSION.SDK_INT>=31&&!state.bluetoothPermission)LumaAction("Allow Bluetooth",{bluetooth.launch(Manifest.permission.BLUETOOTH_CONNECT)},enabled=canEdit,primary=true)
                LumaAction("Bluetooth settings",{if(!controls.open(Settings.ACTION_BLUETOOTH_SETTINGS))message="Bluetooth settings unavailable."},enabled=canEdit)
                LumaAction("Wi-Fi settings",{if(!controls.open(Settings.ACTION_WIFI_SETTINGS))message="Wi-Fi settings unavailable."},enabled=canEdit)
                LumaAction("GPS settings",{if(!controls.open(Settings.ACTION_LOCATION_SOURCE_SETTINGS))message="Location settings unavailable."},enabled=canEdit)
            }
            state.paired?.let{ControlStatusRow("Paired devices",it.toString())}
            ControlStatusRow("USB devices",(state.usbDevices?.toString()?:"Unavailable"))
            ControlStatusRow("USB accessories",(state.usbAccessories?.toString()?:"Unavailable"))
            Text("Available audio outputs",style=MaterialTheme.typography.labelMedium,color=c.onSurfaceVariant)
            Text(state.audioOutputs.joinToString().ifBlank{"Unavailable"},style=MaterialTheme.typography.bodyMedium)
            Text("Pairing and connection are managed by Android. Available outputs do not identify the active audio route.",style=MaterialTheme.typography.bodySmall,color=c.onSurfaceVariant)
        }
    }
    val telemetry:@Composable (Modifier)->Unit={m->
        ControlSection("Device telemetry",m){
            val readings=listOf(
                "GPS speed" to (fix?.speedKmh?.let{String.format(Locale.getDefault(),"%.0f km/h",it)}?:"—"),
                "GPS accuracy" to (fix?.accuracyM?.let{String.format(Locale.getDefault(),"±%.0f m",it)}?:"—"),
                "Device battery" to (state.batteryPercent?.let{"$it%"}?:"Unavailable"),
                "Battery voltage" to (state.batteryVolts?.let{String.format(Locale.getDefault(),"%.2f V",it)}?:"Unavailable"),
                "Battery temperature" to (state.batteryTempC?.let{String.format(Locale.getDefault(),"%.1f °C",it)}?:"Unavailable"),
                "Ambient sensor" to (automotive.ambientC?.let{String.format(Locale.getDefault(),"%.1f °C",it)}?:if(automotive.ambientSensor)"Waiting for sensor" else "Not exposed"))
            if(style!=ShellStyle.EXPRESSIVE)readings.forEach{(label,value)->ControlStatusRow(label,value)}
            else readings.chunked(2).forEach{group->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                group.forEach{(label,value)->ControlStatusTile(label,value,Modifier.weight(1f))}
                repeat(2-group.size){Spacer(Modifier.weight(1f))}
            }}
            Text(if(automotive.automotiveOs)"Android Automotive OS reported" else "Standard Android",style=MaterialTheme.typography.labelMedium)
            Text("Vehicle 12 V battery, exterior temperature and CANbus need a verified adapter.",style=MaterialTheme.typography.bodySmall,color=c.onSurfaceVariant)
        }
    }
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=8.dp).testTag("control-layout-${style.name}"),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text(if(style==ShellStyle.RETRO)"CONTROL CENTRE" else "Control centre",style=MaterialTheme.typography.headlineMedium)
        BoxWithConstraints(Modifier.fillMaxWidth()){
            val wide=maxWidth>=600.dp
            // The receiver/lens is one shared material plane. At landscape widths
            // put both primary sliders in the first row, not a tall stack beside
            // diagnostic content. Narrow displays retain full-width native targets.
            Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(12.dp)){
                when(style){
                    ShellStyle.RETRO->Column(Modifier.fillMaxWidth().testTag("control-receiver-plane")){
                        HorizontalDivider(color=c.primary.copy(alpha=.45f))
                        if(wide)Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(16.dp)){
                            audio(Modifier.weight(1f));display(Modifier.weight(1f))
                        }else{audio(Modifier.fillMaxWidth());display(Modifier.fillMaxWidth())}
                        HorizontalDivider(color=c.primary.copy(alpha=.45f))
                    }
                    ShellStyle.EXPRESSIVE->{
                        if(wide)Row(Modifier.fillMaxWidth().testTag("control-expressive-plane"),horizontalArrangement=Arrangement.spacedBy(12.dp)){
                            audio(Modifier.weight(1.25f));display(Modifier.weight(1f))
                        }else Column(Modifier.fillMaxWidth().testTag("control-expressive-plane"),verticalArrangement=Arrangement.spacedBy(8.dp)){
                            audio(Modifier.fillMaxWidth());display(Modifier.fillMaxWidth())
                        }
                    }
                    ShellStyle.GLASS->LumaSurface(Modifier.fillMaxWidth().testTag("control-optical-plane"),useOptics=false){
                        if(wide)Row(Modifier.fillMaxWidth().padding(horizontal=4.dp),horizontalArrangement=Arrangement.spacedBy(12.dp)){
                            audio(Modifier.weight(1f));display(Modifier.weight(1f))
                        }else Column(Modifier.fillMaxWidth()){
                            audio(Modifier.fillMaxWidth());HorizontalDivider(color=c.onSurface.copy(alpha=.15f));display(Modifier.fillMaxWidth())
                        }
                    }
                }
                if(wide)Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)){
                    connectivity(Modifier.weight(1.15f));telemetry(Modifier.weight(1f))
                }else{
                    connectivity(Modifier.fillMaxWidth());telemetry(Modifier.fillMaxWidth())
                }
            }
        }
        if(onMapNightDim!=null)ControlSection("Night map dimming",Modifier.fillMaxWidth()){
            FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                MAP_NIGHT_DIM_PRESETS.forEach{pct->
                    LumaChoice(if(pct==0)"Off" else "$pct%",sanitizeMapNightDim(mapNightDim)==pct,{onMapNightDim(pct)})
                }
            }
            Text("Only the dark-mode basemap is dimmed; route arrows and controls remain bright.",style=MaterialTheme.typography.bodySmall,color=c.onSurfaceVariant)
        }
        FactoryPanel(catalog,canEdit)
        message?.let{Text(it,color=c.error)}
        Spacer(Modifier.height(8.dp))
    }

}
@Composable private fun ControlSection(title:String,modifier:Modifier=Modifier,hero:Boolean=false,content:@Composable ColumnScope.()->Unit){
    val t=lumaTokens()
    val body:@Composable ()->Unit={Column(Modifier.fillMaxWidth().padding(if(t.materials.kind==MaterialKind.VFD)8.dp else 12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text(if(t.materials.kind==MaterialKind.VFD)title.uppercase()else title,style=MaterialTheme.typography.titleLarge)
        content()
    }}
    when{
        hero&&t.materials.kind!=MaterialKind.TONAL->Box(modifier){body()}
        t.materials.kind==MaterialKind.TONAL&&hero->LumaSurface(modifier){body()}
        else->SignatureSurface(modifier){body()}
    }
}
@Composable private fun ControlStatusRow(label:String,value:String){
    Row(Modifier.fillMaxWidth().heightIn(min=40.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
        Text(label,Modifier.weight(1f),style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value,Modifier.weight(1f),style=MaterialTheme.typography.titleSmall,textAlign=androidx.compose.ui.text.style.TextAlign.End)
    }
}
@Composable private fun ControlStatusTile(label:String,value:String,modifier:Modifier=Modifier){
    val t=lumaTokens();val c=t.colors.scheme
    Column(modifier.background(if(t.materials.kind==MaterialKind.TONAL)c.surfaceContainerHigh else c.primary.copy(alpha=.08f),t.shapes.material.medium).padding(10.dp),
        verticalArrangement=Arrangement.spacedBy(4.dp)){
        Text(value,style=MaterialTheme.typography.titleLarge,color=c.primary)
        Text(label,style=MaterialTheme.typography.labelMedium,color=c.onSurfaceVariant)
    }
}
@Composable fun BenchmarkPanel(activity:Activity,canEdit:Boolean){
    val benchmark=remember(activity){FrameBenchmark(activity)}
    var running by remember{mutableStateOf(false)}
    var seconds by remember{mutableIntStateOf(0)}
    var result by remember{mutableStateOf<FrameStats?>(null)}
    var message by remember{mutableStateOf<String?>(null)}
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    DisposableEffect(Unit){onDispose{benchmark.stop()}}
    LaunchedEffect(running,lifecycle){
        if(running)lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED){
            try{
                for(i in 10 downTo 1){seconds=i;delay(1000)}
                result=benchmark.stop();running=false
                if(result==null)message="No frames recorded. Try interacting with the screen."
            }finally{if(running){benchmark.stop();running=false;message="Benchmark interrupted."}}
        }
    }
    ControlSection("Frame timing diagnostics",Modifier.fillMaxWidth()){
        Text("Passenger diagnostic: interact with LumaOS for ten seconds.",style=MaterialTheme.typography.bodySmall)
        LumaAction(if(running)"Recording: $seconds s" else "Record 10-second sample",{if(benchmark.start()){result=null;message=null;running=true}else message="Frame metrics unavailable."},enabled=canEdit&&!running,primary=true)
        result?.let{r->Text("Frames: ${r.count} · missed reports: ${r.droppedReports}");Text(String.format(Locale.getDefault(),"Median %.1f ms · p95 %.1f ms · worst %.1f ms",r.medianMs,r.p95Ms,r.worstMs))}
        message?.let{Text(it)}
        Text("Measures Android window frame durations, not Google Maps surface GPU FPS or power consumption.",style=MaterialTheme.typography.bodySmall)
    }
}
