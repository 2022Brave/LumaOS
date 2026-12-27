package com.lumaos.launcher.core
import org.junit.Assert.*
import org.junit.Test
class CanvasLayoutTest{
    @Test fun boundsAndOverlap(){val layout=CanvasLayout.default();val r=CanvasRect(-1f,2f,.01f,2f).sanitized(CanvasWidget.SPEED);assertTrue(r.x>=0&&r.y+r.height<=1.0001f&&r.width>=.18f);assertEquals(layout,layout.changed(CanvasWidget.SPEED,CanvasRect(.1f,.1f,.25f,.25f)));assertNotEquals(layout,layout.changed(CanvasWidget.SPEED,CanvasRect(.74f,.65f,.22f,.27f)))}
}
