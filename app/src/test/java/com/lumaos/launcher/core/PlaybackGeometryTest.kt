package com.lumaos.launcher.core
import org.junit.Assert.*
import org.junit.Test

class PlaybackGeometryTest {
    @Test fun largeHomeControlsFitPreferredSizes(){
        for(width in listOf(216f,224f,244f,300f,600f)){
            val g=playbackGeometry(width,true)
            assertTrue("skip at $width",g.side>=64f)
            assertTrue("play at $width",g.primary>=80f)
            assertTrue("fits $width",g.side*2+g.primary+g.gap*2<=width+.01f)
        }
    }
    @Test fun constrainedTargetsFitWithoutOverlap(){
        for(width in listOf(152f,180f,208f,300f)){
            val g=playbackGeometry(width,false)
            assertTrue(g.side>=48f)
            assertTrue(g.primary>=48f)
            assertTrue(g.side*2+g.primary+g.gap*2<=width+.01f)
        }
    }
}
