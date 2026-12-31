package com.lumaos.launcher.core

import org.junit.Test
import org.junit.Assert.*

class ThemeCanvasPresetTest {
    @Test fun allThemeDefaultsAreDistinctSafeAndNonOverlapping(){
        val layouts=CanvasPreset.entries.map{CanvasLayout.default(it)}
        assertEquals(3,layouts.distinct().size)
        layouts.forEach{layout->
            assertEquals(setOf(CanvasWidget.TURN,CanvasWidget.JOURNEY,CanvasWidget.SPEED),layout.widgets.keys)
            layout.widgets.forEach{(widget,rect)->
                assertEquals(rect,rect.sanitized(widget))
                assertTrue(rect.x>=0f&&rect.y>=0f&&rect.x+rect.width<=1.0001f&&rect.y+rect.height<=1.0001f)
                assertFalse(layout.widgets.any{(other,r)->other!=widget&&rect.intersects(r)})
            }
        }
    }
}
