package com.lumaos.launcher.core

import org.junit.Assert.*
import org.junit.Test

class SpaceGridTest{
    @Test fun normalizedLayoutRoundTripsAndRejectsCorruption(){
        val landscape=defaultSpaceGrid(LumaSpace.COCKPIT,false)
        val portrait=defaultSpaceGrid(LumaSpace.COCKPIT,true)
        assertNotEquals(landscape,portrait)
        assertEquals(landscape,restoreSpaceGrid(encodeSpaceGrid(landscape)))
        assertNull(restoreSpaceGrid("SPEED:0:0:3:3;MEDIA:2:2:2:2"))
        assertNull(restoreSpaceGrid("SPEED:-1:0:2:2"))
        assertNull(restoreSpaceGrid("CLOCK:0:0:2:2;CLOCK:2:2:2:2"))
    }
    @Test fun resizingAndMovingCannotOverlapOrLeaveCanvas(){
        val full=defaultSpaceGrid(LumaSpace.COCKPIT,false)
        assertEquals(full,changeSpaceTile(full,full.first().copy(w=3)))
        assertEquals(full,changeSpaceTile(full,full.first().copy(x=-1)))
        val smaller=changeSpaceTile(full,full.first().copy(h=2))
        assertNotEquals(full,smaller)
        val added=addSpaceTile(smaller,SpaceTile.CLOCK)
        assertEquals(3,added.size)
        assertTrue(validSpaceGrid(added))
    }
    @Test fun compactOrLargeFontUsesOriginalSpace(){
        val grid=defaultSpaceGrid(LumaSpace.COCKPIT,false)
        assertTrue(spaceGridFits(grid,700f,350f,1f))
        assertFalse(spaceGridFits(grid,240f,350f,1f))
        assertFalse(spaceGridFits(grid,700f,350f,1.5f))
    }
    @Test fun directDropCanSwapEqualSlotsWithoutResizing(){
        val grid=defaultSpaceGrid(LumaSpace.COCKPIT,false)
        val first=grid[0];val second=grid[1]
        val swapped=dropSpaceTile(grid,first.copy(x=second.x,y=second.y))
        assertEquals(first.copy(x=second.x,y=second.y),swapped[0])
        assertEquals(second.copy(x=first.x,y=first.y),swapped[1])
        assertTrue(validSpaceGrid(swapped))
        assertEquals(grid,dropSpaceTile(grid,first.copy(x=1)))
        assertEquals(grid,dropSpaceTile(grid,first.copy(x=2,w=2,h=2)))
        assertEquals(swapped,swapSpaceTiles(grid,first.tile,second.tile))
    }
    @Test fun weatherTilesPersistWithoutChangingOldLayouts(){
        val initial=listOf(SpaceTileRect(SpaceTile.SPEED,0,0,2,2))
        val expanded=addSpaceTile(initial,SpaceTile.WEATHER)
        assertEquals(2,expanded.size)
        assertEquals(expanded,restoreSpaceGrid(encodeSpaceGrid(expanded)))
        assertEquals(initial,restoreSpaceGrid("SPEED:0:0:2:2"))
    }
}
