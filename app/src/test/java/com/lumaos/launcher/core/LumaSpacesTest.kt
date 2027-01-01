package com.lumaos.launcher.core

import org.junit.Assert.*
import org.junit.Test

class LumaSpacesTest {
    @Test fun defaultsAndLegacyPreferencesAreSafe(){
        assertEquals(defaultSpaceOrder,restoreSpaceOrder(null))
        assertEquals(listOf(LumaSpace.NAVIGATION),restoreSpaceOrder(""))
        assertEquals(listOf(LumaSpace.NAVIGATION,LumaSpace.MUSIC,LumaSpace.VEHICLE),restoreSpaceOrder("MUSIC,removed,MUSIC,VEHICLE"))
        assertEquals(LumaSpace.NAVIGATION,selectedSpace(listOf(LumaSpace.NAVIGATION),"MUSIC"))
    }
    @Test fun optionalSpacesCanBeDisabledAndReorderedWithoutRemovingNavigation(){
        val reduced=setSpaceEnabled(defaultSpaceOrder,LumaSpace.ROAD,false)
        assertFalse(LumaSpace.ROAD in reduced)
        assertEquals(reduced,setSpaceEnabled(reduced,LumaSpace.NAVIGATION,false))
        val restored=setSpaceEnabled(reduced,LumaSpace.ROAD,true)
        assertEquals(LumaSpace.ROAD,restored.last())
        assertEquals(LumaSpace.ROAD,moveSpace(restored,LumaSpace.ROAD,-1)[restored.lastIndex-1])
        assertEquals(restored,moveSpace(restored, LumaSpace.ROAD,1))
    }
    @Test fun dedicatedSwipeRequiresDeliberateDistanceOrVelocity(){
        assertEquals(1,spaceSwipeStep(-70f,-100f))
        assertEquals(-1,spaceSwipeStep(22f,900f))
        assertEquals(0,spaceSwipeStep(-22f,900f))
        assertEquals(0,spaceSwipeStep(4f,2000f))
        assertEquals(0,spaceSwipeStep(Float.NaN,900f))
    }
    @Test fun snappingNeverWrapsOrEscapesEnabledOrder(){
        assertEquals(0,spaceTarget(0,-1,5))
        assertEquals(4,spaceTarget(4,1,5))
        assertEquals(2,spaceTarget(1,1,5))
        assertEquals(0,spaceTarget(5,1,0))
    }
}
