package com.lumaos.launcher.core

import org.junit.Assert.*
import org.junit.Test

class MapProviderPolicyTest{
    private val preferred=BaseMapPreference.GOOGLE_PREFERRED
    @Test fun eligibleConfiguredGoogleIsPreferred(){
        assertEquals(BaseMapSource.GOOGLE,chooseBaseMap(preferred,false,true,true).source)
    }
    @Test fun missingKeyKeepsFreeMapsAvailable(){
        val decision=chooseBaseMap(preferred,false,false,true)
        assertEquals(BaseMapSource.FREE,decision.source)
        assertTrue(decision.reason!!.contains("key missing"))
    }
    @Test fun headUnitWithoutPlayServicesFallsBack(){
        assertEquals(BaseMapSource.FREE,chooseBaseMap(preferred,false,true,false).source)
    }
    @Test fun googleLoadFailureFallsBackWithoutLosingRoute(){
        val decision=chooseBaseMap(preferred,false,true,true,"Tile load timeout")
        assertEquals(BaseMapSource.FREE,decision.source)
        assertEquals("Tile load timeout",decision.reason)
    }
    @Test fun userFreeAndOfflineChoicesOverrideGoogle(){
        assertEquals(BaseMapSource.FREE,chooseBaseMap(BaseMapPreference.FREE_ONLY,false,true,true).source)
        assertEquals(BaseMapSource.OFFLINE,chooseBaseMap(preferred,true,true,true).source)
    }
}
