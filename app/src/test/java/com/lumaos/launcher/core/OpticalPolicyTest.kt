package com.lumaos.launcher.core
import org.junit.Assert.*
import org.junit.Test
class OpticalPolicyTest{
    @Test fun artworkBudgetUsesActualHardware(){
        assertEquals(512,mediaArtworkMaxEdge(30,4096,false,1280))
        assertEquals(512,mediaArtworkMaxEdge(35,8192,true,2560))
        assertEquals(512,mediaArtworkMaxEdge(35,4096,false,1440))
        assertEquals(1024,mediaArtworkMaxEdge(35,6144,false,1440))
        assertEquals(1280,mediaArtworkMaxEdge(35,8192,false,2560))
    }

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
    @Test fun crystalTransmissionStaysOnOwnedBackgroundAndModalTextIsIsolated(){
        assertTrue(crystalPanelOpacity(.84f,true,true)<.5f)
        assertTrue(crystalPanelOpacity(.84f,false,true)>=.86f)
        assertTrue(crystalPanelOpacity(.78f,false,false)>=.90f)
        assertEquals(.98f,crystalPanelOpacity(.78f,true,true,true),.001f)
        assertEquals(.99f,crystalPanelOpacity(Float.NaN,false,false,true),.001f)
    }
}
