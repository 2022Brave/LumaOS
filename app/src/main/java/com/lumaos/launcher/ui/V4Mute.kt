package com.lumaos.launcher.ui

import android.media.AudioManager
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay

@Composable fun V4Mute(){
    val context=LocalContext.current
    val manager=remember(context){context.getSystemService(AudioManager::class.java)}
    fun muted()=runCatching{manager?.isStreamMute(AudioManager.STREAM_MUSIC)==true}.getOrDefault(false)
    var isMuted by remember{mutableStateOf(muted())}
    val owner=LocalLifecycleOwner.current
    LaunchedEffect(owner,manager){owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED){while(true){isMuted=muted();delay(1000)}}}
    val ink=if(isMuted)MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    IconButton(onClick={
        val wasMuted=muted()
        val result=runCatching{manager?.adjustStreamVolume(AudioManager.STREAM_MUSIC,if(wasMuted)AudioManager.ADJUST_UNMUTE else AudioManager.ADJUST_MUTE,0)}
        isMuted=muted()
        if(result.isFailure||isMuted==wasMuted)Toast.makeText(context,"Media volume is controlled by this device",Toast.LENGTH_SHORT).show()
    },enabled=manager!=null,modifier=Modifier.size(48.dp).semantics{contentDescription=if(isMuted)"Unmute media" else "Mute media"}){
        Canvas(Modifier.size(24.dp)){
            val w=size.width;val h=size.height;val s=2.dp.toPx()
            val p=Path().apply{moveTo(w*.1f,h*.36f);lineTo(w*.33f,h*.36f);lineTo(w*.58f,h*.13f);lineTo(w*.58f,h*.87f);lineTo(w*.33f,h*.64f);lineTo(w*.1f,h*.64f);close()}
            drawPath(p,ink,style=Stroke(s,cap=StrokeCap.Round))
            if(isMuted){drawLine(ink,Offset(w*.72f,h*.35f),Offset(w*.95f,h*.65f),s,StrokeCap.Round);drawLine(ink,Offset(w*.95f,h*.35f),Offset(w*.72f,h*.65f),s,StrokeCap.Round)}
            else drawLine(ink,Offset(w*.75f,h*.27f),Offset(w*.75f,h*.73f),s,StrokeCap.Round)
        }
    }
}
