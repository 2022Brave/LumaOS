package com.lumaos.launcher.core
import org.junit.Assert.assertEquals
import org.junit.Test
class CockpitGeometryTest{
    @Test fun phonePortrait(){assertEquals(CockpitGeometry.PORTRAIT,cockpitGeometry(390f,700f))}
    @Test fun shortLandscape(){assertEquals(CockpitGeometry.COMPACT_WIDE,cockpitGeometry(620f,300f))}
    @Test fun largeLandscape(){assertEquals(CockpitGeometry.WIDE,cockpitGeometry(1000f,580f))}
    @Test fun narrowTablet(){assertEquals(CockpitGeometry.PORTRAIT,cockpitGeometry(650f,800f))}
}
