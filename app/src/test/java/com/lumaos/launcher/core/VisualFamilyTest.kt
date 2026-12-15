package com.lumaos.launcher.core
import org.junit.Assert.*
import org.junit.Test
class VisualFamilyTest{
    @Test fun preservesFamilyInPresets(){val c=CockpitConfig(family=VisualFamily.ORBITAL);assertEquals(VisualFamily.ORBITAL,presetConfig(CockpitPreset.CITY,c).family);assertEquals(VisualFamily.ORBITAL,c.sanitized().family)}
    @Test fun indoorConfirmationOnly(){assertTrue(visualSetupAllowed(null,1000,false,true));assertFalse(visualSetupAllowed(null,1000,false,false));assertFalse(visualSetupAllowed(null,1000,true,true))}
    @Test fun movingLocks(){val fix=Fix(Coordinates(30.0,78.0),5f,30f,1000);assertFalse(visualSetupAllowed(fix,1000,false,true))}
}
