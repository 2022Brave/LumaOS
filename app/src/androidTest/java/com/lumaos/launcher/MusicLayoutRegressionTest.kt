package com.lumaos.launcher

import android.content.Context
import android.content.pm.ActivityInfo
import android.media.session.PlaybackState
import android.os.SystemClock
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.lumaos.launcher.core.MediaClock
import com.lumaos.launcher.core.MusicStyle
import com.lumaos.launcher.data.CockpitPreferences
import org.junit.Assert.assertEquals
import com.lumaos.launcher.ui.LumaTheme
import com.lumaos.launcher.ui.ShellStyle
import com.lumaos.launcher.ui.V4Music
import com.lumaos.launcher.ui.MusicPanel
import com.lumaos.launcher.ui.MusicStylePicker
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MusicLayoutRegressionTest{
    @get:Rule val compose=createAndroidComposeRule<LayoutTestActivity>()
    private fun orientation(requested:Int){
        compose.runOnUiThread{compose.activity.requestedOrientation=requested}
        val expected=if(requested==ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE)
            android.content.res.Configuration.ORIENTATION_LANDSCAPE else android.content.res.Configuration.ORIENTATION_PORTRAIT
        compose.waitUntil(timeoutMillis=10000){compose.activity.resources.configuration.orientation==expected}
        compose.waitForIdle()
    }
    private fun fixture()=MediaSnapshot(connected=true,packageName="test.fixture",appName="Fixture",title="Track fixture",artist="Artist fixture",
        actions=PlaybackState.ACTION_PLAY or PlaybackState.ACTION_SKIP_TO_PREVIOUS or PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SEEK_TO,
        clock=MediaClock(20000,180000,SystemClock.elapsedRealtime(),false,1f))

    @Test fun shortImmersiveMusicShowsPlaybackControls()=shortLandscape(MusicStyle.IMMERSIVE)
    @Test fun shortGlassMusicShowsPlaybackControls()=shortLandscape(MusicStyle.LUMA_GLASS)
    private fun shortLandscape(style:MusicStyle){
        orientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE)
        compose.setContent{
            LumaTheme(0,true){
                Box(Modifier.size(360.dp,180.dp)){
                    MusicPanel(fixture(),style,false,false,{},Modifier.fillMaxSize())
                }
            }
        }
        compose.onNodeWithTag("dedicated-landscape-player").assertIsDisplayed()
        if(style==MusicStyle.LUMA_GLASS)compose.onNodeWithTag("luma-glass-controls").assertIsDisplayed()
        checkControls()
    }

    @Test fun portraitGlassMusicShowsPlaybackControls(){
        orientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT)
        compose.setContent{
            LumaTheme(0,true){
                Box(Modifier.size(300.dp,440.dp)){
                    MusicPanel(fixture(),MusicStyle.LUMA_GLASS,false,false,{},Modifier.fillMaxSize(),dedicated=true)
                }
            }
        }
        compose.onNodeWithTag("luma-glass-controls").assertIsDisplayed()
        checkControls()
    }

    @Test fun modernMiniPlayerKeepsAllThreeLargeControlsOnCompactDisplay(){
        compose.setContent{
            LumaTheme(0,true){
                Box(Modifier.size(320.dp,100.dp)){
                    com.lumaos.launcher.ui.V4MiniPlayer(fixture(),Modifier.fillMaxSize(),{},compact=true)
                }
            }
        }
        val density=compose.activity.resources.displayMetrics.density
        for(tag in listOf("v4-previous","v4-play-pause","v4-next")){
            val b=compose.onNodeWithTag(tag).assertIsDisplayed().assertIsEnabled().fetchSemanticsNode().boundsInRoot
            org.junit.Assert.assertTrue("$tag is at least 48dp",b.width>=48*density-1&&b.height>=48*density-1)
        }
    }
    @Test fun driveKeepsMediaVisibleForAllDesignLanguages(){
        orientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT)
        var style by mutableStateOf(ShellStyle.RETRO)
        compose.setContent{
            LumaTheme(17,true,style){
                Box(Modifier.size(360.dp,380.dp)){
                    com.lumaos.launcher.ui.V4DriveOverlay(
                        LumaViewModel.NativeState(),null,45f,{}, {}, {},
                        com.lumaos.launcher.core.CanvasLayout.default(
                            com.lumaos.launcher.core.CanvasPreset.valueOf(style.name),
                            com.lumaos.launcher.core.CanvasSurface.DRIVE,true),
                        true,fixture(),{})
                }
            }
        }
        val density=compose.activity.resources.displayMetrics.density
        for(theme in ShellStyle.entries){
            compose.runOnIdle{style=theme}
            compose.onNodeWithTag("drive-media-player").assertIsDisplayed()
            compose.onNodeWithTag("drive-speed").assertIsDisplayed()
            for(tag in listOf("v4-previous","v4-play-pause","v4-next")){
                val b=compose.onNodeWithTag(tag).assertIsDisplayed().assertIsEnabled().fetchSemanticsNode().boundsInRoot
                val min=if(tag=="v4-play-pause")80 else 64
                org.junit.Assert.assertTrue("$theme $tag target",b.width>=min*density-1&&b.height>=min*density-1)
            }
        }
    }

    @Test fun driveTrackDetailsAreOptionalWithoutLosingTransport(){
        orientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT)
        var config by mutableStateOf(com.lumaos.launcher.core.DriveMediaLayout(
            content=com.lumaos.launcher.core.DriveMediaContent.TRACK))
        compose.setContent{
            LumaTheme(0,true){
                Box(Modifier.size(360.dp,500.dp)){
                    com.lumaos.launcher.ui.V4DriveOverlay(
                        LumaViewModel.NativeState(),null,45f,{}, {}, {},
                        com.lumaos.launcher.core.CanvasLayout.default(
                            com.lumaos.launcher.core.CanvasPreset.EXPRESSIVE,
                            com.lumaos.launcher.core.CanvasSurface.DRIVE,true),
                        true,fixture(),{},mediaLayout=config)
                }
            }
        }
        compose.onNodeWithTag("drive-media-track").assertIsDisplayed()
        compose.onNodeWithTag("v4-play-pause").assertIsDisplayed()
        compose.runOnIdle{config=config.copy(content=com.lumaos.launcher.core.DriveMediaContent.CONTROLS)}
        compose.onNodeWithTag("drive-media-track").assertDoesNotExist()
        for(tag in listOf("v4-previous","v4-play-pause","v4-next")){
            compose.onNodeWithTag(tag).assertIsDisplayed().assertIsEnabled()
        }
    }

    @Test fun driveMediaContentPersistsIndependentlyPerThemeAndOrientation(){
        val prefs=compose.activity.getSharedPreferences("drive_media_content_test",Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        try{
            val track=com.lumaos.launcher.core.DriveMediaLayout(
                com.lumaos.launcher.core.DriveMediaPlacement.RIGHT,.8f,com.lumaos.launcher.core.DriveMediaContent.TRACK)
            val controls=com.lumaos.launcher.core.DriveMediaLayout(content=com.lumaos.launcher.core.DriveMediaContent.CONTROLS)
            com.lumaos.launcher.ui.saveDriveMedia(prefs,true,ShellStyle.GLASS,track)
            com.lumaos.launcher.ui.saveDriveMedia(prefs,false,ShellStyle.GLASS,controls)
            assertEquals(track,com.lumaos.launcher.ui.loadDriveMedia(prefs,true,ShellStyle.GLASS))
            assertEquals(controls,com.lumaos.launcher.ui.loadDriveMedia(prefs,false,ShellStyle.GLASS))
            assertEquals(com.lumaos.launcher.core.DriveMediaContent.AUTO,
                com.lumaos.launcher.ui.loadDriveMedia(prefs,true,ShellStyle.RETRO).content)
        }finally{prefs.edit().clear().commit()}
    }

    @Test fun modernPlaybackButtonsAreLargeInWideLayout(){
        compose.setContent{
            LumaTheme(0,true){
                Box(Modifier.size(300.dp,100.dp)){
                    com.lumaos.launcher.ui.V4Playback(fixture(),Modifier.fillMaxSize(),large=true)
                }
            }
        }
        val density=compose.activity.resources.displayMetrics.density
        for(tag in listOf("v4-previous","v4-play-pause","v4-next")){
            val b=compose.onNodeWithTag(tag).assertIsDisplayed().assertIsEnabled().fetchSemanticsNode().boundsInRoot
            org.junit.Assert.assertTrue("$tag is at least 70dp",b.width>=70*density-1&&b.height>=70*density-1)
        }
    }

    @Test fun eachModernThemeKeepsTransportVisibleInShortLandscape(){
        orientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE)
        var style by mutableStateOf(ShellStyle.RETRO)
        compose.setContent{
            LumaTheme(17,true,style){
                Box(Modifier.size(440.dp,180.dp)){
                    V4Music(fixture(),{}, {},Modifier.fillMaxSize())
                }
            }
        }
        for(theme in ShellStyle.entries){
            compose.runOnIdle{style=theme}
            compose.onNodeWithTag("music-layout-${theme.name}").assertIsDisplayed()
            for(tag in listOf("v4-previous","v4-play-pause","v4-next")){
                val bounds=compose.onNodeWithTag(tag).assertIsDisplayed().assertIsEnabled().fetchSemanticsNode().boundsInRoot
                val density=compose.activity.resources.displayMetrics.density
                org.junit.Assert.assertTrue("$theme $tag target",bounds.width>=48*density-1&&bounds.height>=48*density-1)
            }
        }
    }

    @Test fun playerPickerOffersOnlyTwoStyles(){
        compose.setContent{
            LumaTheme(0,true){
                var selection by remember{mutableStateOf(MusicStyle.IMMERSIVE)}
                MusicStylePicker(selection){selection=it}
            }
        }
        compose.onNodeWithTag("music-style-IMMERSIVE").assertIsSelected()
        compose.onNodeWithTag("music-style-LUMA_GLASS").performClick().assertIsSelected()
        compose.onNodeWithTag("music-style-IMMERSIVE").assertIsNotSelected()
        for(id in listOf("EXPRESSIVE","VINYL","BENTO","MINIMAL","PULSE")){
            compose.onNodeWithTag("music-style-"+id).assertDoesNotExist()
        }
    }

    @Test fun legacyMusicPreferenceIsRewrittenWhenPersonalLayoutLoads(){
        val context=compose.activity.applicationContext
        val raw=context.getSharedPreferences("luma_cockpit",Context.MODE_PRIVATE)
        val prefix="regression_music_"
        val key=prefix+"music"
        try{
            raw.edit().putString(key,"VINYL").commit()
            val store=CockpitPreferences(context)
            assertEquals(MusicStyle.IMMERSIVE,store.load(prefix).music)
            assertEquals("IMMERSIVE",raw.getString(key,null))
            raw.edit().putString(key,"LUMA_GLASS").commit()
            assertEquals(MusicStyle.LUMA_GLASS,store.load(prefix).music)
        }finally{raw.edit().remove(key).commit()}
    }
    private fun checkControls(){
        compose.onNodeWithText("Track fixture").assertIsDisplayed()
        compose.onNodeWithContentDescription("Previous track").assertIsDisplayed().assertIsEnabled()
        compose.onNodeWithContentDescription("Play").assertIsDisplayed().assertIsEnabled()
        compose.onNodeWithContentDescription("Next track").assertIsDisplayed().assertIsEnabled()
    }
}
