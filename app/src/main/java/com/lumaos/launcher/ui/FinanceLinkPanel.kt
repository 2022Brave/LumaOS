package com.lumaos.launcher.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.luma.shared.carlink.*
import com.lumaos.launcher.FinanceLink
import com.lumaos.launcher.data.FinanceFuelStore
import com.lumaos.launcher.data.SyncedFuel
import com.lumaos.launcher.ui.design.LumaAction
import com.lumaos.launcher.ui.design.LumaChoice
import com.lumaos.launcher.ui.design.LumaSurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable fun FinanceLinkPanel(onUsePayment:(FuelPayment)->Unit){
    val context=LocalContext.current
    val state by FinanceLink.state.collectAsStateWithLifecycle()
    var peer by remember{mutableStateOf("")}
    var revision by remember{mutableIntStateOf(0)}
    var error by remember{mutableStateOf("")}
    var expand by remember{mutableStateOf(false)}
    var limit by remember{mutableIntStateOf(20)}
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle){
        val observer=LifecycleEventObserver{_,event->if(event==Lifecycle.Event.ON_RESUME)revision++}
        lifecycle.addObserver(observer);onDispose{lifecycle.removeObserver(observer)}
    }
    val peers=remember(revision){CarPeers.list(context)}
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){granted->
        revision++;error=if(granted)"" else "Allow Nearby devices in app permissions to connect."
    }
    val store=remember(context){FinanceFuelStore(context)}
    val stored by produceState<Result<SyncedFuel?>>(Result.success(null),state.lastSync,revision){
        value=withContext(Dispatchers.IO){runCatching{store.load()}}
    }
    val data=stored.getOrNull()
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text("LumaFIN · fuel & trip sync",style=MaterialTheme.typography.titleLarge)
        Text(state.detail,color=MaterialTheme.colorScheme.primary)
        if(state.obdReplies>0L){
            val details:@Composable ()->Unit={
                Column(Modifier.fillMaxWidth().padding(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                    Text(if(state.connected)"Live exchange diagnostics" else "Last exchange (historical)",style=MaterialTheme.typography.titleMedium)
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        V4Metric(state.obdReplies.toString(),"OBD replies sent",Modifier.weight(1f))
                        V4Metric(state.fuelSnapshots.toString(),"Fuel snapshots saved",Modifier.weight(1f))
                    }
                    Text("${state.lastObdSource} · ${state.lastFreshPidCount} fresh parameters in last reply",style=MaterialTheme.typography.bodyMedium)
                    Text("Last reply: ${DateFormat.getTimeInstance().format(Date(state.lastObdReplyAt))}. Check LumaFIN to verify receipt.",style=MaterialTheme.typography.bodySmall)
                    if(state.lastFreshPidCount==0)Text("No fresh engine values in the last reply; verify the scanner and ignition.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if(LocalShellStyle.current==ShellStyle.EXPRESSIVE)LumaSurface(Modifier.fillMaxWidth(),useOptics=false){details()}
            else details()
        }
        if(!state.running){
            Text("While parked, choose your paired phone. Enter the displayed code in LumaFIN. If the connection drops, the active session retries for up to 10 minutes. Only confirmed INR fuel payments and read-only OBD readings are shared.")
            if(!CarPeers.permitted(context)&&Build.VERSION.SDK_INT>=31)LumaAction("Allow Nearby devices",{permission.launch(Manifest.permission.BLUETOOTH_CONNECT)})
            FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                peers.forEach{p->LumaChoice(p.name,peer==p.address,{peer=p.address})}
            }
            FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                LumaAction("Pair phone",{runCatching{context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))}})
                LumaAction("Refresh",{revision++})
                LumaAction("Start LumaFIN sync",{error=if(FinanceLink.start(context,peer))"" else "Could not start sync"},enabled=CarPeers.permitted(context)&&peers.any{it.address==peer},primary=true)
            }
        }else{
            state.code?.let{Text("Pairing code $it",style=MaterialTheme.typography.headlineMedium)}
            LumaAction("Stop LumaFIN sync",{FinanceLink.stop(context)},primary=true)
        }
        if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error)
        if(stored.isFailure)Text("Could not open stored fuel payments.",color=MaterialTheme.colorScheme.error)
        if(data!=null){
            val batch=data.batch
            Text(java.text.DateFormat.getDateTimeInstance().format(Date(data.receivedAt)),style=MaterialTheme.typography.bodySmall)
            Text(String.format(Locale.getDefault(),"₹%.2f · %d synced fuel payments",batch.payments.sumOf{it.netMinor}/100.0,batch.payments.size),style=MaterialTheme.typography.headlineSmall)
            if(batch.truncated)Text("Latest ${batch.payments.size} of ${batch.totalCount}; total covers this snapshot only.")
            Text("Link an existing refuel or enter actual litres and odometer. Payment amounts alone cannot calculate mileage.",style=MaterialTheme.typography.bodySmall)
            LumaAction(if(expand)"Hide fuel payments" else "View fuel payments",{expand=!expand})
            if(expand)batch.payments.sortedByDescending{it.atMs}.take(limit).forEach{p->
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                    Column(Modifier.weight(1f)){
                        Text(String.format(Locale.getDefault(),"₹%.2f",p.netMinor/100.0))
                        Text(DateFormat.getDateInstance().format(Date(p.atMs)),style=MaterialTheme.typography.bodySmall)
                    }
                    LumaAction(if(p.netMinor>0)"Use for refuel" else "Review refund",{onUsePayment(p)})
                }
            }
            if(expand&&batch.payments.size>limit)LumaAction("Show more payments",{limit=(limit+20).coerceAtMost(batch.payments.size)})
            if(!state.running)TextButton(onClick={runCatching{store.clear()}.onSuccess{revision++}}){Text("Clear synced payments")}
        }
    }
}
