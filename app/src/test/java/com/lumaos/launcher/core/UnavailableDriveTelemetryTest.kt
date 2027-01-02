package com.lumaos.launcher.core

import com.lumaos.launcher.ui.DriveTelemetry
import com.lumaos.launcher.ui.independentReadings
import org.junit.Assert.*
import org.junit.Test

class UnavailableDriveTelemetryTest {
    private val layout=CanvasLayout.default(surface=CanvasSurface.DRIVE).copy(hidden=emptySet())
    @Test fun mapFailureDoesNotRemoveIndependentReadingsOrExposeRouteCost(){
        val input=DriveTelemetry(1850f,91f,12.5,7.0)
        assertEquals(DriveTelemetry(1850f,91f,12.5),input.independentReadings(layout,true))
    }
    @Test fun visibilityPreferencesAndMapModeAreRespected(){
        val input=DriveTelemetry(1850f,91f,12.5,7.0)
        assertEquals(DriveTelemetry(economy=12.5),input.independentReadings(layout.copy(hidden=setOf(CanvasWidget.ENGINE)),true))
        assertEquals(DriveTelemetry(1850f,91f),input.independentReadings(layout.copy(hidden=setOf(CanvasWidget.TRIP)),true))
        assertEquals(DriveTelemetry(),input.independentReadings(CanvasLayout.default(surface=CanvasSurface.DRIVE),true))
        assertEquals(DriveTelemetry(),input.independentReadings(layout,false))
    }
    @Test fun onlyFiniteSupportedValuesSurvive(){
        assertEquals(DriveTelemetry(),DriveTelemetry(Float.NaN,Float.POSITIVE_INFINITY,Double.NaN,10.0).independentReadings(layout,true))
        assertEquals(DriveTelemetry(),DriveTelemetry(-1f,216f,-2.0).independentReadings(layout,true))
        assertEquals(DriveTelemetry(0f,-40f),DriveTelemetry(0f,-40f,0.0).independentReadings(layout,true))
    }
}
