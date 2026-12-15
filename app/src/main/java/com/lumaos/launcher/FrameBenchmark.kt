package com.lumaos.launcher
import android.app.Activity
import android.os.Handler
import android.os.Looper
import android.view.FrameMetrics
import android.view.Window
import com.lumaos.launcher.core.FrameStats

class FrameBenchmark(private val activity:Activity){
    private val durations=ArrayList<Double>(3000)
    private var drops=0
    private var listener:Window.OnFrameMetricsAvailableListener?=null
    fun start():Boolean{
        stop();durations.clear();drops=0
        if(!activity.window.decorView.isHardwareAccelerated)return false
        val cb=Window.OnFrameMetricsAvailableListener{_,metrics,dropped->
            val ns=metrics.getMetric(FrameMetrics.TOTAL_DURATION)
            if(ns>0&&durations.size<10000)durations.add(ns/1_000_000.0)
            drops+=dropped.coerceAtLeast(0)
        }
        return runCatching{activity.window.addOnFrameMetricsAvailableListener(cb,Handler(Looper.getMainLooper()));listener=cb;true}.getOrDefault(false)
    }
    fun stop():FrameStats?{
        listener?.let{runCatching{activity.window.removeOnFrameMetricsAvailableListener(it)}}
        listener=null
        return FrameStats.from(durations,drops)
    }
}
