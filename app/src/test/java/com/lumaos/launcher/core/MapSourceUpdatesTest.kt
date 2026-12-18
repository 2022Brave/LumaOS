package com.lumaos.launcher.core
import org.junit.Assert.*
import org.junit.Test
class MapSourceUpdatesTest{
    @Test fun onlyChangedPayloadsReachNativeSource(){
        val cache=MapSourceUpdates()
        assertTrue(cache.changed("gps","point A"))
        assertFalse(cache.changed("gps","point A"))
        assertTrue(cache.changed("heading","point A"))
        assertTrue(cache.changed("gps",""))
        assertFalse(cache.changed("gps",""))
        cache.clear()
        assertTrue(cache.changed("gps",""))
    }
}
