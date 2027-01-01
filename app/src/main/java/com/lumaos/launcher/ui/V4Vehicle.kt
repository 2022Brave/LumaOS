package com.lumaos.launcher.ui

import android.Manifest
import android.os.Build
import android.os.SystemClock
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lumaos.launcher.*
import com.lumaos.launcher.core.*
import com.lumaos.launcher.ui.design.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException

@OptIn(ExperimentalLayoutApi::class)
@Composable fun V4Vehicle(onDiagnostics:()->Unit,diagnostics:Boolean=false,modifier:Modifier=Modifier,onAnalytics:()->Unit={}){
    val context=LocalContext.current
    val state by ObdBridge.state.collectAsStateWithLifecycle()
    var revision by remember{mutableIntStateOf(0)}
    var peer by remember{mutableStateOf("")}
    var ble by remember{mutableStateOf(false)}
    var scanResults by remember{mutableStateOf<List<Pair<String,String>>>(emptyList())}
    var scanning by remember{mutableStateOf(false)}
    var scanMessage by remember{mutableStateOf<String?>(null)}
    val scope=rememberCoroutineScope()
    val scanPermission=rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()){revision++}

    val devices=remember(revision,ble,scanResults){(PhoneLink.devices(context)+if(ble)scanResults else emptyList()).distinctBy{it.first}}
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){revision++}
    val now by produceState(initialValue=SystemClock.elapsedRealtime()){while(true){value=SystemClock.elapsedRealtime();delay(1000)}}
    val c=MaterialTheme.colorScheme
    val style=LocalShellStyle.current
    val health=remember(state,now){state.health(now)}
    fun value(pid:Int):String{val parameter=obdParameters.first{it.pid==pid};val v=state.value(pid,now)?:return "—";val shown=if(parameter.unit=="ratio")String.format(java.util.Locale.getDefault(),"%.3f",v) else if(parameter.unit in listOf("V","g/s","L/h","%"))String.format(java.util.Locale.getDefault(),"%.1f",v) else v.toInt().toString();return "$shown ${parameter.unit}"}
    V4Backdrop(modifier.fillMaxSize().testTag(if(diagnostics)"v4-obd-diagnostics" else "v4-vehicle")){
        BoxWithConstraints(Modifier.fillMaxSize()){
        val columns=when{maxWidth<390.dp->2;maxWidth>=780.dp->4;else->3}
        LazyColumn(Modifier.fillMaxSize().padding(horizontal=8.dp).testTag("vehicle-layout-${style.name}"),verticalArrangement=Arrangement.spacedBy(8.dp)){
            item{
                val title=when{diagnostics&&style==ShellStyle.RETRO->"VEHICLE DIAGNOSTICS";diagnostics->"Vehicle diagnostics";style==ShellStyle.RETRO->"ENGINE";else->"Engine"}
                val status:@Composable (Modifier)->Unit={m->Column(m,verticalArrangement=Arrangement.spacedBy(2.dp)){
                    Text(title,style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold)
                    Text(state.detail,style=MaterialTheme.typography.bodyMedium,color=if(state.connected)c.primary else c.onSurfaceVariant)
                }}
                Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(4.dp)){
                    status(Modifier.fillMaxWidth())
                    if(!diagnostics)FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
                        LumaAction("Vehicle hub · fuel, parking & reminders",onAnalytics,primary=style==ShellStyle.EXPRESSIVE)
                        LumaAction("Diagnostics",onDiagnostics)
                    }
                    if(style==ShellStyle.RETRO)HorizontalDivider(color=c.primary.copy(alpha=.35f))
                }
            }
            if(!diagnostics)item{
                VehicleInstrumentOverview(state.value(0x0C,now)?.toFloat(),value(0x0C),value(0x0D),value(0x05))
            }
            if(state.connected||state.connecting)item{
                ObdLinkHealth(health,state.connected,state.fromPhone)
            }
            if(!state.connected){
                item{Text("Select a Classic or BLE ELM-compatible scanner. Turn ignition on while parked. Only read requests are sent.",Modifier.testTag("scanner-setup"),style=MaterialTheme.typography.bodyMedium)}
                item{FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    LumaChoice("Classic Bluetooth",!ble,{ble=false;peer=""},enabled=!state.connecting&&!scanning)
                    LumaChoice("BLE scanner",ble,{ble=true;peer=""},enabled=!state.connecting&&!scanning)
                }}
                item{FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    if(!PhoneLink.hasPermission(context)&&Build.VERSION.SDK_INT>=31)LumaAction("Allow nearby devices",{permission.launch(Manifest.permission.BLUETOOTH_CONNECT)})
                    LumaAction("Pair scanner",{runCatching{context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))}})
                    LumaAction("Refresh",{revision++})
                    if(ble)LumaAction(if(scanning)"Scanning…" else "Scan BLE adapters",{
                        if(!BleScanner.hasPermission(context)){
                            scanPermission.launch(if(Build.VERSION.SDK_INT>=31)arrayOf(Manifest.permission.BLUETOOTH_CONNECT,Manifest.permission.BLUETOOTH_SCAN)else arrayOf(Manifest.permission.ACCESS_FINE_LOCATION))
                            scanMessage="Allow permission, then scan again."
                        }else{
                            scanning=true;scanMessage=null
                            scope.launch{
                                try{scanResults=BleScanner.find(context);scanMessage=if(scanResults.isEmpty())"No recognized BLE serial adapter found. Try system pairing or check scanner power." else "${scanResults.size} candidate adapter(s). Select yours."}
                                catch(e:CancellationException){throw e}catch(e:Exception){scanMessage=e.message?.take(100)?:"BLE scan unavailable"}
                                finally{scanning=false}
                            }
                        }
                    },enabled=!scanning&&!state.connecting)
                    if(state.connecting)LumaAction("Cancel",ObdBridge::disconnect)
                }}
                item{FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){devices.forEach{(address,name)->LumaChoice(name,peer==address,{peer=address},enabled=!state.connecting&&!scanning)}};if(devices.isEmpty())Text(if(ble)"No listed BLE adapters. Scan or pair the scanner." else "No Android-visible paired devices.",style=MaterialTheme.typography.bodySmall)}
                item{scanMessage?.let{Text(it,style=MaterialTheme.typography.bodySmall)};LumaAction("Connect scanner",{ObdBridge.connect(context,peer,ble)},Modifier.fillMaxWidth(),enabled=peer.isNotBlank()&&!state.connecting&&!scanning,primary=true)}
            }else item{Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text("${obdParameters.count{it.pid in state.supported}} supported readings",Modifier.weight(1f),color=c.primary);if(state.fromPhone)Text("Disconnect on phone",style=MaterialTheme.typography.bodySmall) else LumaAction("Disconnect",ObdBridge::disconnect)}}
            item{Text(when{diagnostics&&style==ShellStyle.RETRO->"SUPPORTED PARAMETERS";diagnostics->"Supported parameters";style==ShellStyle.RETRO->"LIVE READINGS";else->"Live readings"},style=MaterialTheme.typography.titleLarge)}
            if(diagnostics){items(obdParameters,key={it.pid}){parameter->Row(Modifier.fillMaxWidth().heightIn(min=44.dp),verticalAlignment=Alignment.CenterVertically){Text(parameter.name,Modifier.weight(1f));val status=state.status(parameter.pid,now)
                Text(when(status){
                    ObdReadingStatus.LIVE->value(parameter.pid)
                    ObdReadingStatus.STALE->"Stale"
                    ObdReadingStatus.UNAVAILABLE->"Awaiting data"
                    ObdReadingStatus.NOT_SUPPORTED->"Not supported"
                    ObdReadingStatus.DISCONNECTED->"Not connected"
                },color=if(status==ObdReadingStatus.LIVE)c.primary else c.onSurfaceVariant)};HorizontalDivider(color=c.outlineVariant.copy(alpha=.35f))}}
            else{
                val remaining=obdParameters.filter{it.pid !in listOf(0x0C,0x0D,0x05)}
                if(style==ShellStyle.RETRO){
                    items(remaining,key={it.pid}){parameter->
                        Row(Modifier.fillMaxWidth().heightIn(min=48.dp).padding(horizontal=4.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                            Text(parameter.name.uppercase(),Modifier.weight(1.2f),style=MaterialTheme.typography.labelLarge,color=c.onSurfaceVariant)
                            Text(value(parameter.pid),Modifier.weight(.8f),style=MaterialTheme.typography.titleMedium,color=c.primary,textAlign=androidx.compose.ui.text.style.TextAlign.End)
                        }
                        HorizontalDivider(color=c.primary.copy(alpha=.22f))
                    }
                }else items(remaining.chunked(columns)){group->
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        group.forEach{parameter->
                            val metric:@Composable ()->Unit={V4Metric(value(parameter.pid),parameter.name,Modifier.fillMaxWidth().padding(10.dp))}
                            if(style==ShellStyle.EXPRESSIVE)SignatureSurface(Modifier.weight(1f).heightIn(min=80.dp)){metric()}
                            else Column(Modifier.weight(1f).heightIn(min=80.dp).background(c.primary.copy(alpha=.065f),MaterialTheme.shapes.medium)){metric()}
                        }
                        repeat(columns-group.size){Spacer(Modifier.weight(1f))}
                    }
                }
            }
            item{Text("Unsupported, stale and unavailable values are shown as —. BLE supports selected serial GATT profiles; exact adapter and manufacturer-specific PIDs require hardware validation.",style=MaterialTheme.typography.bodySmall,color=c.onSurfaceVariant)}
            item{Spacer(Modifier.height(8.dp))}
        }
        }
    }
}

