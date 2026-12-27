package com.lumaos.launcher.ui
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.SystemClock
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.lumaos.launcher.core.*
import com.lumaos.launcher.data.*
import kotlinx.coroutines.*
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt

data class DashboardInfo(val clock:String="",val date:String="",val weather:String?=null,val overspeed:Boolean=false)
@Composable fun rememberDashboardInfoState(settings:DashboardSettings,fix:State<Fix?>,nativeActive:Boolean,externalActive:Boolean):State<DashboardInfo>{
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    val latestFix by rememberUpdatedState(fix)
    val latestSettings by rememberUpdatedState(settings)
    val suppressSound by rememberUpdatedState(nativeActive||externalActive)
    var wall by remember{mutableLongStateOf(System.currentTimeMillis())}
    var weather by remember{mutableStateOf<WeatherReading?>(null)}
    var lastRequest by remember{mutableLongStateOf(-900000L)}
    var warning by remember{mutableStateOf(false)}
    val monitor=remember{OverspeedMonitor()}
    val client=remember{WeatherClient()}
    LaunchedEffect(lifecycle,settings){
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED){
            while(true){
                wall=System.currentTimeMillis()
                val result=monitor.update(latestFix.value,SystemClock.elapsedRealtime(),settings)
                warning=result.active
                if(result.beep&&!suppressSound){
                    // A brief notification-stream tone, never during native or external guidance.
                    runCatching{
                        val tone=ToneGenerator(AudioManager.STREAM_NOTIFICATION,45)
                        try{tone.startTone(ToneGenerator.TONE_PROP_BEEP,180);delay(220)}finally{tone.release()}
                    }
                }
                delay(1000)
            }
        }
    }
    LaunchedEffect(lifecycle,settings.weather){
        if(!settings.weather){weather=null;lastRequest=-900000L;return@LaunchedEffect}
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED){
            while(true){
                val now=SystemClock.elapsedRealtime()
                val point=latestFix.value?.takeIf{it.usable(now)}?.point
                if(point!=null&&now-lastRequest>=900000L){
                    lastRequest=now
                    try{weather=client.current(point)}catch(e:CancellationException){throw e}catch(_:Exception){}
                }
                delay(30000)
            }
        }
    }
    // Formatting and weather labels are read only by the dashboard instead of
    // invalidating Settings (or the app shell) on every telemetry/clock callback.
    return remember{derivedStateOf(structuralEqualityPolicy()){
        val current=latestSettings
        val reading=weather?.takeIf{wall-it.receivedAt in 0L..3600000L}
        val text=if(!current.weather)null else reading?.let{
            val age=((wall-it.receivedAt)/60000).coerceAtLeast(0)
            val moved=latestFix.value?.let{f->weatherGrid(f.point)!=it.point}?:true
            "${it.temperature.roundToInt()}°C · ${weatherLabel(it.code)}"+
                (it.visibilityM?.let{v->" · visibility "+if(v<1000)"${v.roundToInt()} m" else String.format(java.util.Locale.getDefault(),"%.1f km",v/1000)}?:"")+
                (it.usAqi?.let{a->" · US AQI $a (model)"}?:"")+
                if(moved||age>30)" · last location, ${age}m ago" else ""
        }?:"Weather unavailable"
        DashboardInfo(DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(wall)),DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(wall)),text,current.warning&&warning)
    }}
}
@Composable fun DashboardSettingsPanel(settings:DashboardSettings,enabled:Boolean,onChange:(DashboardSettings)->Unit){
    // Draft slider state remains stable while GPS and dashboard telemetry update.
    var speedDraft by remember(settings.speedCorrection){mutableFloatStateOf(settings.speedCorrection.toFloat())}
    var warningDraft by remember(settings.warningKmh){mutableFloatStateOf(settings.warningKmh.toFloat())}
    Column(verticalArrangement=Arrangement.spacedBy(6.dp)){
        Text("Dashboard",style=MaterialTheme.typography.titleLarge)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){Text("Online weather");Switch(settings.weather,{onChange(settings.copy(weather=it))},modifier=Modifier.testTag("dashboard-weather"),enabled=enabled)}
        Text("Optional: sends rounded location to Open-Meteo.com every 15 minutes while visible. Non-commercial free service. Weather, visibility and US AQI are model estimates, not vehicle sensors or an official Indian AQI reading. Some fields may be unavailable. Data: Open-Meteo / CAMS.",style=MaterialTheme.typography.bodySmall)
        Text("Display speed correction: ${speedDraft.roundToInt()}%")
        Slider(speedDraft,{speedDraft=it},modifier=Modifier.testTag("dashboard-speed-correction"),onValueChangeFinished={onChange(settings.copy(speedCorrection=speedDraft.roundToInt()))},valueRange=-10f..10f,steps=19,enabled=enabled)
        Text("Display calibration only; actual GPS speed is used for navigation and warnings.",style=MaterialTheme.typography.bodySmall)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){Text("Overspeed warning");Switch(settings.warning,{onChange(settings.copy(warning=it))},enabled=enabled)}
        Text("Personal warning threshold: ${warningDraft.roundToInt()} km/h")
        Slider(warningDraft,{warningDraft=it},onValueChangeFinished={onChange(settings.copy(warningKmh=warningDraft.roundToInt()))},valueRange=20f..160f,steps=27,enabled=enabled&&settings.warning)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){Text("Short warning sound");Switch(settings.sound,{onChange(settings.copy(sound=it))},enabled=enabled&&settings.warning)}
        Text("Personal threshold, not verified legal speed limit. Sound is suppressed during navigation guidance. Passengers can change these preferences without GPS.",style=MaterialTheme.typography.bodySmall)
    }
}
