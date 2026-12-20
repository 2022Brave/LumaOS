package com.lumaos.launcher.core
import org.junit.Assert.*
import org.junit.Test
class MapTrackingTest{
    private val origin=Coordinates(30.0,78.0)
    @Test fun shortestHeadingAcrossNorth(){assertEquals(0.0,blendHeading(350.0,10.0,.5),.001)}
    @Test fun stationaryJitterDoesNotMoveCamera(){
        val t=MapTracking()
        assertNotNull(t.update(Fix(origin,12f,0f,1000),false))
        assertNull(t.update(Fix(offsetPoint(origin,90.0,3.0),12f,0f,2000),false))
        assertNotNull(t.update(Fix(offsetPoint(origin,90.0,30.0),5f,30f,3000),false))
    }
    @Test fun tinyCameraChangesAccumulateUntilMeaningful(){
        val tracker=MapTracking()
        assertNotNull(tracker.update(Fix(origin,5f,25f,1000,0f),true))
        assertNull(tracker.update(Fix(offsetPoint(origin,0.0,.5),5f,25f,2000,.5f),true))
        assertNotNull(tracker.update(Fix(offsetPoint(origin,0.0,2.0),5f,25f,3000,0f),true))
        assertNotNull(tracker.update(Fix(offsetPoint(origin,0.0,2.0),5f,25f,3000,0f),true,force=true))
    }
    @Test fun movingHeadingExpiresButStationaryHeadingIsRetained(){
        val memory=HeadingTracking(movingGraceMs=4000,blendAmount=1.0)
        val measured=Fix(origin,5f,30f,1000,90f)
        assertEquals(90.0,memory.update(measured)!!,.001)
        assertEquals(90.0,memory.update(measured.copy(receivedAtMs=4000,bearing=null))!!,.001)
        assertNull(memory.update(measured.copy(receivedAtMs=6000,bearing=null)))
        assertEquals(90.0,memory.update(measured.copy(receivedAtMs=7000))!!,.001)
        assertEquals(90.0,memory.update(measured.copy(receivedAtMs=20000,speedKmh=0f,bearing=null))!!,.001)
        assertNull(memory.update(measured.copy(receivedAtMs=21000,accuracyM=40f,bearing=null)))
        assertNull(memory.update(null))
    }
    @Test fun headingUpCameraReturnsNorthAfterMovingCourseExpires(){
        val tracking=MapTracking()
        assertEquals(90.0,tracking.update(Fix(origin,5f,30f,1000,90f),true)!!.bearing,.001)
        assertEquals(90.0,tracking.update(Fix(offsetPoint(origin,90.0,20.0),5f,30f,4000,null),true)!!.bearing,.001)
        assertEquals(0.0,tracking.update(Fix(offsetPoint(origin,90.0,40.0),5f,30f,6000,null),true)!!.bearing,.001)
    }
    @Test fun resetsAfterLoss(){
        val t=MapTracking();val fix=Fix(origin,5f,0f,1000)
        t.update(fix,true);assertNull(t.update(null,true));assertNotNull(t.update(fix,true))
    }
    @Test fun arrowRequiresReliableMovingHeading(){
        assertNull(reliableHeading(Fix(origin,5f,0f,1000,90f)))
        assertEquals(90.0,reliableHeading(Fix(origin,5f,20f,1000,90f))!!,.001)
    }
    @Test fun directionsAreConservative(){
        assertEquals(ManoeuvreGlyph.LEFT,manoeuvreGlyph("Turn left onto Main Road"))
        assertEquals(ManoeuvreGlyph.RIGHT,manoeuvreGlyph("Keep right"))
        assertEquals(ManoeuvreGlyph.UNKNOWN,manoeuvreGlyph("Continue on Right Street"))
    }
}
