package com.lumaos.launcher

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.lumaos.launcher.core.JourneyMeter
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** Explicit, foreground-initiated trip recording and one-shot paired-device export.
 * Never exports raw location, VIN, communications, or live OBD data. */
object LumaFinExport {
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
    private val _status=MutableStateFlow("No active recording")
    val status=_status.asStateFlow()
    private val _recording=MutableStateFlow(false)
    val recording=_recording.asStateFlow()
    private var meter:JourneyMeter?=null
    private var capture:Job?=null
    private var startWall=0L
    private var startMono=0L
    private var label=""
    private fun prefs(c:Context)=c.getSharedPreferences("lumafin_vehicle_v1", Context.MODE_PRIVATE)
    fun trips(c:Context):JSONArray=JSONArray(prefs(c).getString("completed","[]")!!)
    fun start(name:String){
        if(_recording.value)return
        if(!ObdBridge.localState.value.connected){_status.value="Connect the local OBD scanner first.";return}
        startMono=SystemClock.elapsedRealtime();startWall=System.currentTimeMillis();label=name.trim().take(120)
        val active=JourneyMeter(startMono)
        meter=active;_recording.value=true;_status.value="Recording measured OBD speed and fuel rate (if supported)."
        capture=scope.launch {
            ObdBridge.localState.collect { state ->
                if(state.connected){
                    state.readings[0x0D]?.let{active.speed(it.observedMs,it.value.toDouble())}
                    state.readings[0x5E]?.let{active.fuel(it.observedMs,it.value.toDouble())}
                }
            }
        }
    }
    fun stop(c:Context){
        val active=meter?:return
        capture?.cancel();capture=null;meter=null;_recording.value=false
        val now=SystemClock.elapsedRealtime()
        val result=active.finish(now)
        if(result==null){_status.value="Journey not saved: OBD speed coverage was incomplete. No distance was guessed.";return}
        if(now-startMono>31L*86400000L||result.distanceMetres !in 0..100000000L ||
            (result.fuelMillilitres!=null && result.fuelMillilitres !in 0..10000000L)){
            _status.value="Journey exceeds exchange bounds.";return
        }
        val rows=trips(c)
        if(rows.length()>=500){_status.value="Trip archive is full. Export existing journeys before recording more.";return}
        rows.put(JSONObject().apply{
            put("id",UUID.randomUUID().toString());put("startedAt",startWall);put("endedAt",startWall+now-startMono)
            put("distanceMetres",result.distanceMetres);put("fuelMillilitres",result.fuelMillilitres?:JSONObject.NULL)
            put("label",label);put("source","LumaOS")
        })
        if(prefs(c).edit().putString("completed",rows.toString()).commit())
            _status.value="Journey saved. "+if(result.fuelMillilitres==null)"Fuel rate incomplete; fuel unknown." else "Measured fuel integrated."
        else _status.value="Could not save journey."
    }
    data class Peer(val name:String,val address:String)
    fun permitted(c:Context)=Build.VERSION.SDK_INT<31||c.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)==PackageManager.PERMISSION_GRANTED
    @SuppressLint("MissingPermission")
    fun peers(c:Context):List<Peer> {
        if(!permitted(c))return emptyList()
        val a=c.getSystemService(BluetoothManager::class.java)?.adapter?:return emptyList()
        if(!a.isEnabled)return emptyList()
        return a.bondedDevices.map{Peer(it.name?:"Paired device",it.address)}.sortedBy{it.name}
    }
    @SuppressLint("MissingPermission")
    suspend fun share(c:Context,peer:Peer):Int=withContext(Dispatchers.IO){
        val a=requireNotNull(c.getSystemService(BluetoothManager::class.java)?.adapter)
        require(a.bondedDevices.any{it.address==peer.address})
        val rows=trips(c)
        val payload=JSONObject().put("protocol","lumafin.vehicle").put("version",1).put("trips",rows)
            .toString().toByteArray(Charsets.UTF_8)
        require(payload.size in 1..262144)
        val server=a.listenUsingRfcommWithServiceRecord("LumaFIN vehicle export",UUID.fromString("f6540d4e-12de-4c87-8d70-b6e33a09f741"))
        try {
            server.accept(90000).use{socket->
                require(socket.remoteDevice.address==peer.address){"Unexpected peer"}
                val timer=Executors.newSingleThreadScheduledExecutor()
                val timeout=timer.schedule({runCatching{socket.close()}},10,TimeUnit.SECONDS)
                try{
                    val command=ByteArray(10)
                    DataInputStream(socket.inputStream).readFully(command)
                    require(String(command,Charsets.US_ASCII)=="LUMAFIN/1\n")
                    DataOutputStream(socket.outputStream).apply{writeInt(payload.size);write(payload);flush()}
                }finally{timeout.cancel(false);timer.shutdownNow()}
            }
            rows.length()
        }finally{runCatching{server.close()}}
    }
}

