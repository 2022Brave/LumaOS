package com.lumaos.launcher

import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.os.SystemClock
import com.lumaos.launcher.core.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

/** User-selected paired Bluetooth Classic ELM-compatible adapter; never sends ECU writes or code clears. */
data class ObdState(val connecting:Boolean=false,val connected:Boolean=false,val detail:String="No scanner connected",val supported:Set<Int> = emptySet(),val readings:Map<Int,ObdReading> = emptyMap()) {
    fun value(pid:Int,now:Long=SystemClock.elapsedRealtime()):Float?=if(connected)freshObd(readings[pid],now)else null
}
object ObdBridge {
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.IO)
    private val _state=MutableStateFlow(ObdState())
    val state=_state.asStateFlow()
    @Volatile private var socket:BluetoothSocket?=null
    @Volatile private var generation=0L
    private var job:Job?=null
    private val serial=UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    @Synchronized fun disconnect(){generation++;job?.cancel();job=null;runCatching{socket?.close()};socket=null;_state.value=ObdState()}
    @SuppressLint("MissingPermission") @Synchronized fun connect(context:Context,address:String){
        disconnect();val c=context.applicationContext
        if(!PhoneLink.hasPermission(c)){_state.value=ObdState(detail="Nearby devices permission required");return}
        val token=++generation
        _state.value=ObdState(connecting=true,detail="Connecting to paired scanner…")
        job=scope.launch{
            var s:BluetoothSocket?=null
            fun publish(value:ObdState){synchronized(this@ObdBridge){if(generation==token)_state.value=value}}
            try{
                val manager=c.getSystemService(BluetoothManager::class.java)?:error("Bluetooth unavailable")
                val device=manager.adapter?.bondedDevices?.firstOrNull{it.address==address}?:error("Scanner is not paired")
                val link=device.createRfcommSocketToServiceRecord(serial)
                s=link
                synchronized(this@ObdBridge){if(generation!=token){link.close();return@launch};socket=link}
                // Closing the socket from a watchdog bounds the blocking RFCOMM connect.
                val watchdog=launch{delay(12000);runCatching{link.close()}}
                try{link.connect()}finally{watchdog.cancel()}
                val input=link.inputStream;val output=link.outputStream
                suspend fun command(cmd:String,limit:Long=4000L):String{
                    output.write((cmd+"\r").toByteArray(Charsets.US_ASCII));output.flush()
                    val response=StringBuilder();val deadline=SystemClock.elapsedRealtime()+limit
                    while(SystemClock.elapsedRealtime()<deadline&&response.length<4096){
                        ensureActive()
                        if(input.available()>0){val b=input.read();if(b<0)error("Scanner disconnected");if(b==62)return response.toString();response.append(b.toChar())}else delay(20)
                    }
                    error("Scanner response timed out")
                }
                command("ATZ",6000);command("ATE0");command("ATL0");command("ATS0");command("ATH0");command("ATSP0")
                val supported=mutableSetOf<Int>()
                for(base in listOf(0,32,64)){
                    val chunk=obdSupported(command("01%02X".format(java.util.Locale.ROOT,base),8000),base)
                    if(chunk==null){if(base==0)error("No OBD-II response; check ignition and adapter");break}
                    supported.addAll(chunk);if(base+32 !in chunk)break
                }
                val polling=obdParameters.filter{it.pid in supported}
                val read=mutableMapOf<Int,ObdReading>()
                publish(ObdState(connected=true,detail="Read-only OBD-II connected",supported=supported.toSet()))
                if(polling.isEmpty())error("No supported live parameters")
                // One request at a time, bounded rate. RPM/speed are polled more frequently.
                val priority=polling.filter{it.pid==0x0C||it.pid==0x0D};val others=polling.filterNot{it in priority};var index=0
                while(isActive){
                    val cycle=priority+if(others.isNotEmpty())listOf(others[index++%others.size])else emptyList()
                    for(parameter in cycle){
                        val value=obdValue(command("01%02X".format(java.util.Locale.ROOT,parameter.pid)),parameter)
                        if(value!=null)read[parameter.pid]=ObdReading(value,SystemClock.elapsedRealtime())else read.remove(parameter.pid)
                        publish(ObdState(connected=true,detail="Read-only OBD-II connected",supported=supported.toSet(),readings=read.toMap()))
                        delay(120)
                    }
                }
            }catch(cancel:CancellationException){throw cancel}catch(e:Exception){publish(ObdState(detail=e.message?.take(120)?:"Scanner connection failed"))}
            finally{runCatching{s?.close()};synchronized(this@ObdBridge){if(generation==token){socket=null;if(_state.value.connected||_state.value.connecting)_state.value=ObdState(detail="Scanner disconnected")}}}
        }
    }
}
