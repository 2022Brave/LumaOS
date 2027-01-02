package com.lumaos.launcher.core

import org.junit.Assert.*
import org.junit.Test

class LumaSpacesTest {
    @Test fun defaultsAndLegacyPreferencesAreSafe(){
        assertEquals(defaultSpaceOrder,restoreSpaceOrder(null))
        assertEquals(listOf(LumaSpace.NAVIGATION),restoreSpaceOrder(""))
        assertEquals(listOf(LumaSpace.NAVIGATION,LumaSpace.MUSIC,LumaSpace.VEHICLE),restoreSpaceOrder("MUSIC,removed,MUSIC,VEHICLE"))
        assertEquals(LumaSpace.NAVIGATION,selectedSpace(listOf(LumaSpace.NAVIGATION),"MUSIC"))
    }
    @Test fun optionalSpacesCanBeDisabledAndReorderedWithoutRemovingNavigation(){
        val reduced=setSpaceEnabled(defaultSpaceOrder,LumaSpace.ROAD,false)
        assertFalse(LumaSpace.ROAD in reduced)
        assertEquals(reduced,setSpaceEnabled(reduced,LumaSpace.NAVIGATION,false))
        val restored=setSpaceEnabled(reduced,LumaSpace.ROAD,true)
        assertEquals(LumaSpace.ROAD,restored.last())
        assertEquals(LumaSpace.ROAD,moveSpace(restored,LumaSpace.ROAD,-1)[restored.lastIndex-1])
        assertEquals(restored,moveSpace(restored, LumaSpace.ROAD,1))
    }
    @Test fun dedicatedSwipeRequiresDeliberateDistanceOrVelocity(){
        assertEquals(1,spaceSwipeStep(-70f,-100f))
        assertEquals(-1,spaceSwipeStep(22f,900f))
        assertEquals(0,spaceSwipeStep(-22f,900f))
        assertEquals(0,spaceSwipeStep(4f,2000f))
        assertEquals(0,spaceSwipeStep(Float.NaN,900f))
    }
    @Test fun positionRailTracksRawDragWithoutMovingSelectionOrWrapping(){
        assertEquals(2.5f,spaceSelectorPosition(2,0f,-24f,6,true),.001f)
        assertEquals(1.75f,spaceSelectorPosition(2,-.25f,0f,6,true),.001f)
        assertEquals(2f,spaceSelectorPosition(2,.5f,-24f,6,false),.001f)
        assertEquals(0f,spaceSelectorPosition(0,0f,100f,6,true),.001f)
        assertEquals(5f,spaceSelectorPosition(5,0f,-100f,6,true),.001f)
        assertEquals(2f,spaceSelectorPosition(2,Float.NaN,Float.NaN,6,true),.001f)
        assertEquals(0f,spaceSelectorPosition(0,0f,-100f,1,true),.001f)
    }
    @Test fun snappingNeverWrapsOrEscapesEnabledOrder(){
        assertEquals(0,spaceTarget(0,-1,5))
        assertEquals(4,spaceTarget(4,1,5))
        assertEquals(2,spaceTarget(1,1,5))
        assertEquals(0,spaceTarget(5,1,0))
    }

