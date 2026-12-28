package com.lumaos.launcher.core

import org.junit.Assert.*
import org.junit.Test

class ObdMultiEcuTest {
    @Test fun unionsAdvertisedMasksFromMultipleControllers(){
        assertEquals(setOf(1,2,32),obdSupported("410080000000\r410040000001\r>",0))
    }
    @Test fun rejectsConflictingResponseRatherThanGuessing(){
        val speed=obdParameters.first{it.pid==0x0D}
        assertNull(obdValue("410D24\r410D30\r>",speed))
        assertEquals(36f,obdValue("410D24\r410D24\r>",speed)!!,0.0001f)
        assertNull(obdValue("NO DATA\r>",speed))
    }
    @Test fun decodesSupportedTorqueAndRatio(){
        val torque=obdParameters.first{it.pid==0x62}
        val reference=obdParameters.first{it.pid==0x63}
        val ratio=obdParameters.first{it.pid==0x44}
        assertEquals(25f,obdValue("416296",torque)!!,0.0001f)
        assertEquals(250f,obdValue("416300FA",reference)!!,0.0001f)
        assertEquals(1f,obdValue("41448000",ratio)!!,0.0001f)
    }
}
