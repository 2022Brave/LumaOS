package com.lumaos.launcher.ui

import android.content.res.Configuration
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.lumaos.launcher.core.MotionBudget
import com.lumaos.launcher.core.orientationTransitionMillis
import com.lumaos.launcher.core.continuityClass
import com.lumaos.launcher.core.continuityChanged
import com.lumaos.launcher.core.continuityOffsetDp

// Read animated value in draw phase; avoid recomposing the whole map every frame.
val LocalOrientationProgress=compositionLocalOf<State<Float>>{mutableFloatStateOf(1f)}
val LocalOrientationChromeLevel=compositionLocalOf{0}
@Composable
fun rememberOrientationProgress(budget:MotionBudget):State<Float>{
    val configuration=LocalConfiguration.current
    val orientation=configuration.orientation
    val current=continuityClass(orientation,configuration.screenWidthDp)
    val progress=remember{Animatable(1f)}
    var previous by remember{mutableStateOf(current)}
    LaunchedEffect(current,budget.level){
        val changed=continuityChanged(previous,current)
        previous=current
        val duration=orientationTransitionMillis(budget.level)
        if(duration==0||orientation==Configuration.ORIENTATION_UNDEFINED){
            progress.snapTo(1f)
        }else if(changed){
            // Rapid reverse rotations cancel the previous job and begin a fresh short settle.
            // A second rotation during the settle retargets from the current value.
            if(progress.value>=.999f)progress.snapTo(0f)
            progress.animateTo(1f,tween(duration,easing=CubicBezierEasing(0.22f,1f,0.36f,1f)))
        }else if(progress.value<1f){
            progress.animateTo(1f,tween(duration,easing=CubicBezierEasing(0.22f,1f,0.36f,1f)))
        }
    }
    return progress.asState()
}

@Composable
fun Modifier.orientationReflow(horizontal:Boolean):Modifier{
    val progress=LocalOrientationProgress.current
    val distance=with(LocalDensity.current){continuityOffsetDp(LocalOrientationChromeLevel.current).dp.toPx()}
    return graphicsLayer{
        val offset=(1f-progress.value.coerceIn(0f,1f))*distance
        if(horizontal)translationX=offset else translationY=offset
        // Never obscure controls or introduce a full-window fade.
    }
}