@Composable private fun ObdLinkHealth(health:ObdHealth,connected:Boolean,fromPhone:Boolean){
    val c=MaterialTheme.colorScheme
    val style=LocalShellStyle.current
    val summary:@Composable ()->Unit={
        Column(Modifier.fillMaxWidth().padding(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text(if(!connected)"Checking scanner" else if(fromPhone)"Phone scanner relay" else "Direct scanner",style=MaterialTheme.typography.titleMedium)
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                if(style==ShellStyle.RETRO){
                    Text("${health.live}/${health.advertised} LIVE",Modifier.weight(1f),color=c.primary,style=MaterialTheme.typography.titleLarge)
                    Text("${health.stale} STALE · ${health.unavailable} WAITING",style=MaterialTheme.typography.labelMedium,color=c.onSurfaceVariant)
                }else{
                    V4Metric(health.live.toString(),"Fresh",Modifier.weight(1f))
                    V4Metric(health.stale.toString(),"Stale",Modifier.weight(1f))
                    V4Metric(health.unavailable.toString(),"Awaiting data",Modifier.weight(1f))
                }
            }
            Text(health.newestLiveAgeMs?.let{"Newest live reading ${it/1000}s ago · ${health.advertised} advertised parameters"}
                ?:"No fresh engine readings yet",color=c.onSurfaceVariant,style=MaterialTheme.typography.bodySmall)
        }
    }
    if(style==ShellStyle.EXPRESSIVE)LumaSurface(Modifier.fillMaxWidth(),useOptics=false){summary()}
    else if(style==ShellStyle.GLASS)Column(Modifier.fillMaxWidth().background(c.primary.copy(alpha=.07f),MaterialTheme.shapes.medium)){summary()}
    else Column(Modifier.fillMaxWidth()){summary();HorizontalDivider(color=c.primary.copy(alpha=.3f))}
}

