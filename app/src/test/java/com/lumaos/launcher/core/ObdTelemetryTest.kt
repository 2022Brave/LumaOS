package com.lumaos.launcher.core
import org.junit.Assert.*
import org.junit.Test
class ObdTelemetryTest {
    @Test fun readsRealPositiveResponses(){assertEquals(2140f,obdValue("010C\r41 0C 21 70\r>",obdParameters.first{it.pid==0x0C})!!,0.001f);assertEquals(91f,obdValue("410583",obdParameters.first{it.pid==5})!!,0.001f)}
    @Test fun rejectsEchoAndMalformed(){val p=obdParameters.first{it.pid==12};assertNull(obdValue("010C\rNO DATA",p));assertNull(obdValue("410C21",p));assertNull(obdValue("410D2170",p));assertNull(obdValue("410CXX70",p))}
    @Test fun supportedMaskAndStaleReading(){assertEquals(setOf(1,32),obdSupported("41 00 80 00 00 01",0));assertNull(obdSupported("NO DATA",0));assertNull(freshObd(ObdReading(70f,1000),14000));assertEquals(70f,freshObd(ObdReading(70f,1000),1100)!!,0f)}
    @Test fun onlyReadOnlyCommandsAndValidRelayValues(){
        assertTrue(readOnlyElmCommand("010C"));assertTrue(readOnlyElmCommand("ATSP0"))
        assertFalse(readOnlyElmCommand("04"));assertFalse(readOnlyElmCommand("ATSH7E0"));assertFalse(readOnlyElmCommand("010C\r04"))
        assertEquals(ObdReading(2000f,9000),relayObdReading(0x0C,2000f,1000,10000))
        assertNull(relayObdReading(0x0C,2000f,9000,10000))
        assertNull(relayObdReading(0x2F,101f,1,10000))
        assertNull(relayObdReading(0x2F,Float.NaN,1,10000))
        assertNull(relayObdReading(0xFF,1f,1,10000))
        assertEquals(8000L,obdMaxAge(0x0D))
        assertTrue(looksLikeElmAdapter("Vgate iCar OBD"))
        assertFalse(looksLikeElmAdapter("Headphones"))
    }
    @Test fun extendedStandardPids(){
        assertEquals(60f,obdValue("411F003C",obdParameters.first{it.pid==0x1F})!!,0f)
        assertEquals(150f,obdValue("410A32",obdParameters.first{it.pid==0x0A})!!,0f)
    }
}
