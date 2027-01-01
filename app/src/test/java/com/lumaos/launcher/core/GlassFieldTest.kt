package com.lumaos.launcher.core
import org.junit.Assert.*
import org.junit.Test
class GlassFieldTest{
    @Test fun bounds(){
        assertTrue(glassFieldAllowed(1280,800,false))
        assertTrue(glassFieldAllowed(600,600,true))
        assertFalse(glassFieldAllowed(1440,1440,true))
        assertFalse(glassFieldAllowed(4000,4000,false))
        assertFalse(glassFieldAllowed(0,800,true))
    }
    @Test fun edgeIsBoundedByShortSideAndDensityLimit(){
        assertEquals(GlassEdgeGeometry(28f,24f),glassEdgeGeometry(800f,100f,28f,24f))
        val short=glassEdgeGeometry(500f,40f,100f,24f)!!
        assertEquals(20f,short.radius,.001f)
        assertEquals(11.2f,short.band,.001f)
        assertEquals(GlassEdgeGeometry(0f,24f),glassEdgeGeometry(200f,200f,0f,24f))
        assertNull(glassEdgeGeometry(0f,100f,20f,24f))
        assertNull(glassEdgeGeometry(100f,100f,Float.NaN,24f))
        assertNull(glassEdgeGeometry(100f,100f,20f,-1f))
    }
}
