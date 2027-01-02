package com.lumaos.launcher.core

import org.junit.Assert.*
import org.junit.Test

class SpaceProfilesTest {
    @Test fun allPresetsKeepNavigationReachableAndEncodeCanonically(){
        for(preset in SpacePreset.entries){
            val w=preset.workspace()
            assertEquals(defaultSpaceOrder.toSet(),w.order.toSet())
            assertEquals(w.order.size,w.order.distinct().size)
            assertTrue(w.selected in w.order)
            val named=NamedSpaceProfile(preset.label,w)
            assertEquals(named,restoreNamedSpaceProfile(encodeNamedSpaceProfile(named)))
        }
        assertEquals(LumaSpace.MUSIC,SpacePreset.PARKED_MEDIA.workspace().selected)
        assertEquals(LumaSpace.COCKPIT,SpacePreset.INSTRUMENTS.workspace().selected)
    }

    @Test fun customProfileRetainsHiddenPageCanvasAndPanePlacement(){
        val order=setSpaceEnabled(defaultSpaceOrder,LumaSpace.ROAD,false)
        val layouts=mapOf(LumaSpace.NAVIGATION to SpaceLayoutPreference(SpaceCompanion.MEDIA,
            SpaceBalance.PRIMARY,70,SpacePlacement.COMPANION_FIRST))
        val grids=mapOf(LumaSpace.COCKPIT to defaultSpaceGrid(LumaSpace.COCKPIT,false),
            LumaSpace.ROAD to defaultSpaceGrid(LumaSpace.ROAD,true))
        val named=NamedSpaceProfile("Kylaq touring",SpaceWorkspace(order,layouts,grids,LumaSpace.MUSIC))
        assertEquals(named,restoreNamedSpaceProfile(encodeNamedSpaceProfile(named)))
        assertEquals(grids,restoreSpaceGridMap(encodeSpaceGridMap(grids)))
    }

    @Test fun corruptRecordsNeverReplaceValidWorkspace(){
        val raw=encodeNamedSpaceProfile(NamedSpaceProfile("Test",SpacePreset.MAP_FIRST.workspace()))
        assertNull(restoreNamedSpaceProfile(raw.replaceFirst("1\n","2\n")))
        assertNull(restoreNamedSpaceProfile(raw.replace("NAVIGATION,COCKPIT","COCKPIT")))
        assertNull(restoreNamedSpaceProfile(raw.replace("1\nTest\nNAVIGATION","1\nTest\nMISSING")))
        assertNull(restoreNamedSpaceProfile(raw+"NAVIGATION~PRIMARY:0:0:4:4"))
        assertNull(restoreSpaceGridMap("COCKPIT~SPEED:0:0:4:4|COCKPIT~CLOCK:0:0:4:4"))
        assertNull(restoreSpaceGridMap("MUSIC~MEDIA:0:0:4:4;SPEED:0:0:2:2"))
    }

    @Test fun explicitResetIsNotAnAbsentLegacyPreference(){
        assertNull(restoreSpaceGridMap(null))
        assertEquals(emptyMap<LumaSpace,List<SpaceTileRect>>(),restoreSpaceGridMap(""))
        assertEquals("",encodeSpaceGridMap(emptyMap()))
        assertEquals("Kylaq",validSpaceProfileName(" Kylaq "))
        assertNull(validSpaceProfileName("Bad\nName"))
        assertNull(validSpaceProfileName("x".repeat(25)))
        assertNull(validSpaceProfileName("  "))
        assertNotEquals(spaceProfileKey("spaces_portrait_v1",1),spaceProfileKey("spaces_landscape_v1",1))
    }
}