    @Test fun customCompanionsRoundTripAndRejectDuplicatesOrCorruptValues(){
        val layouts=mapOf(LumaSpace.NAVIGATION to SpaceLayoutPreference(SpaceCompanion.MEDIA,SpaceBalance.EVEN),
            LumaSpace.ROAD to SpaceLayoutPreference(SpaceCompanion.SPEED))
        assertEquals(layouts,restoreSpaceLayouts(encodeSpaceLayouts(layouts)))
        assertTrue(restoreSpaceLayouts("MUSIC:MEDIA:EVEN;OTHER:SPEED:EVEN;ROAD:UNKNOWN:EVEN;VEHICLE:VEHICLE:PRIMARY").isEmpty())
        assertTrue(restoreSpaceLayouts("x".repeat(1025)).isEmpty())
        assertEquals(SpaceLayoutPreference(),normalizeSpaceLayout(LumaSpace.COCKPIT,SpaceLayoutPreference(SpaceCompanion.SPEED)))
    }
    @Test fun layoutKeepsMapLargeAndAdaptsToViewport(){
        val p=SpaceLayoutPreference(SpaceCompanion.MEDIA,SpaceBalance.EVEN)
        val wide=resolveSpaceSplit(LumaSpace.NAVIGATION,p,800f,400f,1f,false)!!
        assertEquals(SpaceSplitAxis.HORIZONTAL,wide.axis)
        assertTrue(wide.primaryFraction*788f>=429.99f)
        val headUnit=resolveSpaceSplit(LumaSpace.NAVIGATION,p,711f,300f,1f,false)!!
        assertEquals(SpaceSplitAxis.HORIZONTAL,headUnit.axis)
        assertTrue(headUnit.primaryFraction*699f>=429.99f)
        assertTrue((1f-headUnit.primaryFraction)*699f>=223.99f)
        assertNull(resolveSpaceSplit(LumaSpace.NAVIGATION,p,665f,300f,1f,false))
        val tall=resolveSpaceSplit(LumaSpace.NAVIGATION,p,400f,700f,1f,false)!!
        assertEquals(SpaceSplitAxis.VERTICAL,tall.axis)
        assertNull(resolveSpaceSplit(LumaSpace.NAVIGATION,p,800f,400f,1f,true))
        assertNull(resolveSpaceSplit(LumaSpace.NAVIGATION,p,800f,400f,1.5f,false))
        assertNull(resolveSpaceSplit(LumaSpace.NAVIGATION,p,320f,600f,1f,false))
        assertNull(resolveSpaceSplit(LumaSpace.NAVIGATION,p,800f,220f,1f,false))
    }
    @Test fun liveBodySwipeExcludesMapNeighborsMediaAndDriving(){
        val order=defaultSpaceOrder
        assertFalse(spaceSurfaceSwipeAllowed(order,0,emptyMap(),true,false))
        assertFalse(spaceSurfaceSwipeAllowed(order,1,emptyMap(),true,false))
        assertTrue(spaceSurfaceSwipeAllowed(order,2,emptyMap(),true,false))
        assertFalse(spaceSurfaceSwipeAllowed(order,2,emptyMap(),true,true))
        assertFalse(spaceSurfaceSwipeAllowed(order,2,emptyMap(),false,false))
        assertFalse(spaceSurfaceSwipeAllowed(order,2,mapOf(LumaSpace.ROAD to SpaceLayoutPreference(SpaceCompanion.MEDIA)),true,false))
        assertFalse(spaceSurfaceSwipeAllowed(listOf(LumaSpace.ROAD,LumaSpace.NAVIGATION),0,emptyMap(),true,false))
    }

