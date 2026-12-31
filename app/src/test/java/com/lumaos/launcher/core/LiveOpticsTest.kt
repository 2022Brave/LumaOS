package com.lumaos.launcher.core
import org.junit.Assert.*
import org.junit.Test
class LiveOpticsTest{
    @Test fun rotationChangesProjectionAndKeepsFiniteGeometry(){
        val a=VehicleGeometry.projected(45.0,0.0)
        val b=VehicleGeometry.projected(45.0,90.0)
        assertEquals(a.size,b.size)
        assertNotEquals(a,b)
        assertTrue(b.flatMap{it.points}.all{it.x.isFinite()&&it.y.isFinite()&&it.depth.isFinite()})
        assertEquals(a,VehicleGeometry.projected(45.0,Double.NaN))
    }
    @Test fun glassReadbackIsBoundedAndStationary(){
        assertTrue(mapGlassCaptureAllowed(35,2,800,600,true,false))
        assertFalse(mapGlassCaptureAllowed(30,3,800,600,true,false))
        assertFalse(mapGlassCaptureAllowed(35,1,800,600,true,false))
        assertFalse(mapGlassCaptureAllowed(35,3,800,600,true,true))
        assertFalse(mapGlassCaptureAllowed(35,3,2000,1000,true,false))
        assertTrue(mapGlassCaptureAllowed(35,3,1440,3200,true,false,mapOpticalPixelBudget(8192L)))
        assertFalse(mapGlassCaptureAllowed(35,3,1440,3200,true,false,mapOpticalPixelBudget(4096L)))
        assertFalse(mapGlassCaptureAllowed(35,3,3400,3000,true,false,Long.MAX_VALUE))
    }
    @Test fun viewportResizeCanForceSameFixFraming(){
        val tracker=MapTracking()
        val fix=Fix(Coordinates(29.9,78.1),10f,0f,0L)
        assertNotNull(tracker.update(fix,true))
        assertNull(tracker.update(fix,true))
        assertNotNull(tracker.update(fix,true,force=true))
    }
}
