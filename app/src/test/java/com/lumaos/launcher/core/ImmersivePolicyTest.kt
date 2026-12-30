package com.lumaos.launcher.core
import org.junit.Assert.*
import org.junit.Test
class ImmersivePolicyTest{
    @Test fun onlyDrivingAndMediaPages(){listOf("Cockpit","Map","Music").forEach{assertTrue(immersivePage(it))}
        listOf("Settings","Apps","Saved","Search","Control").forEach{assertFalse(immersivePage(it))}
        assertEquals(10000L,IMMERSIVE_IDLE_MS)
    }
}
