package com.luma.shared.carlink

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.*
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import java.io.Closeable
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

data class CarPeer(val address:String,val name:String)
object CarPeers{
    fun permitted(c:Context)=Build.VERSION.SDK_INT<31||c.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)==PackageManager.PERMISSION_GRANTED
    @SuppressLint("MissingPermission")
    fun availability(c:Context,peer:String):CarPeerAvailability{
        if(!permitted(c))return CarPeerAvailability.PERMISSION_REVOKED
        return try{
            val a=c.getSystemService(BluetoothManager::class.java)?.adapter?:return CarPeerAvailability.NO_ADAPTER
            if(!a.isEnabled)CarPeerAvailability.RADIO_OFF
            else if(a.bondedDevices.any{it.address.equals(peer,true)})CarPeerAvailability.READY else CarPeerAvailability.UNPAIRED
        }catch(_:SecurityException){CarPeerAvailability.PERMISSION_REVOKED}
        catch(_:Exception){CarPeerAvailability.NO_ADAPTER}
    }
    @SuppressLint("MissingPermission")
    fun list(c:Context):List<CarPeer> = runCatching{
        if(!permitted(c))return emptyList()
        c.getSystemService(BluetoothManager::class.java)?.adapter?.bondedDevices.orEmpty()
            .map{CarPeer(it.address,it.name?:"Paired device")}.sortedBy{it.name}
    }.getOrDefault(emptyList())
}

/** One secure RFCOMM link to an explicitly selected bonded peer. A closing watchdog
 * unblocks connect/read/write; no insecure fallback or discovery is attempted. */
@SuppressLint("MissingPermission")
class CarLinkTransport:Closeable{
    private val timer=Executors.newSingleThreadScheduledExecutor()
    private val uuid=UUID.fromString(CarLinkProtocol.UUID)
    @Volatile private var closed=false
    @Volatile private var socket:BluetoothSocket?=null
    @Volatile private var server:BluetoothServerSocket?=null
    private fun adapter(c:Context):BluetoothAdapter{
        require(CarPeers.permitted(c)){"Nearby devices permission required"}
        return requireNotNull(c.getSystemService(BluetoothManager::class.java)?.adapter){"Bluetooth unavailable"}.also{require(it.isEnabled){"Bluetooth is off"}}
    }
    private fun paired(a:BluetoothAdapter,peer:String)=a.bondedDevices.firstOrNull{it.address.equals(peer,true)}?:error("Pair the selected device first")
    @Synchronized private fun attach(s:BluetoothSocket){if(closed){s.close();error("Sync stopped")};socket=s}
    fun listen(c:Context,peer:String,waitMs:Long=120000L):BluetoothSocket{
        val a=adapter(c);paired(a,peer)
        val listener=a.listenUsingRfcommWithServiceRecord("Luma car finance",uuid)
        synchronized(this){if(closed){listener.close();error("Sync stopped")};server=listener}
        try{
            val timeout=waitMs.coerceIn(1,120000).toInt()
            val incoming=deadline(timeout.toLong()){listener.accept(timeout)}
            attach(incoming)
            require(incoming.remoteDevice.address.equals(peer,true)&&incoming.remoteDevice.bondState==BluetoothDevice.BOND_BONDED){"Unexpected Bluetooth peer"}
            return incoming
        }finally{runCatching{listener.close()};server=null}
    }
    fun connect(c:Context,peer:String,waitMs:Long=15000L):BluetoothSocket{
        val s=paired(adapter(c),peer).createRfcommSocketToServiceRecord(uuid);attach(s)
        deadline(waitMs.coerceIn(1,15000)){s.connect()};return s
    }
    fun <T> deadline(ms:Long,block:()->T):T{
        check(!closed){"Sync stopped"}
        val task=timer.schedule({close()},ms,TimeUnit.MILLISECONDS)
        try{return block()}finally{task.cancel(false)}
    }
    @Synchronized override fun close(){
        if(closed)return
        closed=true;runCatching{socket?.close()};runCatching{server?.close()};timer.shutdownNow()
    }
}
