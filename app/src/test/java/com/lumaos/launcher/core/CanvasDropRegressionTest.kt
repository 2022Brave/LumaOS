package com.lumaos.launcher.core
import org.junit.Assert.*
import org.junit.Test

class CanvasDropRegressionTest{
    private val layout=CanvasLayout(mapOf(
        CanvasWidget.TURN to CanvasRect(.02f,.02f,.50f,.25f),
        CanvasWidget.JOURNEY to CanvasRect(.02f,.40f,.50f,.25f),
        CanvasWidget.SPEED to CanvasRect(.70f,.60f,.25f,.25f)
    ))
    @Test fun deliberateDropSwapsPositionsWithoutChangingSizes(){
        val journey=layout.widgets.getValue(CanvasWidget.JOURNEY)
        val result=dropCanvasWidget(layout,CanvasWidget.TURN,journey)
        assertEquals(CanvasDropOutcome.SWAPPED,result.outcome)
        assertEquals(journey,result.layout.widgets[CanvasWidget.TURN])
        assertEquals(layout.widgets[CanvasWidget.TURN],result.layout.widgets[CanvasWidget.JOURNEY])
        assertEquals(CanvasRect(.02f,.02f,.50f,.25f),layout.widgets[CanvasWidget.TURN])
    }
    @Test fun grazingCollisionDoesNotSwap(){
        val result=dropCanvasWidget(layout,CanvasWidget.TURN,CanvasRect(.02f,.18f,.5f,.25f))
        // The moved rectangle touches its old location and grazes Journey; its centre is outside Journey.
        assertEquals(CanvasDropOutcome.BLOCKED,result.outcome)
        assertEquals(layout,result.layout)
    }
    @Test fun conflictingSwapIsRejected(){
        val crowded=CanvasLayout(mapOf(CanvasWidget.TURN to CanvasRect(.02f,.03f,.50f,.25f),
            CanvasWidget.SPEED to CanvasRect(.66f,.03f,.25f,.25f),CanvasWidget.JOURNEY to CanvasRect(.10f,.30f,.50f,.25f)))
        // The larger turn would extend down the narrow side only if other geometry conflicts.
        val changed=swapCanvasPositions(crowded,CanvasWidget.TURN,CanvasWidget.SPEED)
        assertEquals(CanvasDropOutcome.SWAPPED,changed.outcome)
        val blocked=CanvasLayout(mapOf(CanvasWidget.TURN to CanvasRect(.02f,.02f,.50f,.25f),CanvasWidget.SPEED to CanvasRect(.70f,.65f,.25f,.25f),CanvasWidget.JOURNEY to CanvasRect(.08f,.65f,.50f,.25f)))
        assertEquals(CanvasDropOutcome.BLOCKED,swapCanvasPositions(blocked,CanvasWidget.TURN,CanvasWidget.SPEED).outcome)
    }
    @Test fun physicalWidthSliderPreservesLegacyFractionAndHasNoDeadZone(){
        val range=driveMediaWidthRange(800f,true)
        assertEquals(272f,range.minimum,0f)
        assertEquals(400f,range.maximum,0f)
        assertEquals(272f,range.effective(.35f),0f)
        assertEquals(300f,range.effective(range.fraction(300f)),.01f)
        assertFalse(driveMediaWidthRange(648f,true).adjustable)
        assertEquals(272f,driveMediaWidthRange(648f,true).maximum,0f)
    }
}
