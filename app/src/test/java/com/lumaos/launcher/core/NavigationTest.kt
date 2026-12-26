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
    @Test fun externalHintsOnlyUseRecognizedUnambiguousInstructions(){
        val g=Guidance(Provider.GOOGLE,"g","In 450 m, turn right","Continue on road",1)
        assertEquals(ManoeuvreGlyph.RIGHT,externalManoeuvreGlyph(g))
        assertEquals(ManoeuvreGlyph.LEFT,externalManoeuvreGlyph(g.copy(title="450 m",detail="Keep left")))
        assertEquals(ManoeuvreGlyph.UNKNOWN,externalManoeuvreGlyph(g.copy(detail="Turn left")))
        assertEquals(ManoeuvreGlyph.UNKNOWN,externalManoeuvreGlyph(g.copy(title="450 m Right Road",detail="")))
    }
    @Test fun arrivalClockDoesNotCancelTurnOrAnnounceArrival(){
        val g=Guidance(Provider.GOOGLE,"g","180 m · Turn left","Arrive 13:56",1)
        assertEquals(ManoeuvreGlyph.LEFT,externalManoeuvreGlyph(g))
        assertEquals("13:56",parseExternalTelemetry(g).etaLabel)
        assertEquals(ManoeuvreGlyph.LEFT,externalManoeuvreGlyph(g.copy(detail="Arrive at 1:56 PM")))
        assertEquals(ManoeuvreGlyph.UNKNOWN,externalManoeuvreGlyph(g.copy(title="On Main Road")))
        assertEquals(ManoeuvreGlyph.ARRIVAL,externalManoeuvreGlyph(g.copy(title="Arrive at your destination",detail="")))
        assertEquals(ManoeuvreGlyph.UNKNOWN,externalManoeuvreGlyph(g.copy(detail="Turn right")))
    }
    @Test fun explicitProviderDoesNotFallBack(){assertNull(GuidanceReducer.choose(listOf(sample()),Provider.WAZE))}
    @Test fun unselectedProviderStillOwnsActiveExternalSession(){
        val list=listOf(sample())
        val hidden=GuidanceReducer.session(list,Provider.WAZE)
        assertTrue(hidden.active)
        assertNull(hidden.guidance)
        val visible=GuidanceReducer.session(list,Provider.GOOGLE)
        assertTrue(visible.active)
        assertEquals(Provider.GOOGLE,visible.guidance?.provider)
        assertEquals(ExternalNavigationSession(),GuidanceReducer.session(emptyList(),Provider.GOOGLE))
        assertEquals(ExternalNavigationSession(),GuidanceReducer.session(listOf(sample(ongoing=false))))
    }
    @Test fun emptySnapshotClears(){assertNull(GuidanceReducer.choose(emptyList()))}
    @Test fun providersNeverMerged(){val s=listOf(sample(),sample("com.waze",time=2));assertEquals(Provider.WAZE,GuidanceReducer.choose(s)?.provider);assertEquals(Provider.GOOGLE,GuidanceReducer.choose(s,Provider.GOOGLE)?.provider)}
    @Test fun staleOrInaccurateFix(){val f=Fix(Coordinates(30.0,78.0),10f,50f,1000);assertTrue(f.usable(2000));assertFalse(f.usable(12000));assertFalse(f.copy(accuracyM=100f).usable(2000));assertFalse(f.usable(900))}
    @Test(expected=IllegalArgumentException::class) fun rejectInvalidCoordinates(){Coordinates(91.0,0.0)}
}
