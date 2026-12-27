package com.lumaos.launcher.core
import org.junit.Assert.*
import org.junit.Test
class PhoneLinkPolicyTest {
    @Test fun acceptsOnlySelectedBondedPeer(){
        assertTrue(PhoneLinkPolicy.acceptsPeer("AA:BB","aa:bb",true))
        assertFalse(PhoneLinkPolicy.acceptsPeer("AA:BB","AA:CC",true))
        assertFalse(PhoneLinkPolicy.acceptsPeer("AA:BB","AA:BB",false))
        assertFalse(PhoneLinkPolicy.acceptsPeer("","",true))
    }
    @Test fun rejectsOversizeAndStaleData(){
        assertFalse(PhoneLinkPolicy.validFrameSize(0))
        assertFalse(PhoneLinkPolicy.validFrameSize(Int.MAX_VALUE))
        assertTrue(PhoneLinkPolicy.validFrameSize(8192))
        assertFalse(PhoneLinkPolicy.fresh(1000,999))
        assertFalse(PhoneLinkPolicy.fresh(1000,13001))
        assertTrue(PhoneLinkPolicy.fresh(1000,13000))
    }
    @Test fun explicitMapsSharesDoNotTreatCameraCoordinatesAsDestinations(){
        assertEquals("ISBT Dehradun",sharedMapsSearch("https://www.google.com/maps/search/?api=1&query=ISBT%20Dehradun"))
        assertEquals("ISBT Dehradun",sharedMapsSearch("ISBT Dehradun\nhttps://maps.app.goo.gl/abc"))
        assertNull(sharedMapsSearch("https://maps.app.goo.gl/abc"))
        assertNull(sharedMapsSearch("https://evil.example/?query=ISBT"))
        assertNull(sharedMapsSearch("https://www.google.com/maps/@28.4,77.5,14z"))
    }
    @Test fun canonicalMapsRoutesAndPlacesAreExplicit(){
        assertEquals("India Gate",sharedMapsSearch("https://www.google.com/maps/place/India+Gate/@28.6,77.2,15z"))
        assertEquals("Haridwar",sharedMapsSearch("https://www.google.com/maps/dir/New+Delhi/Haridwar/@28.6,77.2,15z"))
        assertEquals("Haridwar",sharedMapsSearch("https://www.google.com/maps/dir/?api=1&query=Delhi&destination=Haridwar"))
        assertNull(sharedMapsSearch("https://www.google.com/maps/dir/New+Delhi/"))
        assertNull(sharedMapsSearch("https://maps.google.com.evil.test/maps?q=Delhi"))
        assertNull(trustedMapsUri("https://maps.google.com@evil.test/maps?q=Delhi"))
        assertNull(trustedMapsUri("https://www.google.com:8443/maps?q=Delhi"))
        assertNull(trustedMapsUri("http://www.google.com/maps?q=Delhi"))
        assertNull(trustedMapsUri("https://www.google.com/url?q=https://evil.test"))
        assertEquals(Coordinates(28.6,77.2),explicitSharedCoordinates("28.6, 77.2"))
        assertNull(explicitSharedCoordinates("99, 77"))
        assertNull(explicitSharedCoordinates("@28.6,77.2"))
    }
    @Test fun reconnectAndClockAreBounded(){
        assertEquals(1000L,phoneReconnectDelay(-1))
        assertEquals(15000L,phoneReconnectDelay(100))
        assertTrue(validLinkClock(1000,5000))
        assertFalse(validLinkClock(-1,5000))
        assertFalse(validLinkClock(9000,5000))
        assertFalse(validLinkClock(0,Long.MAX_VALUE))
    }
    @Test fun mediaCommandsAreAllowlisted(){
        assertFalse("launch" in PhoneLinkPolicy.commands)
        assertFalse("seek" in PhoneLinkPolicy.commands)
        assertEquals("song",PhoneLinkPolicy.text("song\u0000title",4))
    }
}
