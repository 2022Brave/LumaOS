package com.lumaos.launcher.core

import org.junit.Assert.*
import org.junit.Test

class IndependentCanvasTest{
    @Test fun everyCombinationHasSafeDefaultsAndIndependentKeys(){
        val keys=mutableSetOf<String>()
        val navigationWidgets=setOf(CanvasWidget.TURN,CanvasWidget.JOURNEY,CanvasWidget.SPEED)
        val optionalDriveWidgets=setOf(CanvasWidget.ENGINE,CanvasWidget.TRIP)
        for(theme in CanvasPreset.entries)for(surface in CanvasSurface.entries)for(portrait in listOf(false,true)){
            val layout=CanvasLayout.default(theme,surface,portrait)
            val expected=if(surface==CanvasSurface.DRIVE)navigationWidgets+optionalDriveWidgets else navigationWidgets
            assertEquals(expected,layout.widgets.keys)
            assertEquals(if(surface==CanvasSurface.DRIVE)optionalDriveWidgets else emptySet<CanvasWidget>(),layout.hidden)
            assertEquals(navigationWidgets,layout.widgets.keys.filter{layout.isVisible(it)}.toSet())
            // Even disabled widgets must retain valid geometry and independent persistence keys.
            layout.widgets.forEach{(w,r)->
                assertEquals(r,r.sanitized(w))
                assertTrue(keys.add(canvasKey(surface,theme,portrait,w)))
            }
            // Hidden widgets may reserve overlapping positions; enabling them must find safe space.
            assertVisibleWidgetsDoNotOverlap(layout)
            layout.hidden.forEach{widget->
                val enabled=layout.setVisible(widget,true)
                assertTrue(enabled.isVisible(CanvasWidget.TURN))
                assertVisibleWidgetsDoNotOverlap(enabled)
            }
        }
        assertEquals(48,keys.size)
        for(theme in CanvasPreset.entries)for(portrait in listOf(false,true))
            assertNotEquals(CanvasLayout.default(theme,CanvasSurface.MAP,portrait),CanvasLayout.default(theme,CanvasSurface.DRIVE,portrait))
    }
    private fun assertVisibleWidgetsDoNotOverlap(layout:CanvasLayout){
        val visible=layout.widgets.filterKeys{layout.isVisible(it)}
        visible.forEach{(widget,rect)->
            assertFalse(visible.any{(other,otherRect)->widget!=other&&rect.intersects(otherRect)})
        }
    }
    @Test fun narrowDisplayCanUsePortraitLayoutWhenPhysicalMinimumsFit(){
        val saved=CanvasLayout.default(CanvasPreset.EXPRESSIVE,CanvasSurface.DRIVE,true)
        val fitted=saved.fitForDisplay(320f,600f,mapOf(CanvasWidget.TURN to 120f,CanvasWidget.JOURNEY to 100f,CanvasWidget.SPEED to 112f),
            mapOf(CanvasWidget.TURN to 248f,CanvasWidget.JOURNEY to 240f,CanvasWidget.SPEED to 112f))
        assertNotNull(fitted)
        assertTrue(fitted!!.widgets.getValue(CanvasWidget.TURN).width*320>=248)
        assertNull(saved.fitForDisplay(240f,600f,emptyMap(),mapOf(CanvasWidget.TURN to 248f)))
    }
    @Test fun hiddenWidgetsDoNotPreventFittingActiveSpeed(){
        val saved=CanvasLayout.default()
        val minima=mapOf(CanvasWidget.TURN to 900f,CanvasWidget.SPEED to 120f)
        val widths=mapOf(CanvasWidget.TURN to 500f,CanvasWidget.SPEED to 112f)
        assertNull(saved.fitForDisplay(340f,400f,minima,widths))
        assertNotNull(saved.fitForDisplay(340f,400f,minima,widths,setOf(CanvasWidget.SPEED)))
    }
    @Test fun dragNormalizesAgainstParent(){
        val r=CanvasRect(.1f,.1f,.25f,.25f)
        val moved=moveCanvasRect(r,100f,50f,1000f,500f)
        assertEquals(.2f,moved.x,.00001f);assertEquals(.2f,moved.y,.00001f)
        assertEquals(r,moveCanvasRect(r,1f,1f,0f,100f))
    }
}
