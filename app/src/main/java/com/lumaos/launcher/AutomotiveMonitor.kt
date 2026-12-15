package com.lumaos.launcher

import android.Manifest
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.usb.UsbManager
import android.os.Build
import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AutomotiveStatus(val connected:Boolean?=null,val usbCount:Int?=null,val ambientC:Float?=null,val automotiveOs:Boolean=false,val ambientSensor:Boolean=false)
class AutomotiveMonitor(context:Context):SensorEventListener{
    private val app=context.applicationContext
    private val sensors=app.getSystemService(SensorManager::class.java)
    private val ambient=sensors?.getDefaultSensor(Sensor.TYPE_AMBIENT_TEMPERATURE)
    private val _state=MutableStateFlow(AutomotiveStatus(automotiveOs=app.packageManager.hasSystemFeature(PackageManager.FEATURE_AUTOMOTIVE),ambientSensor=ambient!=null))
    val state=_state.asStateFlow()
    private var started=false
    private var ambientAt=0L
    private var registered=false
    private val receiver=object:BroadcastReceiver(){
        override fun onReceive(context:Context?,intent:Intent?){
            // Only query current system state; never trust arbitrary extras or initiate a connection.
            refresh()
            MediaBridge.refresh()
        }
    }
    fun start(){
        if(started)return
        started=true
        val f=IntentFilter().apply{
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED)
            addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED);addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
            addAction(UsbManager.ACTION_USB_ACCESSORY_ATTACHED);addAction(UsbManager.ACTION_USB_ACCESSORY_DETACHED)
        }
        registered=runCatching{
            if(Build.VERSION.SDK_INT>=33)app.registerReceiver(receiver,f,Context.RECEIVER_EXPORTED)else app.registerReceiver(receiver,f)
            true
        }.getOrDefault(false)
        ambient?.let{runCatching{sensors?.registerListener(this,it,SensorManager.SENSOR_DELAY_NORMAL)}}
        refresh()
        MediaBridge.refresh()
    }
    fun refresh(){
        val allowed=Build.VERSION.SDK_INT<31||app.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)==PackageManager.PERMISSION_GRANTED
        val adapter=app.getSystemService(BluetoothManager::class.java)?.adapter
        val bt=if(allowed)runCatching{adapter?.getProfileConnectionState(BluetoothProfile.A2DP)?.let{it==BluetoothProfile.STATE_CONNECTED}}.getOrNull()else null
        val usb=app.getSystemService(UsbManager::class.java)
        val count=runCatching{usb?.let{it.deviceList.size+(it.accessoryList?.size?:0)}}.getOrNull()
        val s=_state.value
        _state.value=s.copy(connected=bt,usbCount=count,ambientC=s.ambientC.takeIf{SystemClock.elapsedRealtime()-ambientAt<=120000L})
    }
    fun stop(){
        if(!started)return
        started=false
        if(registered)runCatching{app.unregisterReceiver(receiver)}
        registered=false
        sensors?.unregisterListener(this)
        _state.value=_state.value.copy(ambientC=null)
    }
    override fun onSensorChanged(event:SensorEvent){
        val temp=event.values.firstOrNull()?.takeIf{it.isFinite()&&it in -80f..100f}?:return
        if(event.sensor.type==Sensor.TYPE_AMBIENT_TEMPERATURE&&started){
            ambientAt=SystemClock.elapsedRealtime();_state.value=_state.value.copy(ambientC=temp)
        }
    }
    override fun onAccuracyChanged(sensor:Sensor?,accuracy:Int){}
}
