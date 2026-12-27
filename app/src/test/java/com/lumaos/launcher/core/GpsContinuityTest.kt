package com.lumaos.launcher.core
import org.junit.Assert.*
import org.junit.Test
class GpsContinuityTest{
    private val point=Coordinates(30.0,78.0)
    @Test fun acquisitionRetryIsPromptButBacksOffAndResets(){
        val policy=GpsRecoverySchedule()
        fun retry(t:Long,hasFix:Boolean=false,active:Boolean=true,enabled:Boolean=true,precise:Boolean=true)=policy.shouldRetry(active,enabled,precise,hasFix,t)
        assertFalse(retry(0));assertFalse(retry(4999));assertTrue(retry(5000));assertFalse(retry(19999));assertTrue(retry(20000))
        assertFalse(retry(49999));assertTrue(retry(50000));assertFalse(retry(51000,hasFix=true))
        assertFalse(retry(52000));assertTrue(retry(57000))
        assertFalse(retry(58000,enabled=false));assertFalse(retry(120000,precise=false));assertFalse(retry(130000,active=false))
        assertFalse(retry(131000));assertTrue(retry(136000))
    }
    @Test fun incomingFixCanBeNewerThanUiTickButNotActualClock(){
        val fresh=Fix(point,5f,20f,1500,0f)
        assertEquals(fresh,currentDisplayFix(fresh,1000,1600))
        assertNull(currentDisplayFix(fresh,1000,1400))
        assertNull(currentDisplayFix(fresh,12000,12000))
        assertNull(currentDisplayFix(fresh.copy(accuracyM=51f),1000,1600))
    }
    @Test fun measuredCourseNeedsRealDisplacementBeyondUncertainty(){
        val old=Fix(point,3f,36f,1000)
        val next=Fix(offsetPoint(point,90.0,30.0),3f,36f,4000)
        assertEquals(90f,measuredCourse(old,next)!!,1f)
        assertNull(measuredCourse(old,next.copy(point=offsetPoint(point,90.0,2.0))))
        assertNull(measuredCourse(old,next.copy(accuracyM=30f)))
        assertNull(measuredCourse(old,next.copy(speedKmh=0f)))
    }
    @Test fun courseHistoryCanUseLongerPreciseBaseline(){
        val history=CourseHistory()
        val samples=(0..5).map{i->Fix(offsetPoint(point,90.0,i*6.0),3f,21.6f,1000L+i*1000)}
        assertNull(history.accept(samples[0]).bearing)
        assertNull(history.accept(samples[1]).bearing)
        val result=samples.drop(2).map(history::accept).last()
        assertEquals(90f,result.bearing!!,1f)
        assertNull(history.accept(result.copy(receivedAtMs=8000L,speedKmh=0f,bearing=null)).bearing)
    }
    @Test fun transientRecoveryFailureKeepsExistingEligibleListeners(){
        val previous=setOf("gps","network")
        assertEquals(previous,retainedProviderRegistrations(previous,previous,emptySet()))
        assertEquals(setOf("gps"),retainedProviderRegistrations(previous,setOf("gps"),emptySet()))
        assertEquals(setOf("gps","fused"),retainedProviderRegistrations(setOf("gps"),setOf("gps","fused"),setOf("fused")))
        assertTrue(retainedProviderRegistrations(emptySet(),setOf("gps"),emptySet()).isEmpty())
    }
    @Test fun longGapRecoveryRequiresTwoConsistentPreciseFixes(){
        val points=(0..50).map{offsetPoint(point,0.0,it*40.0)}
        val route=DrivingRoute(Destination("End","",points.last()),points,listOf(RouteStep(0,"Depart",120.0),RouteStep(50,"Arrive",0.0)),2000.0,120.0,"fixture")
        val tracker=RouteTracker(route)
        tracker.update(Fix(point,5f,80f,1000,0f),1000)
        tracker.update(null,12000)
        val a=tracker.update(Fix(points[20],5f,80f,41000,0f),41000)
        assertNull(a.remainingM);assertFalse(a.offRoute)
        val b=tracker.update(Fix(points[21],5f,80f,43000,0f),43000)
        assertNotNull(b.remainingM);assertTrue(b.alongM>800);assertFalse(b.arrived)
    }
    @Test fun lowQualityFixesCannotTriggerReroute(){
        val points=listOf(point,offsetPoint(point,0.0,500.0))
        val route=DrivingRoute(Destination("End","",points.last()),points,listOf(RouteStep(0,"Depart",60.0)),500.0,60.0,"fixture")
        val tracker=RouteTracker(route)
        tracker.update(Fix(point,5f,20f,1000),1000)
        for(t in listOf(2000L,6000L,11000L)){
            val p=tracker.update(Fix(offsetPoint(point,90.0,250.0),45f,20f,t),t)
            assertFalse(p.offRoute);assertNull(p.remainingM)
        }
    }
}
