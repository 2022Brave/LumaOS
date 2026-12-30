package com.lumaos.launcher
import android.Manifest
import android.app.Activity
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.usb.UsbManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build

data class CarDeviceState(val bluetoothPermission:Boolean,val bluetooth:String,val paired:Int?,val usbDevices:Int?,val usbAccessories:Int?,val wifi:Boolean?,val audioOutputs:List<String>,val batteryPercent:Int?,val batteryVolts:Double?,val batteryTempC:Double?,val charging:Boolean?,val ambientTempC:Float?=null)
class VehicleCapabilities(private val activity:Activity){
    private val audio=activity.getSystemService(AudioManager::class.java)
    fun snapshot():CarDeviceState{
        val permitted=Build.VERSION.SDK_INT<31||activity.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)==PackageManager.PERMISSION_GRANTED
        val adapter=activity.getSystemService(BluetoothManager::class.java)?.adapter
        val bt=if(adapter==null)"Unsupported" else if(!permitted)"Permission required" else runCatching{
            if(!adapter.isEnabled)"Off" else if(adapter.getProfileConnectionState(BluetoothProfile.A2DP)==BluetoothProfile.STATE_CONNECTED)"A2DP connected" else if(adapter.getProfileConnectionState(BluetoothProfile.HEADSET)==BluetoothProfile.STATE_CONNECTED)"Connected" else "On"
        }.getOrDefault("Unavailable")
        val paired=if(permitted)runCatching{adapter?.bondedDevices?.size}.getOrNull()else null
        val usb=activity.getSystemService(UsbManager::class.java)
        val cm=activity.getSystemService(ConnectivityManager::class.java)
        val wifi=runCatching{cm?.let{manager->manager.allNetworks.any{network->manager.getNetworkCapabilities(network)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)==true}}}.getOrNull()
        val outputs=runCatching{audio?.getDevices(AudioManager.GET_DEVICES_OUTPUTS).orEmpty().mapNotNull{d->
            when(d.type){
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,AudioDeviceInfo.TYPE_BLUETOOTH_SCO->"Bluetooth"
                AudioDeviceInfo.TYPE_USB_DEVICE,AudioDeviceInfo.TYPE_USB_ACCESSORY,AudioDeviceInfo.TYPE_USB_HEADSET->"USB audio"
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES,AudioDeviceInfo.TYPE_WIRED_HEADSET->"Wired"
                AudioDeviceInfo.TYPE_BUILTIN_SPEAKER->"Speaker"
                else->null
            }
        }.distinct()}.getOrDefault(emptyList())
        val battery=activity.registerReceiver(null,IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level=battery?.getIntExtra(BatteryManager.EXTRA_LEVEL,-1)?:-1
        val scale=battery?.getIntExtra(BatteryManager.EXTRA_SCALE,-1)?:-1
        val voltage=battery?.getIntExtra(BatteryManager.EXTRA_VOLTAGE,-1)?:-1
        val temperature=battery?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE,Int.MIN_VALUE)?:Int.MIN_VALUE
        val status=battery?.getIntExtra(BatteryManager.EXTRA_STATUS,-1)?:-1
        return CarDeviceState(permitted,bt,paired,runCatching{usb?.deviceList?.size}.getOrNull(),runCatching{usb?.accessoryList?.size?:if(usb!=null)0 else null}.getOrNull(),wifi,outputs,
            if(level>=0&&scale>0&&level<=scale)level*100/scale else null,voltage.takeIf{it>0}?.div(1000.0),temperature.takeIf{it!=Int.MIN_VALUE&&it in -500..1500}?.div(10.0),
            if(status<=0||status==BatteryManager.BATTERY_STATUS_UNKNOWN)null else status==BatteryManager.BATTERY_STATUS_CHARGING||status==BatteryManager.BATTERY_STATUS_FULL)
    }
    fun volume():Int=audio?.getStreamVolume(AudioManager.STREAM_MUSIC)?:0
    fun maxVolume():Int=audio?.getStreamMaxVolume(AudioManager.STREAM_MUSIC)?:0
    fun setVolume(v:Int){runCatching{audio?.setStreamVolume(AudioManager.STREAM_MUSIC,v.coerceIn(0,maxVolume()),0)}}
    fun brightness():Float=activity.window.attributes.screenBrightness
    fun setBrightness(value:Float){val a=activity.window.attributes;a.screenBrightness=value.coerceIn(0.05f,1f);activity.window.attributes=a}
    fun resetBrightness(){val a=activity.window.attributes;a.screenBrightness=-1f;activity.window.attributes=a}
    fun open(action:String):Boolean=runCatching{activity.startActivity(Intent(action));true}.getOrDefault(false)
}
