package com.lumaos.launcher.core

import org.junit.Assert.*
import org.junit.Test

class ManoeuvreAndZoomTest {
    @Test fun indianAndMapsPhrasingsProduceConservativeGlyphs() {
        assertEquals(ManoeuvreGlyph.SHARP_LEFT, manoeuvreGlyph("Turn sharp left onto Ring Road"))
        assertEquals(ManoeuvreGlyph.SHARP_RIGHT, manoeuvreGlyph("Sharp right toward Noida"))
        assertEquals(ManoeuvreGlyph.SLIGHT_LEFT, manoeuvreGlyph("Slight left onto service road"))
        assertEquals(ManoeuvreGlyph.SLIGHT_RIGHT, manoeuvreGlyph("Keep slightly right onto ramp"))
        assertEquals(ManoeuvreGlyph.LEFT, manoeuvreGlyph("Stay left at the fork"))
        assertEquals(ManoeuvreGlyph.RIGHT, manoeuvreGlyph("Take the exit right"))
        assertEquals(ManoeuvreGlyph.UTURN, manoeuvreGlyph("Take a U-turn at the signal"))
        assertEquals(ManoeuvreGlyph.ROUNDABOUT, manoeuvreGlyph("Exit the roundabout onto NH 9"))
        assertEquals(ManoeuvreGlyph.STRAIGHT, manoeuvreGlyph("Take the flyover straight ahead"))
        assertEquals(ManoeuvreGlyph.UNKNOWN, manoeuvreGlyph("Continue along Left Bank Road"))
    }

    @Test fun speedAwareZoomBoundsAndHandlesMissingSpeed() {
        assertEquals(15.8, speedAwareZoom(15.8, null), 0.001)
        assertEquals(15.8, speedAwareZoom(15.8, 30f), 0.001)
        assertEquals(15.4, speedAwareZoom(15.8, 65f), 0.001)
        assertEquals(15.0, speedAwareZoom(15.8, 85f), 0.001)
        assertEquals(14.6, speedAwareZoom(15.8, 110f), 0.001)
        assertEquals(12.5, speedAwareZoom(12.5, 120f), 0.001)
        assertEquals(15.5, speedAwareZoom(Double.NaN, 50f), 0.001)
    }
}
