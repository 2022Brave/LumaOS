package com.lumaos.launcher
import android.app.Activity
import android.app.ActivityManager
import android.os.PowerManager
import android.provider.Settings
import com.lumaos.launcher.core.*

class DevicePerformance(private val activity:Activity){
    private val power=activity.getSystemService(PowerManager::class.java)
    private val am=activity.getSystemService(ActivityManager::class.java)
    private val memory=ActivityManager.MemoryInfo().also{am?.getMemoryInfo(it)}
    private val initialRate=activity.window.attributes.preferredRefreshRate
    private var requestedRate:Float?=null
    private val thermalRecovery=ThermalRecovery()
    private fun modes(display:android.view.Display?):List<android.view.Display.Mode>{
        if(display==null)return emptyList()
        val current=display.mode
        return display.supportedModes.filter{it.physicalWidth==current.physicalWidth&&it.physicalHeight==current.physicalHeight}
    }
    fun snapshot():DeviceBudget{
        val animations=runCatching{Settings.Global.getFloat(activity.contentResolver,Settings.Global.ANIMATOR_DURATION_SCALE,1f)>0f}.getOrDefault(true)
        val display=displayFor(activity)
        val rawThermal=thermalStatus(power)
        val effectiveThermal=if(rawThermal!=null) thermalRecovery.update(rawThermal,android.os.SystemClock.elapsedRealtime())
            else thermalRecovery.unavailable()
        am?.getMemoryInfo(memory)
        return DeviceBudget(memory.totalMem/(1024L*1024L),am?.isLowRamDevice?:false,power?.isPowerSaveMode?:false,
            effectiveThermal,modes(display).map{it.refreshRate}.distinct().sorted(),animations,rawThermal,
            display?.refreshRate?.takeIf{it.isFinite()&&it>0f},memory.lowMemory)
    }
    fun requestRate(rate:Float?){
        if(rate==requestedRate)return
        val attrs=activity.window.attributes
        val target=rate?:initialRate
        if(attrs.preferredRefreshRate!=target){
            attrs.preferredRefreshRate=target
            activity.window.attributes=attrs
        }
        requestedRate=rate
    }
    fun restore(){
        thermalRecovery.interrupt()
        requestRate(null)
    }
}
