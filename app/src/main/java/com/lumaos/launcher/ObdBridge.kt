package com.lumaos.launcher

import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.content.Context
import android.os.SystemClock
import com.lumaos.launcher.core.*
import com.luma.shared.carlink.CarRetryWindow
import com.luma.shared.carlink.carRetryDelay
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** User-selected paired Bluetooth Classic ELM-compatible adapter; never sends ECU writes or code clears. */
data class ObdState(val connecting:Boolean=false,val connected:Boolean=false,val detail:String="No scanner connected",val supported:Set<Int> = emptySet(),val readings:Map<Int,ObdReading> = emptyMap(),val fromPhone:Boolean=false) {
    fun value(pid:Int,now:Long=SystemClock.elapsedRealtime()):Float?=
        if(status(pid,now)==ObdReadingStatus.LIVE)readings[pid]?.value else null
    fun status(pid:Int,now:Long=SystemClock.elapsedRealtime())=obdReadingStatus(pid,supported,readings[pid],now,connected)
    fun health(now:Long=SystemClock.elapsedRealtime())=obdHealth(supported,readings,now,connected)
}
object ObdBridge {
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.IO)
    private val _state=MutableStateFlow(ObdState())
    val localState=_state.asStateFlow()
    private val shown=MutableStateFlow(ObdState())
    val state=shown.asStateFlow()
    private var phoneState:ObdState?=null
    private fun refreshShown(){val direct=_state.value;shown.value=if(direct.connected||direct.connecting)direct else phoneState?:direct}
    private fun local(value:ObdState){
        val previous=_state.value
        if(value.connected!=previous.connected)EventLog.record("OBD",if(value.connected)"scanner_connected supported=${value.supported.size}" else "scanner_lost")
        _state.value=value;refreshShown()
    }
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
            val retry=CarRetryWindow(SystemClock.elapsedRealtime())
            var failures=0
            var finalDetail="Scanner connection timed out"
            fun publish(value:ObdState){synchronized(this@ObdBridge){if(generation==token)local(value)}}
            try{
                while(isActive&&retry.remaining(SystemClock.elapsedRealtime())>0){
                    if(!PhoneLink.hasPermission(c)){finalDetail="Nearby devices permission required";break}
                    val manager=c.getSystemService(BluetoothManager::class.java)
                    val adapter=manager?.adapter
                    if(adapter==null){finalDetail="Bluetooth unavailable";break}
                    if(!adapter.isEnabled){
                        publish(ObdState(connecting=true,detail="Bluetooth off · waiting for selected scanner"))
                        delay(minOf(5000L,retry.remaining(SystemClock.elapsedRealtime()).coerceAtLeast(1)));continue
                    }
                    val device=if(ble)adapter.getRemoteDevice(address) else adapter.bondedDevices.firstOrNull{it.address==address}
                    if(device==null){finalDetail="Selected scanner is no longer paired";break}
                    var s:ElmTransport?=null
                    var connectedAt=0L
                    try{
                        val link:ElmTransport=if(ble)BleElmTransport(c,device) else ClassicElmTransport(device)
                        s=link
                        synchronized(this@ObdBridge){if(generation!=token){link.close();return@launch};transport=link}
                        link.open()
                        suspend fun command(cmd:String,limit:Long=4000L)=link.command(cmd,limit)
                        command("ATZ",6000);command("ATE0");command("ATL0");command("ATS0");command("ATH0");command("ATSP0")
                        // Respect each continuation bit; probe only ranges with known decoders.
                        val supported=mutableSetOf<Int>()
                        for(base in 0..((obdParameters.maxOf{it.pid}/32)*32) step 32){
                            val chunk=obdSupported(command("01%02X".format(java.util.Locale.ROOT,base),8000),base)
                            if(chunk==null){if(base==0)error("No OBD-II response; check ignition and adapter");break}
                            supported.addAll(chunk);if(base+32 !in chunk)break
                        }
                        val polling=obdParameters.filter{it.pid in supported}
                        if(polling.isEmpty())error("No supported live parameters")
                        val read=mutableMapOf<Int,ObdReading>()
                        val detail=if(ble)"Read-only BLE OBD-II connected" else "Read-only OBD-II connected"
                        publish(ObdState(connecting=true,detail="Checking advertised ECU readings…",supported=supported.toSet()))
                        val priority=polling.filter{it.pid in fastObdPids};val others=polling.filterNot{it in priority};var index=0
                        var lastValid=SystemClock.elapsedRealtime()
                        while(isActive){
                            val cycle=priority+if(others.isNotEmpty())List(minOf(2,others.size)){others[(index++ and Int.MAX_VALUE)%others.size]}else emptyList()
                            for(parameter in cycle){
                                val value=obdValue(command("01%02X".format(java.util.Locale.ROOT,parameter.pid)),parameter)
                                if(value!=null){
                                    lastValid=SystemClock.elapsedRealtime();read[parameter.pid]=ObdReading(value,lastValid)
                                    if(connectedAt==0L){retry.ready();connectedAt=lastValid}
                                }else read.remove(parameter.pid)
                                if(SystemClock.elapsedRealtime()-lastValid>15000L)error("No fresh ECU readings")
                                if(connectedAt>0L)publish(ObdState(connected=true,detail=detail,supported=supported.toSet(),readings=read.toMap()))
                                delay(120)
                            }
                        }
                    }catch(cancel:CancellationException){throw cancel}
                    catch(e:Exception){
                        val now=SystemClock.elapsedRealtime()
                        if(connectedAt>0&&now-connectedAt>=20000L)failures=0
                        retry.lost(now)
                        finalDetail=if(retry.authorized)"Scanner recovery timed out" else "Scanner connection timed out · check ignition"
                        publish(ObdState(connecting=true,detail="Scanner unavailable · retrying selected device"))
                    }finally{
                        runCatching{s?.close()}
                        synchronized(this@ObdBridge){if(generation==token)transport=null}
                    }
                    if(isActive){
                        val remaining=retry.remaining(SystemClock.elapsedRealtime())
                        if(remaining>0)delay(minOf(remaining,carRetryDelay(failures++).coerceAtLeast(3000L)))
                    }
                }
            }catch(cancel:CancellationException){throw cancel}
            catch(e:Exception){finalDetail=e.message?.take(120)?:"Scanner connection failed"}
            finally{
                synchronized(this@ObdBridge){
                    if(generation==token){transport=null;local(ObdState(detail=finalDetail))}
                }
            }
        }
    }
}
