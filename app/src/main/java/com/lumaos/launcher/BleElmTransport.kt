package com.lumaos.launcher

import android.annotation.SuppressLint
import android.bluetooth.*
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import android.Manifest
import com.lumaos.launcher.core.*
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import java.io.Closeable
import java.util.UUID

interface ElmTransport:Closeable {
    suspend fun open()
    suspend fun command(cmd:String,limit:Long):String
}
@SuppressLint("MissingPermission")
class ClassicElmTransport(private val device:BluetoothDevice):ElmTransport {
    @Volatile private var link:BluetoothSocket?=null
    @Volatile private var closed=false
    override suspend fun open()=coroutineScope{
        val socket=device.createRfcommSocketToServiceRecord(UUID.fromString("00001101-0000-1000-8000-00805F9B34FB"))
        synchronized(this@ClassicElmTransport){if(closed){socket.close();error("Scanner disconnected")};link=socket}
        val watchdog=launch{delay(12000);runCatching{socket.close()}}
        try{socket.connect()}finally{watchdog.cancel()}
    }
    override suspend fun command(cmd:String,limit:Long):String{
        require(readOnlyElmCommand(cmd))
        val socket=checkNotNull(link);val input=socket.inputStream;val output=socket.outputStream
        output.write((cmd+"\r").toByteArray(Charsets.US_ASCII));output.flush()
        return withTimeoutOrNull(limit){
            val response=StringBuilder()
            while(response.length<4096){
                currentCoroutineContext().ensureActive()
                if(input.available()>0){val b=input.read();if(b<0)error("Scanner disconnected");if(b==62)return@withTimeoutOrNull response.toString();response.append(b.toChar())}
                else delay(20)
            }
            null
        }?:error("Scanner response timed out")
    }
    @Synchronized override fun close(){closed=true;runCatching{link?.close()};link=null}
}

