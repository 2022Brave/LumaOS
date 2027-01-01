package com.lumaos.launcher.core

import java.io.Closeable
import java.util.concurrent.CancellationException
import org.junit.Assert.*
import org.junit.Test

class PhoneLinkRecoveryTest {
    private class FakeSocket(private val failClose:Boolean=false):Closeable{
        var closes=0
        override fun close(){closes++;if(failClose)error("Vendor close failure")}
    }

    @Test fun retryClosesAttemptButAllowsNextConnection(){
        val resources=PhoneLinkResources()
        val listener=resources.own(FakeSocket())
        val rejected=resources.own(FakeSocket())
        resources.release(rejected)
        val accepted=resources.own(FakeSocket())
        resources.release(listener)
        resources.closeAttempt()
        assertEquals(1,listener.closes)
        assertEquals(1,rejected.closes)
        assertEquals(1,accepted.closes)
        val retry=resources.own(FakeSocket())
        resources.stop()
        resources.stop()
        assertEquals(1,retry.closes)
    }

    @Test fun lateSocketAfterStopIsClosedAndCannotBeUsed(){
        val resources=PhoneLinkResources()
        resources.stop()
        val late=FakeSocket()
        try{resources.own(late);fail("Stopped link must reject late sockets")}
        catch(_:CancellationException){}
        assertEquals(1,late.closes)
    }

    @Test fun unsupportedCloseDoesNotLeakOtherResources(){
        val resources=PhoneLinkResources()
        val first=resources.own(FakeSocket(true))
        val second=resources.own(FakeSocket())
        resources.closeAttempt()
        assertEquals(1,first.closes)
        assertEquals(1,second.closes)
    }

    @Test fun idleAndUnknownCapabilityAreDifferentFromLostPairing(){
        assertEquals(LinkRetryDecision.RETRY,linkRetryDecision(true,true,true,true))
        assertEquals(LinkRetryDecision.RADIO_OFF,linkRetryDecision(true,true,false,null))
        assertTrue(LinkRetryDecision.RADIO_OFF.retryable)
        assertEquals(LinkRetryDecision.STATUS_UNAVAILABLE,linkRetryDecision(true,true,null,null))
        assertEquals(LinkRetryDecision.STATUS_UNAVAILABLE,linkRetryDecision(true,true,true,null))
        assertTrue(LinkRetryDecision.STATUS_UNAVAILABLE.retryable)
        assertEquals(LinkRetryDecision.DEVICE_UNPAIRED,linkRetryDecision(true,true,true,false))
        assertFalse(LinkRetryDecision.DEVICE_UNPAIRED.retryable)
        assertEquals(LinkRetryDecision.PERMISSION_REVOKED,linkRetryDecision(false,true,true,true))
        assertFalse(LinkRetryDecision.PERMISSION_REVOKED.retryable)
        assertEquals(LinkRetryDecision.NO_ADAPTER,linkRetryDecision(true,false,null,null))
    }

    @Test fun periodicSnapshotBacklogIsCoalescedToOneDrain(){
        val mailbox=LatestPhoneSnapshot<String>()
        assertTrue(mailbox.offer("first",1000))
        assertFalse(mailbox.offer("second",2000))
        assertFalse(mailbox.offer("latest",3000))
        assertEquals(3000L,mailbox.lastReceivedAt)
        assertEquals("latest",mailbox.take(3100))
        assertNull(mailbox.take(3101))
        assertTrue(mailbox.offer("next",3500))
        assertEquals("next",mailbox.take(3600))
    }

    @Test fun staleOrFutureSnapshotIsNeverDelivered(){
        val mailbox=LatestPhoneSnapshot<String>()
        assertTrue(mailbox.offer("stale",1000))
        assertNull(mailbox.take(5001))
        assertTrue(mailbox.offer("future",6000))
        assertNull(mailbox.take(5999))
        assertTrue(mailbox.offer("fresh",6000))
        assertEquals("fresh",mailbox.take(10000))
        assertFalse(PhoneLinkPolicy.freshSnapshot(0,1000))
        assertTrue(PhoneLinkPolicy.fresh(1000,6000)) // transport can be alive while snapshot is stale
        assertFalse(PhoneLinkPolicy.freshSnapshot(1000,6000))
    }
}