/** Instrument readings stay ahead of setup; unavailable data never produces a synthetic gauge. */
@Composable private fun VehicleInstrumentOverview(rpm:Float?,engine:String,speed:String,coolant:String){
    val style=LocalShellStyle.current
    val c=MaterialTheme.colorScheme
    val engineReadout:@Composable (Modifier)->Unit={m->
        V4Metric(engine,if(style==ShellStyle.RETRO)"ENGINE RPM" else "Engine speed",m.testTag("vehicle-rpm"))
    }
    val speedReadout:@Composable (Modifier)->Unit={m->V4Metric(speed,if(style==ShellStyle.RETRO)"ROAD SPEED" else "Vehicle speed",m.testTag("vehicle-speed"))}
    val coolantReadout:@Composable (Modifier)->Unit={m->V4Metric(coolant,if(style==ShellStyle.RETRO)"COOLANT" else "Coolant",m.testTag("vehicle-coolant"))}
    BoxWithConstraints(Modifier.fillMaxWidth().testTag("engine-overview-${style.name}")){
        val wide=maxWidth>=600.dp
        when(style){
            ShellStyle.RETRO->Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp)){
                HorizontalDivider(color=c.primary.copy(alpha=.4f))
                Row(Modifier.fillMaxWidth().padding(vertical=8.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    engineReadout(Modifier.weight(1.2f));speedReadout(Modifier.weight(1f));coolantReadout(Modifier.weight(1f))
                }
                HorizontalDivider(color=c.primary.copy(alpha=.4f))
            }
            ShellStyle.EXPRESSIVE->{
                if(wide)Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically){
                    LumaSurface(Modifier.weight(1.3f),useOptics=false){engineReadout(Modifier.fillMaxWidth().padding(16.dp))}
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(12.dp)){
                        speedReadout(Modifier.fillMaxWidth());coolantReadout(Modifier.fillMaxWidth())
                    }
                }else Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp)){
                    LumaSurface(Modifier.fillMaxWidth(),useOptics=false){engineReadout(Modifier.fillMaxWidth().padding(12.dp))}
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){speedReadout(Modifier.weight(1f));coolantReadout(Modifier.weight(1f))}
                }
            }
            ShellStyle.GLASS->LumaSurface(Modifier.fillMaxWidth(),useOptics=false){
                val hero:@Composable (Modifier)->Unit={m->Column(m,horizontalAlignment=Alignment.CenterHorizontally){
                    if(rpm!=null)V4Gauge(rpm,8000f,"RPM",Modifier.fillMaxWidth().height(100.dp))
                    engineReadout(Modifier.fillMaxWidth())
                }}
                if(wide)Row(Modifier.fillMaxWidth().padding(12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(16.dp)){
                    hero(Modifier.weight(1.3f));Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(8.dp)){speedReadout(Modifier.fillMaxWidth());HorizontalDivider(color=c.onSurface.copy(alpha=.12f));coolantReadout(Modifier.fillMaxWidth())}
                }else Column(Modifier.fillMaxWidth().padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                    hero(Modifier.fillMaxWidth());HorizontalDivider(color=c.onSurface.copy(alpha=.12f));Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){speedReadout(Modifier.weight(1f));coolantReadout(Modifier.weight(1f))}
                }
            }
        }
    }
}
