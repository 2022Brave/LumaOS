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
    private val initialMode=activity.window.attributes.preferredDisplayModeId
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
    fun apply(budget:MotionBudget){
        val available=modes()
        val eligible=available.filter{it.refreshRate<=budget.refreshHz+0.1f}
        val rate=eligible.maxOfOrNull{it.refreshRate}?:available.minOfOrNull{it.refreshRate}?:return
        val attrs=activity.window.attributes
        val candidates=available.filter{kotlin.math.abs(it.refreshRate-rate)<.1f}
        // Prefer the existing request or active mode when equivalent display modes exist.
        val target=candidates.firstOrNull{it.modeId==attrs.preferredDisplayModeId}
            ?:candidates.firstOrNull{it.modeId==activity.display?.mode?.modeId}
            ?:candidates.minByOrNull{it.modeId}?:return
        if(attrs.preferredDisplayModeId==target.modeId)return
        attrs.preferredDisplayModeId=target.modeId
        activity.window.attributes=attrs
    }
    fun restore(){
        val attrs=activity.window.attributes
        thermalRecovery.interrupt()
        if(attrs.preferredDisplayModeId!=initialMode){
            attrs.preferredDisplayModeId=initialMode
            activity.window.attributes=attrs
        }
    }
}
