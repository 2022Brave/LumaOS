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
    private var appliedMode=-1
    private var lastResolution:Pair<Int,Int>?=null
    private fun modes():List<android.view.Display.Mode>{
        val display=activity.display?:return emptyList()
        val current=display.mode
        return display.supportedModes.filter{it.physicalWidth==current.physicalWidth&&it.physicalHeight==current.physicalHeight}
    }
    fun snapshot():DeviceBudget{
        val animations=runCatching{Settings.Global.getFloat(activity.contentResolver,Settings.Global.ANIMATOR_DURATION_SCALE,1f)>0f}.getOrDefault(true)
        return DeviceBudget(memory.totalMem/(1024L*1024L),am?.isLowRamDevice?:false,power?.isPowerSaveMode?:false,power?.currentThermalStatus?:0,modes().map{it.refreshRate},animations)
    }
    fun apply(budget:MotionBudget){
        val target=modes().filter{it.refreshRate<=budget.refreshHz+0.1f}.maxByOrNull{it.refreshRate}?:modes().minByOrNull{it.refreshRate}?:return
        val resolution=target.physicalWidth to target.physicalHeight
        if(appliedMode==target.modeId&&lastResolution==resolution)return
        val attrs=activity.window.attributes
        attrs.preferredDisplayModeId=target.modeId
        activity.window.attributes=attrs
        appliedMode=target.modeId;lastResolution=resolution
    }
    fun restore(){
        val attrs=activity.window.attributes
        attrs.preferredDisplayModeId=initialMode
        activity.window.attributes=attrs
        appliedMode=-1;lastResolution=null
    }
}
