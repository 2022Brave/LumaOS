package com.lumaos.launcher.core

import org.junit.Assert.*
import org.junit.Test

class MapBackdropPolicyTest{
    @Test fun alignsPanelToNativeViewAndScaledSnapshot(){
        val map=BackdropBounds(20f,40f,800,600)
        val panel=BackdropBounds(620f,60f,160,200)
        assertEquals(BackdropCrop(1200,40,320,400),mapBackdropCrop(map,panel,1600,1200))
    }
    @Test fun rejectsPartialOutsideAndInvalidCoordinates(){
        val map=BackdropBounds(20f,40f,800,600)
        assertNull(mapBackdropCrop(map,BackdropBounds(19f,60f,160,200),800,600))
        assertNull(mapBackdropCrop(map,BackdropBounds(700f,60f,160,200),800,600))
        assertNull(mapBackdropCrop(map,BackdropBounds(Float.NaN,60f,160,200),800,600))
        assertNull(mapBackdropCrop(map,BackdropBounds(20f,40f,0,200),800,600))
        assertNull(mapBackdropCrop(map,map,0,600))
    }
    @Test fun fractionalCoordinatesStayInsideSnapshot(){
        val map=BackdropBounds(20.25f,40.25f,800,600)
        val panel=BackdropBounds(20f,40f,800,600)
        assertEquals(BackdropCrop(0,0,1000,750),mapBackdropCrop(map,panel,1000,750))
    }
    @Test fun staleCallbackCannotRepublishAfterInvalidationOrRendererReplacement(){
        val gate=MapBackdropEpoch();val old=Any();val next=Any()
        assertTrue(gate.claim(old))
        val ticket=gate.ticket(old)!!
        assertTrue(gate.accepts(old,ticket))
        assertTrue(gate.invalidate(old));assertFalse(gate.accepts(old,ticket))
        val newer=gate.ticket(old)!!
        assertTrue(gate.claim(next));assertFalse(gate.accepts(old,newer))
        assertFalse(gate.release(old));assertFalse(gate.invalidate(old))
        val last=gate.ticket(next)!!
        assertTrue(gate.accepts(next,last));assertTrue(gate.release(next))
        assertFalse(gate.accepts(next,last));assertNull(gate.ticket(next))
    }
}
