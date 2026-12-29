package com.lumaos.launcher.core
import org.junit.Assert.*
import org.junit.Test
class DriveMediaLayoutTest {
    @Test fun wideSideKeepsMapAndPlayerUsable() {
        val r=resolveDriveMediaRegion(800f,420f,DriveMediaLayout(DriveMediaPlacement.LEFT,1f),true)
        assertTrue(r.side); assertFalse(r.right); assertTrue(r.width>=272f); assertTrue(800-r.width>=368)
    }
    @Test fun narrowSideMigratesToBottom() {
        val r=resolveDriveMediaRegion(360f,640f,DriveMediaLayout(DriveMediaPlacement.RIGHT,.35f),false)
        assertFalse(r.side); assertTrue(r.right); assertTrue(r.width>=272f)
    }
    @Test fun invalidPreferencesAreSanitized() {
        assertEquals(.65f,DriveMediaLayout(fraction=Float.NaN).sanitized().fraction,0f)
        assertEquals(1f,DriveMediaLayout(fraction=2f).sanitized().fraction,0f)
    }
    @Test fun widthsAreActuallyResizable() {
        val a=resolveDriveMediaRegion(900f,500f,DriveMediaLayout(DriveMediaPlacement.BOTTOM,.35f),true)
        val b=resolveDriveMediaRegion(900f,500f,DriveMediaLayout(DriveMediaPlacement.BOTTOM,1f),true)
        assertTrue(a.width<b.width); assertTrue(b.width<=884)
    }
}
