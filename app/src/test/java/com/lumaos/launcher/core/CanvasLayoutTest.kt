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

    @Test fun optionalWidgetsAndMapViewportDoNotAlterNavigationCanvas(){
        val map=CanvasLayout.default(surface=CanvasSurface.MAP)
        val drive=CanvasLayout.default(surface=CanvasSurface.DRIVE)
        assertEquals(3,map.widgets.size)
        assertEquals(5,drive.widgets.size)
        assertFalse(drive.isVisible(CanvasWidget.ENGINE))
        assertFalse(drive.isVisible(CanvasWidget.TRIP))
        val configured=drive.setVisible(CanvasWidget.JOURNEY,false).setVisible(CanvasWidget.ENGINE,true)
        assertTrue(configured.isVisible(CanvasWidget.ENGINE))
        assertFalse(configured.isVisible(CanvasWidget.JOURNEY))
        assertTrue(configured.setVisible(CanvasWidget.TURN,false).isVisible(CanvasWidget.TURN))
        assertTrue(drive.isVisible(CanvasWidget.JOURNEY))
    }
    @Test fun presetsKeepVisibleWidgetsNonOverlapping(){
        for(theme in CanvasPreset.entries)for(portrait in listOf(false,true))for(preset in DrivePreset.entries){
            val layout=CanvasLayout.drivePreset(preset,theme,portrait)
            val visible=layout.widgets.filterKeys{layout.isVisible(it)}
            assertTrue(layout.isVisible(CanvasWidget.TURN))
            visible.forEach{(w,r)->assertFalse(visible.any{(other,q)->w!=other&&r.intersects(q)})}
        }
    }
    @Test fun mapSizeAndPositionAreBoundedAndSmallScreensKeepReadableMap(){
        val invalid=DriveMapViewport(Float.NaN,-1f,4f,-2f).sanitized()
        assertEquals(DriveMapViewport(1f,.5f,1f,0f),invalid)
        assertEquals(400f to 240f,DriveMapViewport(.5f,.5f).fit(800f,400f))
        assertEquals(280f to 200f,DriveMapViewport(.5f,.5f).fit(280f,200f))
    }
    @Test fun dragEndSnapsToEightDpGrid(){
        val w=CanvasWidget.SPEED
        val rect=snapCanvasRect(CanvasRect(.133f,.247f,.22f,.25f),w,800f,400f)
        assertEquals(104f,rect.x*800f,.01f)
        assertEquals(96f,rect.y*400f,.01f)
    }
}
