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
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable fun V4Vehicle(onDiagnostics:()->Unit,diagnostics:Boolean=false,modifier:Modifier=Modifier,onAnalytics:()->Unit={}){
    val context=LocalContext.current
    val state by ObdBridge.state.collectAsStateWithLifecycle()
    var revision by remember{mutableIntStateOf(0)}
    var peer by remember{mutableStateOf("")}
    val devices=remember(revision){PhoneLink.devices(context)}
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){revision++}
    val now by produceState(initialValue=SystemClock.elapsedRealtime()){while(true){value=SystemClock.elapsedRealtime();delay(1000)}}
    val c=MaterialTheme.colorScheme
    fun value(pid:Int):String{val parameter=obdParameters.first{it.pid==pid};val v=state.value(pid,now)?:return "—";val shown=if(parameter.unit in listOf("V","g/s","L/h","%"))String.format(java.util.Locale.getDefault(),"%.1f",v) else v.toInt().toString();return "$shown ${parameter.unit}"}
    V4Backdrop(modifier.fillMaxSize().testTag(if(diagnostics)"v4-obd-diagnostics" else "v4-vehicle")){
        LazyColumn(Modifier.fillMaxSize().padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(16.dp)){
            item{Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(if(diagnostics)"Vehicle diagnostics" else "Engine",style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold);Text(state.detail,style=MaterialTheme.typography.bodyMedium,color=if(state.connected)c.primary else c.onSurfaceVariant)};if(!diagnostics)FilledTonalButton(onClick=onDiagnostics,modifier=Modifier.heightIn(min=48.dp)){Text("Diagnostics")}}}
            if(!diagnostics)item{Button(onClick=onAnalytics,modifier=Modifier.fillMaxWidth().heightIn(min=56.dp)){Text("Vehicle hub · fuel, parking & reminders")}}
            if(!state.connected){
                item{Text("Connect a paired Bluetooth Classic ELM-compatible OBD-II scanner. Turn ignition on while parked. Only read requests are sent.",style=MaterialTheme.typography.bodyMedium)}
                item{FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    if(!PhoneLink.hasPermission(context)&&Build.VERSION.SDK_INT>=31)Button(onClick={permission.launch(Manifest.permission.BLUETOOTH_CONNECT)}){Text("Allow nearby devices")}
                    OutlinedButton(onClick={runCatching{context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))}}){Text("Pair scanner")}
                    OutlinedButton(onClick={revision++}){Text("Refresh")}
                    if(state.connecting)TextButton(onClick=ObdBridge::disconnect){Text("Cancel")}
                }}
                item{FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){devices.forEach{(address,name)->FilterChip(selected=peer==address,onClick={peer=address},label={Text(name)},enabled=!state.connecting)}};if(devices.isEmpty())Text("No Android-visible paired devices.",style=MaterialTheme.typography.bodySmall)}
                item{Button(onClick={ObdBridge.connect(context,peer)},enabled=peer.isNotBlank()&&!state.connecting,modifier=Modifier.fillMaxWidth().heightIn(min=56.dp)){Text("Connect scanner")}}
            }else item{Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text("${obdParameters.count{it.pid in state.supported}} supported readings",Modifier.weight(1f),color=c.primary);TextButton(onClick=ObdBridge::disconnect){Text("Disconnect")}}}
            if(!diagnostics){item{Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(24.dp)){Column(Modifier.weight(1f)){Text(value(0x0C),style=MaterialTheme.typography.displayMedium,fontWeight=FontWeight.Bold,color=c.primary,maxLines=1);Text("Engine speed")};Column(Modifier.weight(1f)){Text(value(0x0D),style=MaterialTheme.typography.displayMedium,fontWeight=FontWeight.Bold,maxLines=1);Text("Vehicle speed")}}}}
            item{Text(if(diagnostics)"Supported parameters" else "Live readings",style=MaterialTheme.typography.titleLarge)}
            if(diagnostics){items(obdParameters,key={it.pid}){parameter->Row(Modifier.fillMaxWidth().heightIn(min=44.dp),verticalAlignment=Alignment.CenterVertically){Text(parameter.name,Modifier.weight(1f));Text(if(!state.connected)"Not connected" else if(parameter.pid !in state.supported)"Not supported" else value(parameter.pid),color=c.onSurfaceVariant)};HorizontalDivider(color=c.outlineVariant.copy(alpha=.35f))}}
            else {items(obdParameters.filter{it.pid !in listOf(0x0C,0x0D)}.chunked(3)){group->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)){group.forEach{p->Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)){Text(value(p.pid),style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.SemiBold,color=c.primary,maxLines=1);Text(p.name,style=MaterialTheme.typography.bodySmall)}};repeat(3-group.size){Spacer(Modifier.weight(1f))}}}}
            item{Text("Unsupported, stale and unavailable values are shown as —. Manufacturer-specific diagnostics and BLE adapters require separate validation.",style=MaterialTheme.typography.bodySmall,color=c.onSurfaceVariant)}
            item{Spacer(Modifier.height(8.dp))}
        }
    }
}
