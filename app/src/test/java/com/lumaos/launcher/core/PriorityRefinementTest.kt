package com.lumaos.launcher.core
import org.junit.Assert.*
import org.junit.Test
class PriorityRefinementTest{
    @Test fun transferIsIndeterminateUntilBytesArrive(){
        assertNull(transferFraction(0,100,100))
        assertNull(transferFraction(-1,100,100))
        assertNull(transferFraction(10,0,-1))
        assertEquals(.5f,transferFraction(50,100,200)!!,.0001f)
        assertEquals(.5f,transferFraction(50,0,100)!!,.0001f)
        assertTrue(transferFraction(100,100,100)!!<1f)
    }
    @Test fun roadLabelSelectionAvoidsShieldsAndWater(){
        assertNotNull(readableLabelColor("highway-name"))
        assertNotNull(readableLabelColor("poi-label"))
        assertNull(readableLabelColor("highway-shield"))
        assertNull(readableLabelColor("water-name"))
    }
}
