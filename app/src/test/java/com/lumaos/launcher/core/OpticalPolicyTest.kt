package com.lumaos.launcher.core
import org.junit.Assert.*
import org.junit.Test
class OpticalPolicyTest{
    @Test fun onlySupportedBudgetAndHardware(){
        assertTrue(artworkRefractionAllowed(33,2,1000,800,true))
        assertFalse(artworkRefractionAllowed(30,3,1000,800,true))
        assertFalse(artworkRefractionAllowed(35,1,1000,800,true))
        assertFalse(artworkRefractionAllowed(35,3,1000,800,false))
    }
    @Test fun boundedAllocation(){
        assertFalse(artworkRefractionAllowed(35,3,2048,2048,true))
        assertFalse(artworkRefractionAllowed(35,3,0,800,true))
        assertFalse(artworkRefractionAllowed(35,3,3000,100,true))
    }
    @Test fun flatAndPerspectiveCamera(){assertEquals(0.0,preferredMapTilt(false),0.0);assertEquals(45.0,preferredMapTilt(true),0.0)}
}
