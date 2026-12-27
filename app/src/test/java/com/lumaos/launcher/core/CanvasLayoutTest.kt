package com.lumaos.launcher.core
import org.junit.Assert.*
import org.junit.Test
class CanvasLayoutTest{
    @Test fun boundsAndOverlap(){val layout=CanvasLayout.default();val r=CanvasRect(-1f,2f,.01f,2f).sanitized(CanvasWidget.SPEED);assertTrue(r.x>=0&&r.y+r.height<=1.0001f&&r.width>=.18f);assertEquals(layout,layout.changed(CanvasWidget.SPEED,CanvasRect(.1f,.1f,.25f,.25f)));assertNotEquals(layout,layout.changed(CanvasWidget.SPEED,CanvasRect(.74f,.65f,.22f,.27f)))}
    @Test fun physicalHeightExpansionFitsWithoutOverwriting(){
        val saved=CanvasLayout.default()
        val fitted=saved.fitForDisplay(800f,400f,mapOf(CanvasWidget.TURN to 120f,CanvasWidget.JOURNEY to 100f,CanvasWidget.SPEED to 112f))!!
        assertTrue(fitted.widgets.getValue(CanvasWidget.TURN).height>=.3f)
        assertEquals(.28f,saved.widgets.getValue(CanvasWidget.TURN).height,0f)
        for((_,r) in fitted.widgets)assertTrue(r.y+r.height<=1.00001f)
    }
    @Test fun incompatiblePhysicalSizesUseCompactFallback(){
        val saved=CanvasLayout.default()
        assertNull(saved.fitForDisplay(450f,340f,emptyMap()))
        assertNull(saved.fitForDisplay(800f,320f,mapOf(CanvasWidget.TURN to 270f,CanvasWidget.JOURNEY to 180f)))
    }
}
