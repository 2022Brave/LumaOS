package com.lumaos.launcher.core
import org.junit.Assert.*
import org.junit.Test
class VisualFamilyTest{
    @Test fun releasedFamilyIdsRemainAvailable() {
        // CockpitPreferences persists these enum names. Additions must not break existing selections.
        val releasedIds = setOf(
            "SIGNATURE", "CRIMSON", "HORIZON", "ORBITAL", "TRACKLINE", "AQUA",
            "MONOLITH", "CONTINUUM", "MERIDIAN", "ATLAS", "APEX"
        )
        val missing = releasedIds - VisualFamily.entries.map { it.name }.toSet()
        assertTrue("Missing cockpit family IDs: $missing", missing.isEmpty())
    }

    @Test fun preservesEveryFamilyInPresets() {
        for (family in VisualFamily.entries) {
            val config = CockpitConfig(family = family)
            assertEquals(family, config.sanitized().family)
            for (preset in CockpitPreset.entries) {
                assertEquals("Applying $preset to $family", family, presetConfig(preset, config).family)
            }
        }
    }
    @Test fun indoorConfirmationOnly(){assertTrue(visualSetupAllowed(null,1000,false,true));assertFalse(visualSetupAllowed(null,1000,false,false));assertFalse(visualSetupAllowed(null,1000,true,true))}
    @Test fun movingLocks(){val fix=Fix(Coordinates(30.0,78.0),5f,30f,1000);assertFalse(visualSetupAllowed(fix,1000,false,true))}
}
