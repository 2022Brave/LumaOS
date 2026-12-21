package com.lumaos.launcher.core
import org.junit.Assert.*
import org.junit.Test

class DisplayStabilityTest{
    @Test fun fourGigabyteAndroidHeadUnitGetsConservativeMotion(){
        val device=DeviceBudget(4096,false,false,0,listOf(60f,90f,120f))
        val budget=PerformancePolicy.select(PerformanceMode.ULTRA,MotionMode.CINEMATIC,device,true)
        assertEquals(1,budget.level)
        assertEquals(60f,budget.refreshHz,0f)
        assertFalse(mapGlassCaptureAllowed(30,budget.level,1280,800,true,false))
    }
    @Test fun stoppedVehicleDoesNotFabricateTravelHeading(){
        val stationary=Fix(Coordinates(29.9,78.1),5f,0f,1000L,90f)
        assertNull(vehicleMarkerHeading(stationary))
        assertEquals(90.0,vehicleMarkerHeading(stationary.copy(speedKmh=20f))!!,0.0)
    }
    @Test fun mapFillsCutoutSideInCompactLandscape(){
        assertEquals(MapCanvasEdge.START,cockpitMapCanvasEdge(CockpitLayout.SPLIT,VisualFamily.SIGNATURE,CockpitGeometry.COMPACT_WIDE,true))
        assertEquals(MapCanvasEdge.END,cockpitMapCanvasEdge(CockpitLayout.SPLIT,VisualFamily.SIGNATURE,CockpitGeometry.COMPACT_WIDE,false))
        assertEquals(MapCanvasEdge.START,cockpitMapCanvasEdge(CockpitLayout.SPLIT,VisualFamily.HORIZON,CockpitGeometry.COMPACT_WIDE,false))
    }
    @Test fun controlsKeepCutoutSafety(){
        assertEquals(MapCanvasEdge.START,cockpitMapCanvasEdge(CockpitLayout.SPLIT,VisualFamily.SIGNATURE,CockpitGeometry.WIDE,true))
        assertEquals(MapCanvasEdge.END,cockpitMapCanvasEdge(CockpitLayout.SPLIT,VisualFamily.SIGNATURE,CockpitGeometry.WIDE,false))
        assertEquals(MapCanvasEdge.NONE,cockpitMapCanvasEdge(CockpitLayout.SPLIT,VisualFamily.SIGNATURE,CockpitGeometry.PORTRAIT,true))
        assertEquals(MapCanvasEdge.NONE,cockpitMapCanvasEdge(CockpitLayout.MUSIC,VisualFamily.SIGNATURE,CockpitGeometry.COMPACT_WIDE,true))
        assertEquals(MapCanvasEdge.BOTH,cockpitMapCanvasEdge(CockpitLayout.MAP,VisualFamily.SIGNATURE,CockpitGeometry.COMPACT_WIDE,true))
    }
}
