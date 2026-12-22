package com.lumaos.launcher.core

import com.lumaos.launcher.SearchState
import org.junit.Assert.*
import org.junit.Test

class MapNightDimAndStatusTest {
    @Test fun sanitizeMapNightDimClampsBounds() {
        assertEquals(0, sanitizeMapNightDim(-20))
        assertEquals(0, sanitizeMapNightDim(0))
        assertEquals(30, sanitizeMapNightDim(30))
        assertEquals(50, sanitizeMapNightDim(95))
    }

    @Test fun mapNightDimAlphaAppliesOnlyInDarkMode() {
        assertEquals(0f, mapNightDimAlpha(45, dark = false), 0.0001f)
        assertEquals(0f, mapNightDimAlpha(0, dark = true), 0.0001f)
        assertEquals(0.30f, mapNightDimAlpha(30, dark = true), 0.0001f)
        assertEquals(0.50f, mapNightDimAlpha(80, dark = true), 0.0001f)
    }

    @Test fun presetsStayWithinSafeRange() {
        assertEquals(listOf(0, 15, 30, 45), MAP_NIGHT_DIM_PRESETS)
        assertTrue(MAP_NIGHT_DIM_PRESETS.all { sanitizeMapNightDim(it) == it })
    }

    @Test fun searchStateResultHintDefaultsNull() {
        assertNull(SearchState().resultHint)
        assertEquals("Biased ahead along active route", SearchState(resultHint = "Biased ahead along active route").resultHint)
    }
}
