package com.lumaos.launcher.core
import org.junit.Assert.*
import org.junit.Test
class DriveMediaLayoutTest {
    @Test fun wideSideKeepsMapAndPlayerUsable() {
        val r=resolveDriveMediaRegion(800f,420f,DriveMediaLayout(DriveMediaPlacement.LEFT,1f),true)
        assertTrue(r.side); assertFalse(r.right); assertTrue(r.width>=272f); assertTrue(800-r.width-8>=368)
    }
    @Test fun narrowSideMigratesToBottom() {
        val r=resolveDriveMediaRegion(360f,640f,DriveMediaLayout(DriveMediaPlacement.RIGHT,.35f),false)
        assertFalse(r.side); assertTrue(r.right); assertTrue(r.width>=272f)
    }
    @Test fun sideAccountsForSeamAndMinimumMapWidth() {
        val requested=DriveMediaLayout(DriveMediaPlacement.RIGHT,1f)
        assertFalse(resolveDriveMediaRegion(640f,400f,requested,true).side)
        val region=resolveDriveMediaRegion(648f,400f,requested,true)
        assertTrue(region.side)
        assertEquals(272f,region.width,0f)
        assertTrue(648f-region.width-8f>=368f)
    }
    @Test fun trackPreferenceRespectsMapAndTransportSpace() {
        val narrow=DriveMediaRegion(false,true,272f)
        val wide=DriveMediaRegion(false,true,480f)
        val side=DriveMediaRegion(true,true,300f)
        val auto=DriveMediaLayout()
        val track=auto.copy(content=DriveMediaContent.TRACK)
        val controls=auto.copy(content=DriveMediaContent.CONTROLS)
        assertEquals(DriveMediaPresentation.CONTROLS,resolveDriveMediaPresentation(narrow,380f,track))
        assertEquals(DriveMediaPresentation.STACKED,resolveDriveMediaPresentation(narrow,460f,track))
        assertEquals(DriveMediaPresentation.CONTROLS,resolveDriveMediaPresentation(narrow,460f,auto))
        assertEquals(DriveMediaPresentation.STACKED,resolveDriveMediaPresentation(narrow,540f,auto))
        assertEquals(DriveMediaPresentation.INLINE,resolveDriveMediaPresentation(wide,300f,auto))
        assertEquals(DriveMediaPresentation.CONTROLS,resolveDriveMediaPresentation(wide,300f,controls))
        assertEquals(DriveMediaPresentation.CONTROLS,resolveDriveMediaPresentation(side,200f,track))
        assertEquals(DriveMediaPresentation.STACKED,resolveDriveMediaPresentation(side,300f,auto))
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
