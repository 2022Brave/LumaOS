package com.lumaos.launcher.core
import org.junit.Assert.*
import org.junit.Test
class UpdateInstallBlockTest{
    @Test fun indoorSetupDoesNotRequireGps(){assertNull(updateInstallBlock(false,null));assertNull(updateInstallBlock(false,0f))}
    @Test fun activeGuidanceBlocksInstallation(){assertNotNull(updateInstallBlock(true,null));assertNotNull(updateInstallBlock(true,0f))}
    @Test fun freshMovementBlocksInstallation(){assertNotNull(updateInstallBlock(false,4f))}
}
