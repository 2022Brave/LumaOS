package com.lumaos.launcher.core
import org.junit.Assert.*
import org.junit.Test
class MarkerTrackingTest{
    @Test fun stationaryJitterIsFilteredButLossClears(){
        val tracker=MarkerTracking()
        val a=Fix(Coordinates(29.9,78.1),10f,0f,1000L)
        val b=a.copy(point=offsetPoint(a.point,90.0,2.0),receivedAtMs=2000L)
        assertEquals(a.point,tracker.update(a))
        assertEquals(a.point,tracker.update(b))
        assertNull(tracker.update(null))
        assertEquals(b.point,tracker.update(b))
    }
    @Test fun movementNeverPinsMarkerToOldLocation(){
        val tracker=MarkerTracking()
        val a=Fix(Coordinates(29.9,78.1),10f,0f,1000L)
        tracker.update(a)
        val b=a.copy(point=offsetPoint(a.point,90.0,2.0),speedKmh=20f,receivedAtMs=2000L)
        assertEquals(b.point,tracker.update(b))
    }
}
