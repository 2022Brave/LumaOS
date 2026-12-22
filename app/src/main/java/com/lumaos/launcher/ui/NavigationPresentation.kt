package com.lumaos.launcher.ui

import android.os.SystemClock
import androidx.compose.runtime.*
import com.lumaos.launcher.LumaViewModel
import com.lumaos.launcher.core.*

/** High-frequency telemetry stays in derived state until a visible consumer reads it.
 * The shell subscribes only to route/session topology, not each GPS coordinate or ETA. */
@Stable
internal class NavigationPresentation(
    val valid:State<Fix?>,
    val native:State<LumaViewModel.NativeState>,
    val guidance:State<Guidance?>,
    val externalActive:State<Boolean>,
    val hasRoute:State<Boolean>,
    val busy:State<Boolean>,
    val activeProviders:State<Set<Provider>> = mutableStateOf(emptySet())
)

@Composable internal fun rememberNavigationPresentation(
    fixes:State<Fix?>,tick:State<Long>,rawNative:State<LumaViewModel.NativeState>,
    external:State<ExternalNavigationSession>,elapsed:()->Long=SystemClock::elapsedRealtime
):NavigationPresentation{
    // Read actual elapsed time as well as the observable tick: a new GPS callback
    // can precede the next tick. The tick also expires an unchanged measurement.
    val clock by rememberUpdatedState(elapsed)
    return remember(fixes,tick,rawNative,external){
        val valid=derivedStateOf(structuralEqualityPolicy()){currentDisplayFix(fixes.value,tick.value,clock())}
        val active=derivedStateOf(structuralEqualityPolicy()){external.value.active}
        val guidance=derivedStateOf(structuralEqualityPolicy()){external.value.guidance}
        val activeProviders=derivedStateOf(structuralEqualityPolicy()){external.value.activeProviders}
        val hasRoute=derivedStateOf(structuralEqualityPolicy()){!active.value&&rawNative.value.route!=null}
        val busy=derivedStateOf(structuralEqualityPolicy()){!active.value&&rawNative.value.busy}
        val native=derivedStateOf(structuralEqualityPolicy()){
            val raw=rawNative.value
            when{
                active.value->LumaViewModel.NativeState()
                raw.route==null||raw.progress?.arrived==true->raw
                valid.value==null->raw.copy(progress=(raw.progress?:Progress()).copy(
                    gpsLost=true,offRoute=false,turnDistanceM=null,remainingM=null,remainingS=null,
                    mappedLimitKmh=null,roadName=null,roadRef=null,matchAmbiguous=false,nextManoeuvre=null))
                else->raw
            }
        }
        NavigationPresentation(valid,native,guidance,active,hasRoute,busy,activeProviders)
    }
}
