package com.lumaos.launcher.core

import java.util.UUID
import org.junit.Assert.*
import org.junit.Test

class DestinationDeliveryTest {
    @Test fun sendingAndWritingAreNotReceipt(){
        val t=DestinationDeliveryTracker()
        val id=t.begin(true)!!
        assertTrue(validDestinationReceiptId(id))
        assertEquals(DestinationDeliveryPhase.SENDING,t.state.value.phase)
        assertNull(t.begin(true))
        t.written(id)
        assertEquals(DestinationDeliveryPhase.AWAITING_RECEIPT,t.state.value.phase)
        assertNull(t.begin(false))
        t.receipt(UUID.randomUUID().toString(),true)
        assertEquals(DestinationDeliveryPhase.AWAITING_RECEIPT,t.state.value.phase)
        t.receipt(id,true)
        assertEquals(DestinationDeliveryPhase.RECEIVED,t.state.value.phase)
        t.disconnect()
        assertEquals(DestinationDeliveryPhase.RECEIVED,t.state.value.phase)
    }

    @Test fun receiptCanRaceWriterCompletionButNotBeOverwritten(){
        val t=DestinationDeliveryTracker()
        val id=t.begin(true)!!
        t.receipt(id,false)
        t.written(id)
        t.receipt(id,true)
        t.uncertain(id)
        assertEquals(DestinationDeliveryPhase.REJECTED,t.state.value.phase)
    }

    @Test fun legacySendNeverClaimsDelivery(){
        val t=DestinationDeliveryTracker()
        val id=t.begin(false)!!
        t.receipt(id,true)
        assertEquals(DestinationDeliveryPhase.SENDING,t.state.value.phase)
        t.written(id)
        assertEquals(DestinationDeliveryPhase.SENT_WITHOUT_RECEIPT,t.state.value.phase)
        t.receipt(id,true)
        assertEquals(DestinationDeliveryPhase.SENT_WITHOUT_RECEIPT,t.state.value.phase)
    }

    @Test fun timeoutDisconnectAndStaleEventsCannotConfirmANewerSend(){
        val t=DestinationDeliveryTracker()
        val first=t.begin(true)!!
        t.written(first)
        t.uncertain(first)
        t.receipt(first,true)
        assertEquals(DestinationDeliveryPhase.NOT_CONFIRMED,t.state.value.phase)
        val second=t.begin(true)!!
        assertNotEquals(first,second)
        t.written(first);t.receipt(first,true);t.uncertain(first)
        assertEquals(DestinationDeliveryPhase.SENDING,t.state.value.phase)
        t.disconnect()
        t.written(second);t.receipt(second,true)
        assertEquals(DestinationDeliveryPhase.NOT_CONFIRMED,t.state.value.phase)
    }

    @Test fun inboxAcceptsOnlyValidDestinationAndReplayDoesNotRestoreDismissedInbox(){
        val cache=DestinationReceiptCache()
        val inbox=SharedDestinationInbox()
        val id=UUID.randomUUID().toString()
        val invalid=UUID.randomUUID().toString()
        assertFalse(cache.accept(invalid){inbox.offer("x")})
        assertTrue(cache.accept(id){inbox.offer("Synthetic destination")})
        assertEquals("Synthetic destination",inbox.value.value)
        assertTrue(inbox.claim("Synthetic destination"))
        assertTrue(cache.accept(id){fail("Duplicate must not reoffer");false})
        assertFalse(cache.accept(invalid){fail("Rejected duplicate must not reoffer");true})
        assertNull(inbox.value.value)
        assertTrue(inbox.offer("Newer destination"))
        assertTrue(cache.accept(id){fail("Replay must not replace newer inbox");false})
        assertEquals("Newer destination",inbox.value.value)
    }

    @Test fun receiptIdsAreStrictAndCacheIsBounded(){
        assertFalse(validDestinationReceiptId("not-an-id"))
        assertFalse(validDestinationReceiptId("00000000-0000-0000-0000-00000000000g"))
        assertFalse(validDestinationReceiptId("00000000-0000-0000-0000-0000000000000"))
        val cache=DestinationReceiptCache()
        val ids=List(65){UUID.randomUUID().toString()}
        ids.forEach{assertTrue(cache.accept(it){true})}
        assertTrue(cache.accept(ids.last()){fail("Most recent receipt should be cached");false})
        assertFalse(cache.accept(ids.first()){false}) // oldest has been evicted
    }
}