    @Test fun customRatioPreservesLegacyPreferencesAndClampsToPaneMinima(){
        val legacy=restoreSpaceLayouts("NAVIGATION:MEDIA:EVEN")
        assertEquals(SpaceLayoutPreference(SpaceCompanion.MEDIA,SpaceBalance.EVEN),legacy[LumaSpace.NAVIGATION])
        val custom=SpaceLayoutPreference(SpaceCompanion.MEDIA,SpaceBalance.EVEN,75)
        assertEquals(custom,restoreSpaceLayouts(encodeSpaceLayouts(mapOf(LumaSpace.NAVIGATION to custom)))[LumaSpace.NAVIGATION])
        assertTrue(restoreSpaceLayouts("NAVIGATION:MEDIA:EVEN:101").isEmpty())
        assertTrue(restoreSpaceLayouts("NAVIGATION:MEDIA:EVEN:NaN").isEmpty())
        assertEquals(50,requestedSpacePrimaryPercent(SpaceLayoutPreference(SpaceCompanion.MEDIA,SpaceBalance.EVEN)))
        assertEquals(75,requestedSpacePrimaryPercent(custom))
        val wide=resolveSpaceSplit(LumaSpace.NAVIGATION,custom,711f,300f,1f,false)!!
        assertTrue(wide.primaryFraction*699f>=429.99f)
        assertTrue((1f-wide.primaryFraction)*699f>=223.99f)
        assertNull(resolveSpaceSplit(LumaSpace.NAVIGATION,custom,711f,300f,1f,true))
    }
    @Test fun reorderUsesVisibleTargetsAndPreservesNavigation(){
        val order=defaultSpaceOrder
        val centers=mapOf(LumaSpace.NAVIGATION to 30f,LumaSpace.COCKPIT to 94f,LumaSpace.ROAD to 158f,
            LumaSpace.MUSIC to Float.NaN)
        assertEquals(LumaSpace.NAVIGATION,spaceDropTarget(order,centers,25f,LumaSpace.COCKPIT))
        assertEquals(LumaSpace.COCKPIT,spaceDropTarget(order,centers,62f,LumaSpace.COCKPIT))
        assertEquals(LumaSpace.COCKPIT,spaceDropTarget(order,centers,Float.NaN,LumaSpace.COCKPIT))
        val moved=moveSpaceTo(order,LumaSpace.COCKPIT,LumaSpace.NAVIGATION)
        assertEquals(listOf(LumaSpace.COCKPIT,LumaSpace.NAVIGATION),moved.take(2))
        assertEquals(order.toSet(),moved.toSet())
        assertEquals(order,moveSpaceTo(order,LumaSpace.ROAD,LumaSpace.ROAD))
        assertEquals(order,moveSpaceTo(order,LumaSpace.NAVIGATION,LumaSpace.NAVIGATION))
    }
    @Test fun reversedPlacementAndClockRoundTripWithoutChangingOldEncoding(){
        val old=SpaceLayoutPreference(SpaceCompanion.MEDIA,SpaceBalance.EVEN,70)
        assertEquals("NAVIGATION:MEDIA:EVEN:70",encodeSpaceLayouts(mapOf(LumaSpace.NAVIGATION to old)))
        val reverse=SpaceLayoutPreference(SpaceCompanion.CLOCK,SpaceBalance.PRIMARY,null,SpacePlacement.COMPANION_FIRST)
        assertEquals(reverse,restoreSpaceLayouts(encodeSpaceLayouts(mapOf(LumaSpace.NAVIGATION to reverse)))[LumaSpace.NAVIGATION])
        val sized=reverse.copy(primaryPercent=70)
        assertEquals(sized,restoreSpaceLayouts(encodeSpaceLayouts(mapOf(LumaSpace.NAVIGATION to sized)))[LumaSpace.NAVIGATION])
        assertTrue(restoreSpaceLayouts("NAVIGATION:CLOCK:EVEN:AUTO:INVALID").isEmpty())
        assertTrue(restoreSpaceLayouts("NAVIGATION:CLOCK:EVEN:AUTO").isEmpty())
        assertNull(resolveSpaceSplit(LumaSpace.NAVIGATION,reverse,800f,400f,1f,true))
    }
    @Test fun motionNeverTraversesNativeMapOrIgnoresBudget(){
        val order=listOf(LumaSpace.COCKPIT,LumaSpace.NAVIGATION,LumaSpace.ROAD,LumaSpace.MUSIC)
        assertFalse(spacePageAnimationAllowed(order,0,3,true))
        assertFalse(spacePageAnimationAllowed(order,1,2,true))
        assertTrue(spacePageAnimationAllowed(order,2,3,true))
        assertFalse(spacePageAnimationAllowed(order,2,3,false))
        assertFalse(spacePageAnimationAllowed(order,-1,2,true))
    }
}
