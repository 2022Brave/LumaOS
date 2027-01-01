package com.lumaos.launcher

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import com.lumaos.launcher.core.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Main-thread, opt-in listener. No raw sensor log, location trace or background service. */
class TripRoadMotionMonitor(context:Context,private val stationary:()->Boolean,private val moving:()->Boolean):SensorEventListener{
    private val manager=context.getSystemService(SensorManager::class.java)
    private val sensor=manager?.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
    private val state=MutableStateFlow(idle())
    val status=state.asStateFlow()
    private var registered=false
    private var baseline:Double?=null
    private var calibration:StationaryMotionCalibration?=null
    private var accumulator:RoadMotionAccumulator?=null
    private var started=0L
    private fun idle()=if(sensor==null)RoadMotionState(RoadMotionPhase.UNAVAILABLE,"Linear acceleration sensor not exposed by this device.")
        else RoadMotionState(RoadMotionPhase.IDLE,"Optional mounted-device noise calibration.")
    private fun register():Boolean{
        if(registered)return true
        val s=sensor?:return false
        registered=runCatching{manager?.registerListener(this,s,50_000)==true}.getOrDefault(false)
        return registered
    }
    private fun unregister(){
        if(registered)runCatching{manager?.unregisterListener(this)}
        registered=false
    }
    fun reset(){unregister();baseline=null;calibration=null;accumulator=null;state.value=idle()}
    private fun fail(reason:String){unregister();baseline=null;calibration=null;accumulator=null;state.value=RoadMotionState(RoadMotionPhase.FAILED,reason)}
    fun calibrate(){
        reset()
        if(sensor==null)return
        if(!stationary()){fail("Park with precise, recent GPS speed near zero.");return}
        calibration=StationaryMotionCalibration();started=SystemClock.elapsedRealtime()
        if(!register()){fail("Sensor registration unavailable.");return}
        state.value=RoadMotionState(RoadMotionPhase.CALIBRATING,"Keep the mounted device still for about four seconds.")
    }
    fun tick(now:Long){
        if(calibration!=null&&(!stationary()||now-started>8000L))fail("Calibration interrupted or insufficient samples. Retry while parked.")
        if(accumulator!=null&&!moving())accumulator?.gap()
    }
    fun setRecording(active:Boolean){
        if(active){
            if(accumulator!=null)return
            val b=baseline?:return
            if(!register()){fail("Motion sensor could not be restarted.");return}
            accumulator=RoadMotionAccumulator(b)
            state.value=RoadMotionState(RoadMotionPhase.OBSERVING,"Observing mounted-device acceleration during valid moving samples.")
        }else if(accumulator!=null){
            unregister();accumulator=null
            state.value=RoadMotionState(RoadMotionPhase.READY,"Calibrated for this foreground session.")
        }
    }
    fun finishTrip():RoadMotionSummary?{
        val summary=accumulator?.summary()
        setRecording(false)
        return summary
    }
    override fun onSensorChanged(event:SensorEvent){
        if(!registered||event.sensor.type!=Sensor.TYPE_LINEAR_ACCELERATION||event.values.size<3)return
        val now=SystemClock.elapsedRealtime()
        val at=event.timestamp/1_000_000L
        if(now-at !in 0..250L||event.accuracy==SensorManager.SENSOR_STATUS_UNRELIABLE){
            if(calibration!=null)fail("Sensor data unreliable. Calibration unavailable.") else accumulator?.gap()
            return
        }
        val sample=LinearMotionSample(at,event.values[0].toDouble(),event.values[1].toDouble(),event.values[2].toDouble())
        calibration?.let{check->
            if(!stationary()){fail("Movement or GPS uncertainty interrupted calibration.");return}
            check.accept(sample)
            if(check.complete()){
                val b=check.baseline()
                if(b==null){fail("Mount is moving or sensor noise is too high.");return}
                unregister();calibration=null;baseline=b
                state.value=RoadMotionState(RoadMotionPhase.READY,"Calibrated for this foreground session. Start trip recording to observe motion.")
            }
            return
        }
        if(moving())accumulator?.accept(sample)else accumulator?.gap()
    }
    override fun onAccuracyChanged(sensor:Sensor?,accuracy:Int){}
}
