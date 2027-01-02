package com.lumaos.launcher.core

import org.junit.Assert.*
import org.junit.Test

class OpenNavigationPolicyTest{
    @Test fun locationMustBeFreshAccurateAndMonotonic(){
        val now=30_000_000_000L
        assertTrue(openFixUsable(28.0,77.0,15f,now-1_000_000_000L,now))
        assertFalse(openFixUsable(28.0,77.0,15f,now-11_000_000_000L,now))
        assertFalse(openFixUsable(28.0,77.0,15f,now+1,now))
        assertFalse(openFixUsable(28.0,77.0,51f,now,now))
        assertFalse(openFixUsable(Double.NaN,77.0,5f,now,now))
        assertFalse(openFixUsable(28.0,181.0,5f,now,now))
    }
    @Test fun explicitDestinationInputOnly(){
        assertEquals("New Delhi",externalDestination(" New Delhi "))
        assertNull(externalDestination(" "))
        assertNull(externalDestination("x".repeat(257)))
        assertNull(externalDestination("a\nb"))
    }
}
