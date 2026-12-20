package com.lumaos.launcher.core
import org.junit.Assert.*
import org.junit.Test
class SearchRankingTest{
    @Test fun requestedCityAndAccentedNameBeatNearbyIrrelevance(){
        val near=Coordinates(28.9,77.7)
        val wrong=Destination("Skoda Service Centre","Bratislava, Slovakia",Coordinates(48.1,17.1))
        val correct=Destination("Škoda Service Centre","Dehradun, Uttarakhand, India",Coordinates(30.3,78.0))
        val generic=Destination("Service Centre","Meerut, India",near)
        assertEquals(correct,rankSearchResults("Skoda service centre Dehradun",listOf(wrong,generic,correct),near).first())
    }
    @Test fun validatesRegionFilter(){assertTrue(validSearchCountry("IN"));assertFalse(validSearchCountry("XX"));assertFalse(validSearchCountry("in"));assertFalse(validSearchCountry("IN&foo"))}
    @Test fun noFabricatedResults(){assertTrue(rankSearchResults("service centre",emptyList(),null).isEmpty())}
    @Test fun savedFallbackRequiresEveryTermAndHandlesAccents(){
        val saved=listOf(
            Destination("Škoda Home","Noida, India",Coordinates(28.6,77.3)),
            Destination("Home","Dehradun, India",Coordinates(30.3,78.0)),
            Destination("Unrelated","Noida, India",Coordinates(28.7,77.4))
        )
        assertEquals(saved.first(),localSearchResults("Skoda Noida",saved,null).single())
        assertEquals(saved[1],localSearchResults("home dehra",saved,null).single())
        assertTrue(localSearchResults("airport delhi",saved,null).isEmpty())
    }
    @Test fun mapAndCockpitUseOverlayReveal(){assertTrue(immersiveOverlayPage("Map"));assertTrue(immersiveOverlayPage("Cockpit"));assertFalse(immersiveOverlayPage("Settings"));assertFalse(revealAfterGesture(true,true));assertTrue(revealAfterGesture(true,false))}
}
