package com.lumaos.launcher.ui
import android.content.Context
import android.os.BatteryManager
import android.os.PowerManager
import android.os.SystemClock
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.lumaos.launcher.core.*
import kotlinx.coroutines.delay
import java.util.Locale

@Composable fun EnergyPanel(canEdit:Boolean){
    val context=LocalContext.current
    val battery=remember{context.getSystemService(BatteryManager::class.java)}
    val power=remember{context.getSystemService(PowerManager::class.java)}
    val life=LocalLifecycleOwner.current.lifecycle
    var running by remember{mutableStateOf(false)}
    var seconds by remember{mutableIntStateOf(0)}
    var result by remember{mutableStateOf<EnergySummary?>(null)}
    var status by remember{mutableStateOf("Ready")}
    fun sample():EnergySample{
        fun property(id:Int)=runCatching{battery?.getIntProperty(id)?.takeUnless{it==Int.MIN_VALUE}}.getOrNull()
        return EnergySample(SystemClock.elapsedRealtime(),property(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)?.takeIf{it>0},property(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW),power?.currentThermalStatus?:0,property(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.takeIf{it in 0..100})
    }
    LaunchedEffect(canEdit){if(!canEdit&&running){running=false;status="Interrupted: stationary GPS lost."}}
    LaunchedEffect(running,life){
        if(running)life.repeatOnLifecycle(Lifecycle.State.RESUMED){
            try{
                val list=mutableListOf<EnergySample>()
                for(i in 0..30){list.add(sample());seconds=60-i*2;if(i<30)delay(2000)}
                result=EnergyStats.summarize(list);status="Sample completed";running=false
            }finally{if(running){running=false;status="Sample interrupted"}}
        }
    }
    Card(Modifier.fillMaxWidth()){
        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text("Battery and thermal diagnostics",style=MaterialTheme.typography.titleLarge)
            Text("60-second device-level sample while safely parked. Keep test conditions consistent.",style=MaterialTheme.typography.bodySmall)
            Button(onClick={result=null;running=true;status="Sampling"},enabled=canEdit&&!running){Text(if(running)"Sampling · $seconds s" else "Start sample")}
            Text(status)
            result?.let{r->
                Text("${r.seconds} s · ${r.samples} samples · peak thermal status ${r.peakThermal}")
                Text("Battery charge change: "+(r.chargeDeltaMah?.let{String.format(Locale.getDefault(),"%+.2f mAh",it)}?:"Not exposed"))
                Text("Mean battery current: "+(r.averageCurrentMa?.let{String.format(Locale.getDefault(),"%+.0f mA",it)}?:"Not exposed"))
            }
            Text("Whole-device battery readings, not app-only drain or vehicle battery. Actual values depend on hardware.",style=MaterialTheme.typography.bodySmall)
        }
    }
}
