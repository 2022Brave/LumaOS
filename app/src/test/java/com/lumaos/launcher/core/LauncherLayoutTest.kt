package com.lumaos.launcher.core

import org.junit.Assert.*
import org.junit.Test

class LauncherLayoutTest {
    @Test fun palmBayAndTabletsKeepSingleDockRow(){
        assertEquals(listOf(7),launcherDockRows(711f,7))
        assertEquals(listOf(7),launcherDockRows(348f,7))
    }
    @Test fun narrowerPhonesKeepEveryDestination(){
        assertEquals(listOf(4,3),launcherDockRows(320f,7))
        assertEquals(listOf(4,3),launcherDockRows(347f,7))
        for(w in 160..900){
            val rows=launcherDockRows(w.toFloat(),7)
            assertEquals(7,rows.sum())
            assertTrue(rows.all{(w-12f)/it>=48f})
            assertTrue(rows.max()-rows.min()<=1)
        }
    }
}
