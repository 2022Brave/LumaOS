package com.lumaos.launcher.core
import org.junit.Assert.*
import org.junit.Test
class UpdateInstallBlockTest{
    @Test fun installationNoticeIsInformational(){
        assertTrue(updateInstallNotice(false).contains("Android"))
        assertTrue(updateInstallNotice(true).contains("interrupt active guidance"))
        assertFalse(updateInstallNotice(false).contains("stationary",ignoreCase=true))
        assertFalse(updateInstallNotice(true).contains("stationary",ignoreCase=true))
    }
}
