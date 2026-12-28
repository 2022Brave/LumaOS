package com.lumaos.launcher
import android.media.session.PlaybackState
import org.junit.Assert.*
import org.junit.Test
class MediaCapabilitiesTest{
    @Test fun transientRefreshFailureIsBoundedAndSuccessfulPollResetsIt(){
        val health=MediaRefreshHealth(3)
        assertFalse(health.failed())
        assertFalse(health.failed())
        assertTrue(health.failed())
        health.recovered()
        assertEquals(0,health.consecutiveFailures)
        assertFalse(health.failed())
    }
    @Test fun toggleOnlySessionUsesOneMediaButtonNotSeparateTransport(){
        val toggle=MediaSnapshot(actions=PlaybackState.ACTION_PLAY_PAUSE)
        assertEquals(PlaybackDispatch.TOGGLE_KEY,playbackDispatch(toggle,true))
        assertEquals(PlaybackDispatch.TOGGLE_KEY,playbackDispatch(toggle,false))
        assertEquals(PlaybackDispatch.PLAY,playbackDispatch(toggle.copy(actions=PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PLAY_PAUSE),true))
        assertEquals(PlaybackDispatch.UNAVAILABLE,playbackDispatch(MediaSnapshot(),true))
    }
    @Test fun legacyFallbackNeverInventsSeekOrOverridesExplicitActions(){
        val legacy=MediaSnapshot(sessionButtons=true)
        assertTrue(legacy.supports(PlaybackState.ACTION_PLAY))
        assertTrue(legacy.supports(PlaybackState.ACTION_SKIP_TO_NEXT))
        assertFalse(legacy.supports(PlaybackState.ACTION_SEEK_TO))
        assertFalse(legacy.copy(actions=PlaybackState.ACTION_PAUSE).supports(PlaybackState.ACTION_SKIP_TO_NEXT))
        assertFalse(MediaSnapshot().supports(PlaybackState.ACTION_PLAY))
    }
}
