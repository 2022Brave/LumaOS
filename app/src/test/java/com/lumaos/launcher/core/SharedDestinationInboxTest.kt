package com.lumaos.launcher.core

import org.junit.Assert.*
import org.junit.Test

class SharedDestinationInboxTest {
    @Test fun newestExplicitShareSurvivesAnOlderReviewOrDismiss(){
        val inbox=SharedDestinationInbox()
        assertTrue(inbox.offer("First destination"))
        assertTrue(inbox.offer("Second destination"))
        assertFalse(inbox.claim("First destination"))
        assertEquals("Second destination",inbox.value.value)
        assertTrue(inbox.claim("Second destination"))
        assertNull(inbox.value.value)
        assertFalse(inbox.claim("Second destination"))
    }
    @Test fun malformedInputDoesNotReplacePending(){
        val inbox=SharedDestinationInbox()
        assertTrue(inbox.offer("  New Delhi\n  Station "))
        assertEquals("New Delhi Station",inbox.value.value)
        assertFalse(inbox.offer("ab"))
        assertFalse(inbox.offer("x".repeat(181)))
        assertFalse(inbox.offer("bad\u0000text"))
        assertEquals("New Delhi Station",inbox.value.value)
    }
    @Test fun sessionClearRemovesPending(){
        val inbox=SharedDestinationInbox()
        inbox.offer("Shared location")
        inbox.clear()
        assertNull(inbox.value.value)
    }
}
