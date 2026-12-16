package com.lumaos.launcher

import android.content.pm.ActivityInfo
import android.media.session.PlaybackState
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.lumaos.launcher.core.MusicStyle
import com.lumaos.launcher.ui.LumaTheme
import com.lumaos.launcher.ui.MusicPanel
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MusicLayoutRegressionTest{
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    @Test fun shortDedicatedMusicShowsPlaybackControls(){
        compose.runOnUiThread{compose.activity.requestedOrientation=ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE}
        compose.waitForIdle()
        compose.setContent{
            LumaTheme(0,true){
                Box(Modifier.size(360.dp,180.dp)){
                    MusicPanel(
                        MediaSnapshot(connected=true,packageName="test.fixture",appName="Fixture",title="Track fixture",artist="Artist fixture",actions=PlaybackState.ACTION_PLAY or PlaybackState.ACTION_SKIP_TO_PREVIOUS or PlaybackState.ACTION_SKIP_TO_NEXT),
                        MusicStyle.BENTO,false,false,{},Modifier.size(360.dp,180.dp)
                    )
                }
            }
        }
        compose.onNodeWithTag("dedicated-landscape-player").assertIsDisplayed()
        compose.onNodeWithText("Track fixture").assertIsDisplayed()
        compose.onNodeWithContentDescription("Previous track").assertIsDisplayed().assertIsEnabled()
        compose.onNodeWithContentDescription("Play").assertIsDisplayed().assertIsEnabled()
        compose.onNodeWithContentDescription("Next track").assertIsDisplayed().assertIsEnabled()
    }
}
