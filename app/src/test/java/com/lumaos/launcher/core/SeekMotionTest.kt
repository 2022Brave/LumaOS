package com.lumaos.launcher.core
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs
class SeekMotionTest{
    @Test fun endpointsAndThumbStayOnBaseline(){
        assertEquals(0f,seekTrackOffset(0f,.4f,1f,2f,4f),0f)
        assertEquals(0f,seekTrackOffset(1f,.4f,1f,2f,4f),0f)
        assertEquals(0f,seekTrackOffset(.4f,.4f,1f,2f,4f),0f)
    }
    @Test fun deformationIsBoundedAndSettles(){
        for(i in 0..100){
            val t=i/100f
            assertTrue(abs(seekTrackOffset(t,.4f,1f,2f,4f))<=6.0001f)
            assertEquals(0f,seekTrackOffset(t,.4f,0f,0f,4f),0f)
        }
        assertEquals(0f,seekTrackOffset(Float.NaN,.4f,1f,2f,4f),0f)
    }
}