private fun shortUuid(id:String)=UUID.fromString("0000"+id+"-0000-1000-8000-00805f9b34fb")
private data class ElmGattProfile(val service:UUID,val write:UUID,val notify:UUID)
private val profiles=listOf(
    ElmGattProfile(shortUuid("fff0"),shortUuid("fff2"),shortUuid("fff1")),
    ElmGattProfile(shortUuid("ffe0"),shortUuid("ffe1"),shortUuid("ffe1")),
    ElmGattProfile(shortUuid("ffe0"),shortUuid("ffe2"),shortUuid("ffe1")),
    ElmGattProfile(UUID.fromString("6e400001-b5a3-f393-e0a9-e50e24dcca9e"),UUID.fromString("6e400002-b5a3-f393-e0a9-e50e24dcca9e"),UUID.fromString("6e400003-b5a3-f393-e0a9-e50e24dcca9e"))
)
/** Explicitly selected BLE serial adapter. Never writes to unknown GATT services/characteristics. */
@SuppressLint("MissingPermission")
class BleElmTransport(private val context:Context,private val device:BluetoothDevice):ElmTransport{
    private val ready=CompletableDeferred<Unit>()
    private val packets=Channel<ByteArray>(64)
    private var writes=Channel<Int>(1)
    @Volatile private var link:BluetoothGatt?=null
    @Volatile private var tx:BluetoothGattCharacteristic?=null
    @Volatile private var rx:BluetoothGattCharacteristic?=null
    @Volatile private var closed=false
    private val callback=object:BluetoothGattCallback(){
        override fun onConnectionStateChange(gatt:BluetoothGatt,status:Int,newState:Int){
            if(closed)return
            if(status!=BluetoothGatt.GATT_SUCCESS||newState==BluetoothProfile.STATE_DISCONNECTED){fail("BLE scanner disconnected");return}
            if(newState==BluetoothProfile.STATE_CONNECTED&&!gatt.discoverServices())fail("BLE service discovery failed")
        }
        override fun onServicesDiscovered(gatt:BluetoothGatt,status:Int){
            if(closed)return
            if(status!=BluetoothGatt.GATT_SUCCESS){fail("BLE service discovery failed");return}
            val pair=profiles.firstNotNullOfOrNull{p->
                val service=gatt.getService(p.service)?:return@firstNotNullOfOrNull null
                val out=service.getCharacteristic(p.write)?:return@firstNotNullOfOrNull null
                val input=service.getCharacteristic(p.notify)?:return@firstNotNullOfOrNull null
                val writeProps=BluetoothGattCharacteristic.PROPERTY_WRITE or BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE
                val readProps=BluetoothGattCharacteristic.PROPERTY_NOTIFY or BluetoothGattCharacteristic.PROPERTY_INDICATE
                if(out.properties and writeProps!=0&&input.properties and readProps!=0)out to input else null
            }
            if(pair==null){fail("No supported ELM BLE serial profile");return}
            tx=pair.first;rx=pair.second
            val descriptor=pair.second.getDescriptor(shortUuid("2902"))
            if(descriptor==null||!gatt.setCharacteristicNotification(pair.second,true)){fail("BLE notifications unavailable");return}
            val bytes=if(pair.second.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY!=0)BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE else BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
            val okay=if(Build.VERSION.SDK_INT>=33)gatt.writeDescriptor(descriptor,bytes)==BluetoothStatusCodes.SUCCESS
            else @Suppress("DEPRECATION") (descriptor.setValue(bytes)&&gatt.writeDescriptor(descriptor))
            if(!okay)fail("Cannot enable BLE notifications")
        }
        override fun onDescriptorWrite(gatt:BluetoothGatt,descriptor:BluetoothGattDescriptor,status:Int){
            if(closed||descriptor.uuid!=shortUuid("2902")||descriptor.characteristic.uuid!=rx?.uuid)return
            if(status==BluetoothGatt.GATT_SUCCESS)ready.complete(Unit) else fail("BLE notification setup failed")
        }
        override fun onCharacteristicWrite(gatt:BluetoothGatt,characteristic:BluetoothGattCharacteristic,status:Int){
            if(!closed&&characteristic.uuid==tx?.uuid)writes.trySend(status)
        }
        @Suppress("DEPRECATION")
        override fun onCharacteristicChanged(gatt:BluetoothGatt,characteristic:BluetoothGattCharacteristic){
            if(Build.VERSION.SDK_INT<33)receive(characteristic,characteristic.value?:byteArrayOf())
        }
        override fun onCharacteristicChanged(gatt:BluetoothGatt,characteristic:BluetoothGattCharacteristic,value:ByteArray){receive(characteristic,value)}
    }
    private fun receive(characteristic:BluetoothGattCharacteristic,value:ByteArray){
        if(!closed&&characteristic.uuid==rx?.uuid&&value.isNotEmpty()&&value.size<=512){
            if(packets.trySend(value.copyOf()).isFailure)fail("BLE receive buffer overflow")
        }
    }
    private fun fail(message:String){
        val e=IllegalStateException(message)
        ready.completeExceptionally(e);packets.close(e);writes.close(e)
    }
    override suspend fun open(){
        synchronized(this){if(closed)error("Scanner disconnected");link=device.connectGatt(context,false,callback,BluetoothDevice.TRANSPORT_LE)?:error("Cannot open BLE scanner")}
        withTimeoutOrNull(15000){ready.await()}?:error("BLE connection timed out")
    }
    override suspend fun command(cmd:String,limit:Long):String{
        require(readOnlyElmCommand(cmd))
        val gatt=checkNotNull(link);val characteristic=checkNotNull(tx)
        while(packets.tryReceive().isSuccess){}
        while(writes.tryReceive().isSuccess){}
        val bytes=(cmd+"\r").toByteArray(Charsets.US_ASCII)
        val type=if(characteristic.properties and BluetoothGattCharacteristic.PROPERTY_WRITE!=0)BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT else BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
        val started=if(Build.VERSION.SDK_INT>=33)gatt.writeCharacteristic(characteristic,bytes,type)==BluetoothStatusCodes.SUCCESS else {
            @Suppress("DEPRECATION")
            characteristic.writeType=type
            @Suppress("DEPRECATION")
            characteristic.setValue(bytes)&&gatt.writeCharacteristic(characteristic)
        }
        require(started){"BLE write unavailable"}
        return withTimeoutOrNull(limit){
            require(writes.receive()==BluetoothGatt.GATT_SUCCESS){"BLE write failed"}
            val response=StringBuilder()
            while(response.length<4096){
                for(byte in packets.receive()){
                    val b=byte.toInt() and 255
                    if(b==62)return@withTimeoutOrNull response.toString()
                    response.append(b.toChar());if(response.length>=4096)error("Scanner response too large")
                }
            }
            null
        }?:error("BLE scanner response timed out")
    }
    @Synchronized override fun close(){
        closed=true;fail("Scanner disconnected");runCatching{link?.disconnect()};runCatching{link?.close()};link=null
    }
}
object BleScanner{
    fun hasPermission(c:Context)=if(Build.VERSION.SDK_INT>=31)PhoneLink.hasPermission(c)&&ContextCompat.checkSelfPermission(c,Manifest.permission.BLUETOOTH_SCAN)==PackageManager.PERMISSION_GRANTED else ContextCompat.checkSelfPermission(c,Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED
    @SuppressLint("MissingPermission")
    suspend fun find(context:Context):List<Pair<String,String>>{
        require(hasPermission(context)){"Allow nearby devices (or location on older Android)"}
        val scanner=context.getSystemService(BluetoothManager::class.java)?.adapter?.bluetoothLeScanner?:error("BLE scan unavailable")
        val found=java.util.concurrent.ConcurrentHashMap<String,String>()
        val callback=object:ScanCallback(){
            override fun onScanResult(callbackType:Int,result:ScanResult){
                val name=result.scanRecord?.deviceName?:runCatching{result.device.name}.getOrNull().orEmpty()
                val advertised=result.scanRecord?.serviceUuids.orEmpty().map{it.uuid}
                if(looksLikeElmAdapter(name)||profiles.any{it.service in advertised})found[result.device.address]=name.ifBlank{"BLE serial adapter"}
            }
        }
        scanner.startScan(callback)
        try{delay(8000)}finally{runCatching{scanner.stopScan(callback)}}
        return found.entries.sortedBy{it.value}.map{it.key to it.value}
    }
}
