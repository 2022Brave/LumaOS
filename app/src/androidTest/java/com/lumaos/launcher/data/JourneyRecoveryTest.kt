package com.lumaos.launcher.data

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.lumaos.launcher.core.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class JourneyRecoveryTest{
    private val prefs=InstrumentationRegistry.getInstrumentation().targetContext
        .getSharedPreferences("test_journey_recovery",Context.MODE_PRIVATE)
    private val store=JourneyRecovery(prefs)
    private val destination=Destination("Office","Road",Coordinates(28.5,77.3))
    @Before fun reset(){prefs.edit().clear().commit()}
    @After fun clean(){prefs.edit().clear().commit()}
    @Test fun retainsOriginalRoutePreferencesAcrossInstances(){
        val options=RouteOptions(avoidTolls=true,avoidHighways=false)
        assertTrue(store.save(destination,options))
        assertEquals(RecoveryRecord(destination,options),JourneyRecovery(prefs).read())
        assertTrue(store.clear())
        assertNull(store.read())
    }
    @Test fun legacyRecordRetainsDestinationWithoutInventingPreferences(){
        prefs.edit().putString("destination","""{"name":"Office","address":"Road","lat":28.5,"lon":77.3}""").commit()
        assertEquals(RecoveryRecord(destination,null),store.read())
    }
    @Test fun invalidRecordDoesNotProduceRoute(){
        prefs.edit().putString("destination","""{"name":"Office","lat":999,"lon":77.3}""").commit()
        assertNull(store.read())
    }
}
