package com.lumaos.launcher.core

import org.junit.Assert.*
import org.junit.Test

class GoogleOnlyPolicyTest{
    @Test fun noLegacyRoutingOrMapFallbackWhenGoogleIsUnavailable(){
        assertFalse(legacyNavigationPermitted())
        assertEquals(GoogleMapAvailability.KEY_MISSING,googleMapAvailability(false,true,false))
        assertEquals(GoogleMapAvailability.SERVICES_MISSING,googleMapAvailability(true,false,false))
        assertEquals(GoogleMapAvailability.LOAD_FAILED,googleMapAvailability(true,true,true))
        assertEquals(GoogleMapAvailability.READY,googleMapAvailability(true,true,false))
    }
    @Test fun validatedMapsDoesNotAuthorizeNavigation(){
        assertEquals(GoogleGuidanceAvailability.SDK_NOT_LINKED,googleGuidanceAvailability(false,false,true,true))
        assertEquals(GoogleGuidanceAvailability.NOT_AUTHORIZED,googleGuidanceAvailability(true,false,true,true))
        assertEquals(GoogleGuidanceAvailability.KEY_MISSING,googleGuidanceAvailability(true,true,false,true))
        assertEquals(GoogleGuidanceAvailability.SERVICES_MISSING,googleGuidanceAvailability(true,true,true,false))
        assertEquals(GoogleGuidanceAvailability.READY,googleGuidanceAvailability(true,true,true,true))
    }
    @Test fun selectedPlaceRequiresValidIdentifierAndCoordinates(){
        assertNull(googlePlaceSelection(null,28.0,77.0))
        assertNull(googlePlaceSelection(" ",28.0,77.0))
        assertNull(googlePlaceSelection("place",Double.NaN,77.0))
        assertNull(googlePlaceSelection("place",91.0,77.0))
        assertNull(googlePlaceSelection("place",-30.0,181.0))
        assertEquals(GooglePlaceSelection("place",Coordinates(28.0,77.0)),googlePlaceSelection("place",28.0,77.0))
    }
    @Test fun detailsMustMatchRequestedIdentifier(){
        assertNull(googleVerifiedPlaceSelection("requested","different",28.0,77.0))
        assertNull(googleVerifiedPlaceSelection("requested",null,28.0,77.0))
        assertNull(googleVerifiedPlaceSelection(null,null,28.0,77.0))
        assertNull(googleVerifiedPlaceSelection("requested","requested",Double.NaN,77.0))
        assertEquals(GooglePlaceSelection("requested",Coordinates(28.0,77.0)),
            googleVerifiedPlaceSelection("requested","requested",28.0,77.0))
    }
}
