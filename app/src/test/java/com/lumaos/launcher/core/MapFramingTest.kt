package com.lumaos.launcher.core
import org.junit.Assert.*
import org.junit.Test
class MapFramingTest{
    private val point=Coordinates(30.0,78.0)
    private val fix=Fix(point,8f,60f,0L,0f)
    @Test fun lookAheadDoesNotModifyPosition(){
        val target=CameraTarget(point,0.0)
        val camera=forwardCameraPoint(target,fix,true,15.5,800)
        assertTrue(camera.lat>point.lat)
        assertTrue(distance(point,camera)<=151.0)
        assertEquals(point,fix.point)
    }
    @Test fun noLookAheadWhenNotFollowingReliableHeading(){
        val t=CameraTarget(point,0.0)
        assertEquals(point,forwardCameraPoint(t,fix,false,15.5,800))
        assertEquals(point,forwardCameraPoint(t,null,true,15.5,800))
        assertEquals(point,forwardCameraPoint(t,fix.copy(speedKmh=0f),true,15.5,800))
        assertEquals(point,forwardCameraPoint(t,fix,true,8.0,800))
    }
    @Test fun roadContrastDoesNotAffectLabels(){
        assertNotNull(readableRoadColor("highway-primary"))
        assertNotNull(readableRoadColor("road-minor"))
        assertNull(readableRoadColor("highway-name"))
        assertNull(readableRoadColor("waterway"))
    }
}
