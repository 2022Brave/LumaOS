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
import com.luma.shared.carlink.CarPeers
import com.lumaos.launcher.FinanceLink
import com.lumaos.launcher.FinanceFuelStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun FinanceLinkPanel(){
    val context=LocalContext.current
    val state by FinanceLink.state.collectAsStateWithLifecycle()
    val scope=rememberCoroutineScope()
    var revision by remember{mutableIntStateOf(0)}
    val peers=remember(revision){CarPeers.list(context)}
    var selected by remember{mutableStateOf("")}
    var message by remember{mutableStateOf("")}
    var confirmClear by remember{mutableStateOf(false)}
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){revision++}
    Card(Modifier.fillMaxWidth()){
        Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text("LumaFIN car sync",style=MaterialTheme.typography.titleLarge)
            Text("Park before pairing. Share read-only OBD data; fuel purchases are imported only when enabled on your phone.",style=MaterialTheme.typography.bodySmall)
            if(!state.running){
                FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    if(Build.VERSION.SDK_INT>=31&&!CarPeers.permitted(context))Button(onClick={permission.launch(Manifest.permission.BLUETOOTH_CONNECT)}){Text("Allow Bluetooth")}
                    OutlinedButton(onClick={runCatching{context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))}}){Text("Pair phone")}
                    OutlinedButton(onClick={revision++}){Text("Refresh")}
                }
                FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    peers.forEach{p->FilterChip(selected=selected==p.address,onClick={selected=p.address},label={Text(p.name)})}
                }
                if(peers.isEmpty())Text("No paired devices available.")
                Button(onClick={message=if(FinanceLink.start(context,selected))"" else "Could not open the listening window."},enabled=peers.any{it.address==selected},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text("Start LumaFIN receiver")}
                if(selected.isNotBlank())Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    OutlinedButton(onClick={
                        val address=selected
                        scope.launch{
                            val result=withContext(Dispatchers.IO){runCatching{FinanceFuelStore.read(context,address)}}
                            message=result.fold({b->if(b==null)"No imported fuel snapshot for this phone." else String.format(Locale.ROOT,"%d/%d fuel payments · ₹%.2f net (separate from refuels)",b.payments.size,b.totalCount,b.payments.sumOf{it.netMinor}/100.0)},{"Stored snapshot unavailable; clear explicitly to reset."})
                        }
                    }){Text("View stored fuel")}
                    TextButton(onClick={confirmClear=true}){Text("Clear imported fuel")}
                }
            }else{
                if(state.code.isNotEmpty()&&!state.connected){
                    Text("Enter this code in LumaFIN",style=MaterialTheme.typography.bodyMedium)
                    Text(state.code,style=MaterialTheme.typography.headlineLarge,color=MaterialTheme.colorScheme.primary)
                }
                Button(onClick={FinanceLink.stop(context)},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text("Stop sync")}
            }
            Text(state.detail)
            if(state.connected)Text("${state.replies} replies · ${state.freshReadings} fresh readings")
            if(state.connected&&state.freshReadings==0)Text("Connected to phone, but no current scanner readings. Check OBD connection and supported PIDs.")
            if(state.running&&state.saved!=null&&state.total!=null&&state.netMinor!=null)Text(String.format(Locale.ROOT,"Imported %d/%d fuel payments · ₹%.2f net",state.saved,state.total,state.netMinor!!/100.0))
            if(message.isNotBlank())Text(message,style=MaterialTheme.typography.bodySmall)
        }
    }
    if(confirmClear)AlertDialog(onDismissRequest={confirmClear=false},title={Text("Clear this phone's imported fuel snapshot?")},text={Text("Your LumaFIN ledger and LumaOS manual refuels are not changed.")},
        confirmButton={TextButton(onClick={confirmClear=false;val address=selected;scope.launch{message=withContext(Dispatchers.IO){runCatching{FinanceFuelStore.clear(context,address); "Imported fuel cleared."}.getOrDefault("Could not clear imported fuel.")}}}){Text("Clear")}},
        dismissButton={TextButton(onClick={confirmClear=false}){Text("Cancel")}})
}
