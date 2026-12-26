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
    @Test fun mediaCommandsAreAllowlisted(){
        assertFalse("launch" in PhoneLinkPolicy.commands)
        assertFalse("seek" in PhoneLinkPolicy.commands)
        assertEquals("song",PhoneLinkPolicy.text("song\u0000title",4))
    }
}