@Composable fun LumaFinExportPanel(){
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    val status by LumaFinExport.status.collectAsState()
    val recording by LumaFinExport.recording.collectAsState()
    var label by remember{mutableStateOf("")}
    var peers by remember{mutableStateOf(runCatching{LumaFinExport.peers(context)}.getOrDefault(emptyList()))}
    var selected by remember{mutableStateOf<LumaFinExport.Peer?>(null)}
    var expanded by remember{mutableStateOf(false)}
    var sharing by remember{mutableStateOf(false)}
    var message by remember{mutableStateOf("")}
    var permitted by remember{mutableStateOf(LumaFinExport.permitted(context))}
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){
        permitted=LumaFinExport.permitted(context)
        peers=runCatching{LumaFinExport.peers(context)}.getOrDefault(emptyList())
    }
    Card(Modifier.fillMaxWidth()){
        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text("LumaFIN trip sync",style=MaterialTheme.typography.titleLarge)
            Text("Record a completed OBD journey. Start and stop while parked; keep LumaOS running. Only actual sampled distance and available fuel-rate data are exported.")
            OutlinedTextField(label,{label=it.take(120)},label={Text("Ledger trip name (optional)")},enabled=!recording,modifier=Modifier.fillMaxWidth())
            Button(onClick={if(recording)LumaFinExport.stop(context)else LumaFinExport.start(label)},modifier=Modifier.fillMaxWidth()){
                Text(if(recording)"Finish journey"else"Start OBD journey")
            }
            Text(status,style=MaterialTheme.typography.bodySmall)
            Text("${runCatching{LumaFinExport.trips(context).length()}.getOrDefault(0)} completed journeys")
            if(!permitted)OutlinedButton(onClick={if(Build.VERSION.SDK_INT>=31)permission.launch(Manifest.permission.BLUETOOTH_CONNECT)}){Text("Allow nearby devices")}
            else{
                OutlinedButton(onClick={peers=runCatching{LumaFinExport.peers(context)}.getOrDefault(emptyList());selected=null},enabled=!sharing){Text("Refresh paired phones")}
                Box{
                    OutlinedButton(onClick={expanded=true},enabled=!sharing){Text(selected?.name?:"Select your paired LumaFIN phone")}
                    DropdownMenu(expanded,{expanded=false}){
                        peers.forEach{p->DropdownMenuItem(text={Text(p.name)},onClick={selected=p;expanded=false})}
                    }
                }
                Button(enabled=selected!=null&&!sharing,onClick={
                    val peer=selected?:return@Button
                    sharing=true;message="Open LumaFIN > Vehicle > Fetch trips within 90 seconds."
                    scope.launch{
                        try{val n=LumaFinExport.share(context,peer);message="Sent $n completed journeys."}
                        catch(e:CancellationException){throw e}
                        catch(e:Exception){message="Sync did not complete; verify Bluetooth pairing and retry."}
                        finally{sharing=false}
                    }
                }){Text(if(sharing)"Waiting for phone…"else"Share trips for 90 seconds")}
            }
            if(message.isNotBlank())Text(message)
        }
    }
}
