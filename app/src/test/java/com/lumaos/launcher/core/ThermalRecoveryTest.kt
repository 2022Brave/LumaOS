package com.lumaos.launcher.core
import org.junit.Assert.assertEquals
import org.junit.Test
class ThermalRecoveryTest{
    @Test fun escalationImmediateAndRecoveryDelayed(){
        val r=ThermalRecovery()
        assertEquals(0,r.update(0,0))
        assertEquals(4,r.update(4,3000))
        assertEquals(4,r.update(1,6000))
        assertEquals(4,r.update(1,35999))
        assertEquals(1,r.update(1,36000))
        assertEquals(3,r.update(3,36001))
    }
    @Test fun changingTemperatureRestartsCooling(){
        val r=ThermalRecovery()
        assertEquals(3,r.update(3,0))
        assertEquals(3,r.update(1,3000))
        assertEquals(3,r.update(2,32000))
        assertEquals(3,r.update(2,33000))
        assertEquals(2,r.update(2,62000))
    }
    @Test fun missingTelemetryDoesNotCancelKnownThermalConstraint(){
        val r=ThermalRecovery()
        assertEquals(0,r.unavailable())
        r.update(4,0);r.update(0,1000)
        assertEquals(4,r.unavailable())
        assertEquals(4,r.update(0,60000))
        assertEquals(0,r.update(0,90000))
    }
    @Test fun backgroundGapDoesNotCount(){
        val r=ThermalRecovery()
        r.update(4,0);r.update(0,1000);r.interrupt()
        assertEquals(4,r.update(0,60000))
        assertEquals(0,r.update(0,90000))
    }
}
