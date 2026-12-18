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
