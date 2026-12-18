package com.lumaos.launcher.core
import org.junit.Assert.assertEquals
import org.junit.Test
class CockpitGeometryTest{
    @Test fun phonePortrait(){assertEquals(CockpitGeometry.PORTRAIT,cockpitGeometry(390f,700f))}
    @Test fun shortLandscape(){assertEquals(CockpitGeometry.COMPACT_WIDE,cockpitGeometry(620f,300f))}
    @Test fun largeLandscape(){assertEquals(CockpitGeometry.WIDE,cockpitGeometry(1000f,580f))}
    @Test fun narrowTablet(){assertEquals(CockpitGeometry.PORTRAIT,cockpitGeometry(650f,800f))}
    @Test fun horizonAvoidsOverlayOnShortLandscape(){
        org.junit.Assert.assertTrue(compactHorizonSplit(620f,300f))
        org.junit.Assert.assertFalse(compactHorizonSplit(1000f,580f))
        org.junit.Assert.assertFalse(compactHorizonSplit(390f,700f))
    }
    @Test fun mediaHeightIsBounded(){
        assertEquals(80f,cockpitMediaHeight(240f),.01f)
        assertEquals(144f,cockpitMediaHeight(600f),.01f)
        assertEquals(168f,cockpitMediaHeight(900f),.01f)
        assertEquals(80f,cockpitMediaHeight(Float.NaN),.01f)
    }
    @Test fun adaptiveConsoleReservesMapSpace(){
        assertEquals(72f,adaptiveConsoleHeight(300f),.01f)
        assertEquals(120f,adaptiveConsoleHeight(600f),.01f)
        org.junit.Assert.assertTrue(adaptiveConsoleHeight(180f)<=63f)
        assertEquals(0f,adaptiveConsoleHeight(Float.NaN),.01f)
    }
    @Test fun newWideFamiliesProtectInteractiveEdges(){
        assertEquals(MapCanvasEdge.START,cockpitMapCanvasEdge(CockpitLayout.SPLIT,VisualFamily.ATLAS,CockpitGeometry.WIDE,true))
        assertEquals(MapCanvasEdge.END,cockpitMapCanvasEdge(CockpitLayout.SPLIT,VisualFamily.APEX,CockpitGeometry.COMPACT_WIDE,true))
        assertEquals(MapCanvasEdge.NONE,cockpitMapCanvasEdge(CockpitLayout.SPLIT,VisualFamily.APEX,CockpitGeometry.PORTRAIT,true))
    }
    @Test fun sliderRangeIsContinuous(){
        assertEquals(.50f,compactMapFraction(.50f),.001f)
        assertEquals(.62f,compactMapFraction(.73f),.001f)
        org.junit.Assert.assertTrue(compactMapFraction(.65f)>compactMapFraction(.60f))
    }
}
