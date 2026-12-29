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
}
