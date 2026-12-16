package com.lumaos.launcher.core
import org.junit.Assert.*
import org.junit.Test

class DisplayStabilityTest{
    @Test fun mapFillsCutoutSideInCompactLandscape(){
        assertEquals(MapCanvasEdge.START,cockpitMapCanvasEdge(CockpitLayout.SPLIT,VisualFamily.SIGNATURE,CockpitGeometry.COMPACT_WIDE,true))
        assertEquals(MapCanvasEdge.END,cockpitMapCanvasEdge(CockpitLayout.SPLIT,VisualFamily.SIGNATURE,CockpitGeometry.COMPACT_WIDE,false))
        assertEquals(MapCanvasEdge.START,cockpitMapCanvasEdge(CockpitLayout.SPLIT,VisualFamily.HORIZON,CockpitGeometry.COMPACT_WIDE,false))
    }
    @Test fun controlsKeepCutoutSafety(){
        assertEquals(MapCanvasEdge.NONE,cockpitMapCanvasEdge(CockpitLayout.SPLIT,VisualFamily.SIGNATURE,CockpitGeometry.WIDE,true))
        assertEquals(MapCanvasEdge.NONE,cockpitMapCanvasEdge(CockpitLayout.MUSIC,VisualFamily.SIGNATURE,CockpitGeometry.COMPACT_WIDE,true))
        assertEquals(MapCanvasEdge.BOTH,cockpitMapCanvasEdge(CockpitLayout.MAP,VisualFamily.SIGNATURE,CockpitGeometry.COMPACT_WIDE,true))
    }
}
