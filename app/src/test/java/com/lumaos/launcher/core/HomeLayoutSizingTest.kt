package com.lumaos.launcher.core

import org.junit.Assert.*
import org.junit.Test

class HomeLayoutSizingTest{
    @Test fun priorityRowResizesWithoutWastingAvailableSpace(){
        val equal=homeRowHeights(248f,3)
        assertEquals(232f,equal.sum(),.001f)
        val large=homeRowHeights(248f,3,firstRowScale=1.25f)
        assertTrue(large.first()>equal.first())
        assertTrue(large.all{it>=64f})
        assertEquals(232f,large.sum(),.001f)
        val small=homeRowHeights(248f,3,firstRowScale=.8f)
        assertTrue(small.first()<equal.first())
        assertEquals(232f,small.sum(),.001f)
    }
    @Test fun scrollOnlyIfMinimumTargetsCannotFit(){
        assertEquals(listOf(64f,64f,64f),homeRowHeights(140f,3))
        assertEquals(listOf(64f,64f),homeRowHeights(Float.NaN,2))
    }
}
