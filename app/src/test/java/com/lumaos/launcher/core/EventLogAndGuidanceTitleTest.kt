package com.lumaos.launcher.core

import org.junit.Assert.*
import org.junit.Test
import java.util.TimeZone

class EventLogAndGuidanceTitleTest {
    @Test fun ringBufferRespectsCapacityAndOrdersNewestFirst() {
        val ring = EventRingBuffer(capacity = 3)
        ring.record("ext_nav", "first", nowMs = 1_000L)
        ring.record("gps", "second", nowMs = 2_000L)
        ring.record("media", "third", nowMs = 3_000L)
        ring.record("ota", "fourth", nowMs = 4_000L)

        val snap = ring.snapshot()
        assertEquals(3, snap.size)
        assertEquals("OTA", snap[0].tag)
        assertEquals("fourth", snap[0].message)
        assertEquals("MEDIA", snap[1].tag)
        assertEquals("GPS", snap[2].tag)

        val text = EventLog.format(snap, TimeZone.getTimeZone("UTC"))
        assertTrue(text.contains("[OTA] fourth"))
        assertTrue(text.contains("00:00:04"))

        ring.clear()
        assertTrue(ring.snapshot().isEmpty())
    }

    @Test fun genericNavTitleRecognizesAllSupportedPlaceholders() {
        assertTrue(isGenericNavTitle(""))
        assertTrue(isGenericNavTitle("   "))
        assertTrue(isGenericNavTitle("Maps"))
        assertTrue(isGenericNavTitle("Google Maps"))
        assertTrue(isGenericNavTitle("Waze"))
        assertTrue(isGenericNavTitle("Mappls"))
        assertTrue(isGenericNavTitle("MapmyIndia"))
        assertTrue(isGenericNavTitle("Navigation"))
        assertTrue(isGenericNavTitle("Turn-by-turn"))

        assertFalse(isGenericNavTitle("Turn right in 450 m"))
        assertFalse(isGenericNavTitle("NH-44"))
        assertFalse(isGenericNavTitle("Take exit toward Noida"))
    }
}
