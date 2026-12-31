package com.lumaos.launcher.core

import org.junit.Assert.*
import org.junit.Test

class PhoneAdvancedLinkTest {
    @Test fun boundedQueueIncludesCurrentTrack(){
        assertTrue(linkQueueWindow(0,-1).isEmpty())
        assertEquals((0..11).toList(),linkQueueWindow(100,-1).toList())
        val window=linkQueueWindow(100,48)
        assertEquals(12,window.count());assertTrue(48 in window)
        assertEquals((88..99).toList(),linkQueueWindow(100,99).toList())
    }
    @Test fun rejectsUnknownCommandsAndInvalidRevisions(){
        assertTrue(validAdvancedLinkCommand("seek",1,2,3000))
        assertTrue(validAdvancedLinkCommand("queue",1,2,42))
        assertFalse(validAdvancedLinkCommand("seek",1,0,3000))
        assertFalse(validAdvancedLinkCommand("seek",1,2,-1))
        assertFalse(validAdvancedLinkCommand("seek",1,2,Long.MAX_VALUE))
        assertFalse(validAdvancedLinkCommand("queue",1,2,-1))
        assertFalse(validAdvancedLinkCommand("launch",1,2,0))
    }
    @Test fun retriesOnlyTheSelectedBondAndWaitsForRadio(){
        assertEquals(LinkRetryDecision.RETRY,linkRetryDecision(true,true,true,true))
        assertEquals(LinkRetryDecision.RADIO_OFF,linkRetryDecision(true,true,false,false))
        assertEquals(LinkRetryDecision.DEVICE_UNPAIRED,linkRetryDecision(true,true,true,false))
        assertEquals(LinkRetryDecision.PERMISSION_REVOKED,linkRetryDecision(false,true,true,true))
        assertEquals(LinkRetryDecision.NO_ADAPTER,linkRetryDecision(true,false,false,false))
        assertEquals(4,linkFailureCount(4,500))
        assertEquals(1,linkFailureCount(4,20000))
    }
}
