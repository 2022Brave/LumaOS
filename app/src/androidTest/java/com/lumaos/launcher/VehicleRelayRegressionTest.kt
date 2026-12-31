package com.lumaos.launcher

import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.lumaos.launcher.core.ObdReading
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class VehicleRelayRegressionTest {
    @Test fun phoneScannerIsVisibleButNeverBecomesLocalAndClearsOnDisconnect(){
        InstrumentationRegistry.getInstrumentation().runOnMainSync{
            ObdBridge.disconnect()
            val now=SystemClock.elapsedRealtime()
            try{
                ObdBridge.phoneSnapshot(ObdState(connected=true,detail="Read-only OBD-II via phone",
                    supported=setOf(0x0C,0x0D),readings=mapOf(0x0C to ObdReading(1800f,now),0x0D to ObdReading(40f,now-9000)),fromPhone=true))
                assertTrue(ObdBridge.state.value.fromPhone)
                assertFalse(ObdBridge.localState.value.connected)
                assertEquals(1800f,ObdBridge.state.value.value(0x0C,now)!!,0f)
                assertNull(ObdBridge.state.value.value(0x0D,now))
                assertEquals(1,ObdBridge.state.value.health(now).live)
                assertEquals(1,ObdBridge.state.value.health(now).stale)
                ObdBridge.phoneSnapshot(null)
                assertFalse(ObdBridge.state.value.connected)
                assertNull(ObdBridge.state.value.value(0x0C,now))
            }finally{ObdBridge.phoneSnapshot(null);ObdBridge.disconnect()}
        }
    }
}
