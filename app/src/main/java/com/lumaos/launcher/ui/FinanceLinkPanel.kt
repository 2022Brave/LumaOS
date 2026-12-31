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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date
import java.util.Locale

private enum class FuelStoreOperation { CLEAR_PEER, ADOPT_LEGACY, CLEAR_LEGACY }
private data class FuelStoreConfirmation(val operation:FuelStoreOperation,val peer:CarPeer?=null)

@OptIn(ExperimentalLayoutApi::class)
@Composable fun FinanceLinkPanel(onUsePayment:(FuelPayment)->Unit){
    val context=LocalContext.current
    val state by FinanceLink.state.collectAsStateWithLifecycle()
    var peer by remember{mutableStateOf("")}
    var revision by remember{mutableIntStateOf(0)}
    var error by remember{mutableStateOf("")}
    val scope=rememberCoroutineScope()
    var confirmation by remember{mutableStateOf<FuelStoreConfirmation?>(null)}
    var storeBusy by remember{mutableStateOf(false)}
    var notice by remember{mutableStateOf("")}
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
    // The active session's bound peer owns the snapshot. Never display a previous
    // peer's result while the new selection is being loaded.
    val address=if(state.running)state.peerAddress else peer
    val selected=peers.firstOrNull{it.address==address}?.takeIf{CarPeers.permitted(context)}
    val selectedAddress=selected?.address
    val stored by key(selectedAddress,revision){
        produceState<Result<SyncedFuel?>>(Result.success(null),state.lastSync){
            value=if(selectedAddress==null)Result.success(null) else
                withContext(Dispatchers.IO){runCatching{store.load(selectedAddress)}}
        }
    }
    val legacyAvailable by produceState(false,revision){
        value=withContext(Dispatchers.IO){store.legacyPresent()}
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
                peers.forEach{p->LumaChoice(p.name,peer==p.address,{peer=p.address;expand=false;limit=20;notice=""},enabled=!storeBusy)}
            }
            FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                LumaAction("Pair phone",{runCatching{context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))}})
                LumaAction("Refresh",{revision++})
                LumaAction("Start LumaFIN sync",{error=if(FinanceLink.start(context,peer))"" else "Could not start sync"},enabled=!storeBusy&&CarPeers.permitted(context)&&peers.any{it.address==peer},primary=true)
            }
        }else{
            selected?.let{Text("Selected phone: "+it.name,style=MaterialTheme.typography.labelLarge)}
            state.code?.let{Text("Pairing code $it",style=MaterialTheme.typography.headlineMedium)}
            LumaAction("Stop LumaFIN sync",{FinanceLink.stop(context)},primary=true)
        }
        if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error)
        if(notice.isNotBlank())Text(notice,style=MaterialTheme.typography.bodySmall)
        if(selected==null)Text("Select a paired phone to view its stored fuel payments.",style=MaterialTheme.typography.bodySmall)
        if(stored.isFailure)Text("Could not open this phone's stored fuel payments. Restore the connection or explicitly clear the damaged copy.",color=MaterialTheme.colorScheme.error)
        if(data!=null){
            val batch=data.batch
            Text("${selected?.name.orEmpty()} · encrypted local snapshot",style=MaterialTheme.typography.labelLarge)
            data.receivedAt?.let{Text("Last local save: "+DateFormat.getDateTimeInstance().format(Date(it)),style=MaterialTheme.typography.bodySmall)}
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
        }
        if(!state.running&&selected!=null&&(data!=null||stored.isFailure)){
            LumaAction("Clear this phone's synced payments",{confirmation=FuelStoreConfirmation(FuelStoreOperation.CLEAR_PEER,selected)},enabled=!storeBusy)
        }
        if(!state.running&&legacyAvailable){
            HorizontalDivider()
            Text("Unassigned older fuel snapshot",style=MaterialTheme.typography.titleMedium)
            Text("An earlier test build did not record which phone sent these payments. The encrypted copy has been kept separate. Assign only if you know its source, or resync from the correct phone.",style=MaterialTheme.typography.bodySmall)
            if(selected!=null)LumaAction("Assign older snapshot to selected phone",{
                confirmation=FuelStoreConfirmation(FuelStoreOperation.ADOPT_LEGACY,selected)
            },enabled=!storeBusy)
            LumaAction("Clear unassigned snapshot",{confirmation=FuelStoreConfirmation(FuelStoreOperation.CLEAR_LEGACY)},enabled=!storeBusy)
        }
    }
    confirmation?.let{action->
        val name=action.peer?.name.orEmpty()
        val title=when(action.operation){
            FuelStoreOperation.CLEAR_PEER->"Clear $name's imported fuel?"
            FuelStoreOperation.ADOPT_LEGACY->"Assign older snapshot to $name?"
            FuelStoreOperation.CLEAR_LEGACY->"Clear unassigned fuel snapshot?"
        }
        val detail=if(action.operation==FuelStoreOperation.ADOPT_LEGACY)
            "Only continue if this phone originally sent the payments. A different existing snapshot will not be overwritten. Manual refuels and the LumaFIN ledger are unchanged."
        else "This clears only the selected encrypted local copy. Manual refuels and the LumaFIN ledger are unchanged."
        AlertDialog(onDismissRequest={confirmation=null},title={Text(title)},text={Text(detail)},
            confirmButton={TextButton(onClick={
                confirmation=null;storeBusy=true;notice=""
                scope.launch{
                    val result=withContext(Dispatchers.IO){runCatching{
                        check(!FinanceLink.state.value.running)
                        if(action.peer!=null)check(CarPeers.list(context).any{it.address==action.peer.address})
                        when(action.operation){
                            FuelStoreOperation.CLEAR_PEER->{store.clear(requireNotNull(action.peer).address);"Selected phone's snapshot cleared."}
                            FuelStoreOperation.CLEAR_LEGACY->{store.clearLegacy();"Unassigned snapshot cleared."}
                            FuelStoreOperation.ADOPT_LEGACY->if(store.adoptLegacy(requireNotNull(action.peer).address))
                                "Older snapshot assigned and verified." else "Could not assign without replacing different data; older snapshot preserved."
                        }
                    }}
                    notice=result.getOrDefault("Could not complete the operation. Check pairing and stored data.")
                    storeBusy=false;expand=false;limit=20;revision++
                }
            }){Text(if(action.operation==FuelStoreOperation.ADOPT_LEGACY)"Assign" else "Clear")}},
            dismissButton={TextButton(onClick={confirmation=null}){Text("Cancel")}})
    }
}
