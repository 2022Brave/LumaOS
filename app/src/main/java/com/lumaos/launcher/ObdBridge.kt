package com.lumaos.launcher

import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.content.Context
import android.os.SystemClock
import com.lumaos.launcher.core.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** User-selected paired Bluetooth Classic ELM-compatible adapter; never sends ECU writes or code clears. */
data class ObdState(val connecting:Boolean=false,val connected:Boolean=false,val detail:String="No scanner connected",val supported:Set<Int> = emptySet(),val readings:Map<Int,ObdReading> = emptyMap(),val fromPhone:Boolean=false) {
    fun value(pid:Int,now:Long=SystemClock.elapsedRealtime()):Float?=if(connected)freshObd(readings[pid],now,obdMaxAge(pid))else null
}
object ObdBridge {
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.IO)
    private val _state=MutableStateFlow(ObdState())
    val localState=_state.asStateFlow()
    private val shown=MutableStateFlow(ObdState())
    val state=shown.asStateFlow()
    private var phoneState:ObdState?=null
    private fun refreshShown(){val direct=_state.value;shown.value=if(direct.connected||direct.connecting)direct else phoneState?:direct}
    private fun local(value:ObdState){_state.value=value;refreshShown()}
    @Synchronized fun phoneSnapshot(value:ObdState?){phoneState=value;refreshShown()}

    @Volatile private var transport:ElmTransport?=null
    @Volatile private var generation=0L
    private var job:Job?=null
    @Synchronized fun disconnect(){generation++;job?.cancel();job=null;runCatching{transport?.close()};transport=null;local(ObdState())}
    @SuppressLint("MissingPermission") @Synchronized fun connect(context:Context,address:String,ble:Boolean=false){
        disconnect();val c=context.applicationContext
        if(!PhoneLink.hasPermission(c)){local(ObdState(detail="Nearby devices permission required"));return}
        val token=++generation
        local(ObdState(connecting=true,detail=if(ble)"Connecting to BLE scanner…" else "Connecting to paired scanner…"))
        job=scope.launch{
            var s:ElmTransport?=null
            fun publish(value:ObdState){synchronized(this@ObdBridge){if(generation==token)local(value)}}
            try{
                val manager=c.getSystemService(BluetoothManager::class.java)?:error("Bluetooth unavailable")
                val adapter=manager.adapter?:error("Bluetooth unavailable")
                val device=if(ble)adapter.getRemoteDevice(address) else adapter.bondedDevices.firstOrNull{it.address==address}?:error("Scanner is not paired")
                val link:ElmTransport=if(ble)BleElmTransport(c,device) else ClassicElmTransport(device)
                s=link
                synchronized(this@ObdBridge){if(generation!=token){link.close();return@launch};transport=link}
                link.open()
                suspend fun command(cmd:String,limit:Long=4000L)=link.command(cmd,limit)
                command("ATZ",6000);command("ATE0");command("ATL0");command("ATS0");command("ATH0");command("ATSP0")
                val supported=mutableSetOf<Int>()
                for(base in listOf(0,32,64,96)){
                    val chunk=obdSupported(command("01%02X".format(java.util.Locale.ROOT,base),8000),base)
                    if(chunk==null){if(base==0)error("No OBD-II response; check ignition and adapter");break}
                    supported.addAll(chunk);if(base+32 !in chunk)break
                }
                val polling=obdParameters.filter{it.pid in supported}
                val read=mutableMapOf<Int,ObdReading>()
                publish(ObdState(connected=true,detail=if(ble)"Read-only BLE OBD-II connected" else "Read-only OBD-II connected",supported=supported.toSet()))
                if(polling.isEmpty())error("No supported live parameters")
                // One request at a time, bounded rate. RPM/speed are polled more frequently.
                val priority=polling.filter{it.pid in fastObdPids};val others=polling.filterNot{it in priority};var index=0
                while(isActive){
                    val cycle=priority+if(others.isNotEmpty())List(minOf(2,others.size)){others[(index++ and Int.MAX_VALUE)%others.size]}else emptyList()
                    for(parameter in cycle){
                        val value=obdValue(command("01%02X".format(java.util.Locale.ROOT,parameter.pid)),parameter)
                        if(value!=null)read[parameter.pid]=ObdReading(value,SystemClock.elapsedRealtime())else read.remove(parameter.pid)
                        publish(ObdState(connected=true,detail=if(ble)"Read-only BLE OBD-II connected" else "Read-only OBD-II connected",supported=supported.toSet(),readings=read.toMap()))
                        delay(120)
                    }
                }
            }catch(cancel:CancellationException){throw cancel}catch(e:Exception){publish(ObdState(detail=e.message?.take(120)?:"Scanner connection failed"))}
            finally{runCatching{s?.close()};synchronized(this@ObdBridge){if(generation==token){transport=null;if(_state.value.connected||_state.value.connecting)local(ObdState(detail="Scanner disconnected"))}}}
        }
    }
}
