package com.lumaos.launcher.core
import org.junit.Assert.*
import org.junit.Test
class NavigationTest{
    private fun sample(pkg:String="com.google.android.apps.maps",category:String?="navigation",ongoing:Boolean=true,summary:Boolean=false,time:Long=1)=NotificationSample(pkg,pkg,category,"",ongoing,summary,"Turn right","450 m",time)
    @Test fun mapplsPackage(){assertEquals(Provider.MAPPLS,GuidanceReducer.parse(sample("com.mmi.maps"))?.provider)}
    @Test fun filtersNonGuidance(){assertNull(GuidanceReducer.parse(sample(category="message")));assertNull(GuidanceReducer.parse(sample(ongoing=false)));assertNull(GuidanceReducer.parse(sample(summary=true)));assertNull(GuidanceReducer.parse(sample("other.app")))}
    @Test fun fallbackRequiresKnownAppOngoingAndTurnDistance(){
        assertNotNull(GuidanceReducer.parse(sample("com.waze",category=null)))
        assertNull(GuidanceReducer.parse(sample("com.waze",category=null).copy(title="Traffic update")))
        assertNull(GuidanceReducer.parse(sample("com.waze",category="message")))
    }
    @Test fun unrelatedCategoryCannotOverrideNavigationChannel(){
        assertNull(GuidanceReducer.parse(sample(category="message").copy(channel="navigation")))
    }
    @Test fun detailOnlyGuidanceHasTitle(){
        val g=GuidanceReducer.parse(sample().copy(title="",detail="Turn right in 450 m"))!!
        assertEquals("Turn right in 450 m",g.title)
        assertEquals("",g.detail)
    }
    @Test fun explicitProviderDoesNotFallBack(){assertNull(GuidanceReducer.choose(listOf(sample()),Provider.WAZE))}
    @Test fun emptySnapshotClears(){assertNull(GuidanceReducer.choose(emptyList()))}
    @Test fun providersNeverMerged(){val s=listOf(sample(),sample("com.waze",time=2));assertEquals(Provider.WAZE,GuidanceReducer.choose(s)?.provider);assertEquals(Provider.GOOGLE,GuidanceReducer.choose(s,Provider.GOOGLE)?.provider)}
    @Test fun staleOrInaccurateFix(){val f=Fix(Coordinates(30.0,78.0),10f,50f,1000);assertTrue(f.usable(2000));assertFalse(f.usable(12000));assertFalse(f.copy(accuracyM=100f).usable(2000));assertFalse(f.usable(900))}
    @Test(expected=IllegalArgumentException::class) fun rejectInvalidCoordinates(){Coordinates(91.0,0.0)}
}
