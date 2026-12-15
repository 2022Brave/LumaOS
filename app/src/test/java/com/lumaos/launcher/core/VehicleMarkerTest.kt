package com.lumaos.launcher.core
import org.junit.Assert.*
import org.junit.Test
class VehicleMarkerTest{
    private val fix=Fix(Coordinates(30.0,78.0),8f,30f,1000,90f)
    @Test fun directionalMarkerUsesRealHeading(){assertEquals(90.0,vehicleMarkerHeading(fix)!!,0.001)}
    @Test fun unreliableHeadingUsesNeutralDot(){
        assertNull(vehicleMarkerHeading(null))
        assertNull(vehicleMarkerHeading(fix.copy(speedKmh=0f)))
        assertNull(vehicleMarkerHeading(fix.copy(accuracyM=30f)))
        assertNull(vehicleMarkerHeading(fix.copy(bearing=Float.NaN)))
    }
}
