package com.lumaos.launcher

import android.view.KeyEvent
import com.lumaos.launcher.core.MediaKeyPressGate

/** Shared hardware-key bridge for both LumaOS dashboards. Only consume a command
 * after the remote media session accepts it; local/vendor media handling stays intact. */
internal class ForegroundMediaKeys(private val send:(String)->Boolean=MediaBridge::remoteHardwareCommand){
    private val gate=MediaKeyPressGate()
    fun dispatch(event:KeyEvent):Boolean{
        val action=when(event.keyCode){
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE->"toggle"
            KeyEvent.KEYCODE_MEDIA_PLAY->"play"
            KeyEvent.KEYCODE_MEDIA_PAUSE->"pause"
            KeyEvent.KEYCODE_MEDIA_NEXT->"next"
            KeyEvent.KEYCODE_MEDIA_PREVIOUS->"previous"
            else->return false
        }
        return when(event.action){
            KeyEvent.ACTION_DOWN->gate.down(event.deviceId,event.keyCode,event.repeatCount,event.downTime){send(action)}
            KeyEvent.ACTION_UP->gate.up(event.deviceId,event.keyCode,event.downTime)
            else->false
        }
    }
    fun clear()=gate.clear()
}
