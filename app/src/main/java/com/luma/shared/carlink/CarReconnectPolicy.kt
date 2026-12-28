package com.luma.shared.carlink

const val CAR_INITIAL_WINDOW_MS=120000L
const val CAR_RECOVERY_WINDOW_MS=600000L
enum class CarPeerAvailability { READY, RADIO_OFF, PERMISSION_REVOKED, UNPAIRED, NO_ADAPTER }
fun carRetryDelay(failures:Int):Long=(1000L shl failures.coerceIn(0,4)).coerceAtMost(15000L)

/** Authorization lasts only for the explicitly started foreground session.
 * Monotonic time bounds initial pairing and each disconnected recovery window. */
class CarRetryWindow(started:Long){
    private var until=started+CAR_INITIAL_WINDOW_MS
    var authorized=false
        private set
    var connected=false
        private set
    fun remaining(now:Long)=if(connected)CAR_RECOVERY_WINDOW_MS else (until-now).coerceAtLeast(0)
    fun ready(){authorized=true;connected=true}
    fun lost(now:Long){if(connected){connected=false;until=now+CAR_RECOVERY_WINDOW_MS}}
}
