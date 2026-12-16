package com.lumaos.launcher.core
import org.junit.Assert.*
import org.junit.Test
class MapViewportMemoryTest{
    @Test fun worldCameraCannotEraseStreetViewport(){
        val m=MapViewportMemory()
        val point=Coordinates(29.9,78.1)
        m.remember(point,15.5,0.0,0.0)
        m.remember(Coordinates(0.0,0.0),0.0,0.0,0.0)
        assertEquals(point,m.initial(null,null)?.point)
        assertEquals(15.5,m.last!!.zoom,0.0)
    }
    @Test fun noLocationIsInvented(){
        val m=MapViewportMemory()
        assertNull(m.initial(null,null))
        val fix=Fix(Coordinates(29.9,78.1),10f,0f,0L)
        assertEquals(fix.point,m.initial(fix,null)?.point)
        assertNull(m.last)
    }
}
