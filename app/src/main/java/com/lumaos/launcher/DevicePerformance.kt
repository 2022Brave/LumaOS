package com.lumaos.launcher
import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.os.PowerManager
import android.os.Build
import android.provider.Settings
import com.lumaos.launcher.core.*

class DevicePerformance(private val activity:Activity){
    private val power=activity.getSystemService(PowerManager::class.java)
    private val am=activity.getSystemService(ActivityManager::class.java)
    private val memory=ActivityManager.MemoryInfo().also{am?.getMemoryInfo(it)}
    private val initialRate=activity.window.attributes.preferredRefreshRate
    private var requestedRate:Float?=null
    private val thermalRecovery=ThermalRecovery()
    private fun modes():List<android.view.Display.Mode>{
        val display=activity.display?:return emptyList()
        val current=display.mode
        return display.supportedModes.filter{it.physicalWidth==current.physicalWidth&&it.physicalHeight==current.physicalHeight}
    }
    fun snapshot():DeviceBudget{
        val animations=runCatching{Settings.Global.getFloat(activity.contentResolver,Settings.Global.ANIMATOR_DURATION_SCALE,1f)>0f}.getOrDefault(true)
        val rawThermal=power?.currentThermalStatus?:0
        val effectiveThermal=thermalRecovery.update(rawThermal,android.os.SystemClock.elapsedRealtime())
        return DeviceBudget(memory.totalMem/(1024L*1024L),am?.isLowRamDevice?:false,power?.isPowerSaveMode?:false,effectiveThermal,modes().map{it.refreshRate}.distinct().sorted(),animations,rawThermal,activity.display?.refreshRate?.takeIf{it.isFinite()&&it>0f})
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
