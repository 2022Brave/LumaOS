package com.lumaos.launcher.core
import org.junit.Assert.*
import org.junit.Test
class ObdTelemetryTest {
    @Test fun readsRealPositiveResponses(){assertEquals(2140f,obdValue("010C\r41 0C 21 70\r>",obdParameters.first{it.pid==0x0C})!!,0.001f);assertEquals(91f,obdValue("410583",obdParameters.first{it.pid==5})!!,0.001f)}
    @Test fun rejectsEchoAndMalformed(){val p=obdParameters.first{it.pid==12};assertNull(obdValue("010C\rNO DATA",p));assertNull(obdValue("410C21",p));assertNull(obdValue("410D2170",p));assertNull(obdValue("410CXX70",p))}
    @Test fun supportedMaskAndStaleReading(){assertEquals(setOf(1,32),obdSupported("41 00 80 00 00 01",0));assertNull(obdSupported("NO DATA",0));assertNull(freshObd(ObdReading(70f,1000),14000));assertEquals(70f,freshObd(ObdReading(70f,1000),1100)!!,0f)}
}
