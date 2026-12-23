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
    var message by remember{mutableStateOf<String?>(null)}
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    val bluetooth=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){state=controls.snapshot()}
    val currentDrag by rememberUpdatedState(draggingVolume)
    LaunchedEffect(lifecycle){lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED){while(true){state=controls.snapshot();if(!currentDrag)volume=controls.volume().toFloat();delay(3000)}}}
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){
        Text("Control centre",style=MaterialTheme.typography.headlineMedium)
        Card(Modifier.fillMaxWidth(),shape=MaterialTheme.shapes.extraLarge){
            Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text("Media volume",style=MaterialTheme.typography.titleMedium)
                Slider(volume,{volume=it;controls.setVolume(it.toInt())},interactionSource=volumeInteraction,valueRange=0f..controls.maxVolume().coerceAtLeast(1).toFloat())
                Text("Display brightness · LumaOS only",style=MaterialTheme.typography.titleMedium)
                Slider(brightness,{brightness=it;controls.setBrightness(it)},valueRange=0.05f..1f)
                TextButton(onClick={controls.resetBrightness();brightness=.5f}){Text("Use system brightness")}
                if(onMapNightDim!=null){
                    Text("Night map dimming",style=MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                        MAP_NIGHT_DIM_PRESETS.forEach{pct->
                            FilterChip(selected=sanitizeMapNightDim(mapNightDim)==pct,onClick={onMapNightDim(pct)},label={Text(if(pct==0)"Off" else "$pct%")})
                        }
                    }
                    Text("Applies only to the dark-mode basemap so route arrows and controls stay bright on dark highways.",style=MaterialTheme.typography.bodySmall)
                }
            }
        }
        Card(Modifier.fillMaxWidth(),shape=MaterialTheme.shapes.extraLarge){
            Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                Text("Connectivity",style=MaterialTheme.typography.titleLarge)
                Text("Bluetooth: "+state.bluetooth)
                state.paired?.let{Text("Paired devices: $it")}
                Text("Wi-Fi transport: "+when(state.wifi){true->"Active";false->"Not active";null->"Unknown"})
                Text("USB devices: "+(state.usbDevices?.toString()?:"Unavailable"))
                Text("USB accessories: "+(state.usbAccessories?.toString()?:"Unavailable"))
                Text("Available audio outputs: "+state.audioOutputs.joinToString().ifBlank{"Unavailable"})
                FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                    if(Build.VERSION.SDK_INT>=31&&!state.bluetoothPermission)OutlinedButton(onClick={bluetooth.launch(Manifest.permission.BLUETOOTH_CONNECT)},enabled=canEdit){Text("Allow Bluetooth")}
                    OutlinedButton(onClick={if(!controls.open(Settings.ACTION_BLUETOOTH_SETTINGS))message="Bluetooth settings unavailable."},enabled=canEdit){Text("Bluetooth settings")}
                    OutlinedButton(onClick={if(!controls.open(Settings.ACTION_WIFI_SETTINGS))message="Wi-Fi settings unavailable."},enabled=canEdit){Text("Wi-Fi settings")}
                }
                Text("System manages pairing and reconnect. LumaOS refreshes media sessions on Bluetooth/USB changes while visible. Available outputs do not identify active audio route.",style=MaterialTheme.typography.bodySmall)
            }
        }
        Card(Modifier.fillMaxWidth(),shape=MaterialTheme.shapes.extraLarge){
            Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                Text("Vehicle and device telemetry",style=MaterialTheme.typography.titleLarge)
                Text("GPS speed: "+(fix?.speedKmh?.let{String.format(Locale.getDefault(),"%.0f km/h",it)}?:"—"))
                Text("GPS accuracy: "+(fix?.accuracyM?.let{String.format(Locale.getDefault(),"±%.0f m",it)}?:"—"))
                Text("Device battery: "+(state.batteryPercent?.let{"$it%"}?:"Unavailable"))
                Text("Device battery voltage: "+(state.batteryVolts?.let{String.format(Locale.getDefault(),"%.2f V",it)}?:"Unavailable"))
                Text("Device battery temperature: "+(state.batteryTempC?.let{String.format(Locale.getDefault(),"%.1f °C",it)}?:"Unavailable"))
                Text("Device ambient sensor: "+(automotive.ambientC?.let{String.format(Locale.getDefault(),"%.1f °C",it)}?:if(automotive.ambientSensor)"Waiting for sensor" else "Not exposed"))
                Text("Platform: "+if(automotive.automotiveOs)"Android Automotive OS reported" else "Standard Android")
                Text("Vehicle 12 V battery, exterior temperature and CANbus: no verified adapter.",style=MaterialTheme.typography.bodySmall)
            }
        }
        FactoryPanel(catalog,canEdit)
        message?.let{Text(it,color=MaterialTheme.colorScheme.error)}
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
    Card(Modifier.fillMaxWidth()){
        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text("Frame timing diagnostics",style=MaterialTheme.typography.titleLarge)
            Text("Passenger diagnostic: interact with LumaOS for ten seconds.",style=MaterialTheme.typography.bodySmall)
            Button(onClick={if(benchmark.start()){result=null;message=null;running=true}else message="Frame metrics unavailable."},enabled=canEdit&&!running){Text(if(running)"Recording: $seconds s" else "Record 10-second sample")}
            result?.let{r->Text("Frames: ${r.count} · missed reports: ${r.droppedReports}");Text(String.format(Locale.getDefault(),"Median %.1f ms · p95 %.1f ms · worst %.1f ms",r.medianMs,r.p95Ms,r.worstMs))}
            message?.let{Text(it)}
            Text("Measures Android window frame durations, not MapLibre surface GPU FPS or power consumption.",style=MaterialTheme.typography.bodySmall)
        }
    }
}
