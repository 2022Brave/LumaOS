package com.lumaos.launcher.ui
import androidx.compose.animation.core.*
import androidx.compose.animation.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.Image
import androidx.compose.ui.unit.dp
import com.lumaos.launcher.R
import com.lumaos.launcher.core.*
import kotlinx.coroutines.delay

val LocalMotionBudget=staticCompositionLocalOf{MotionBudget(1,60f)}
@Composable fun <T> motionSpec():FiniteAnimationSpec<T>{
    return when(LocalMotionBudget.current.level){
        0->snap()
        1->tween(140,easing=CubicBezierEasing(0.22f,1f,0.36f,1f))
        2->spring(dampingRatio=0.88f,stiffness=Spring.StiffnessMedium)
        else->spring(dampingRatio=0.76f,stiffness=Spring.StiffnessMediumLow)
    }
}
@Composable fun StartupReveal(onFinished:()->Unit,modifier:Modifier=Modifier){
    val progress=remember{Animatable(0f)}
    val budget=LocalMotionBudget.current
    LaunchedEffect(budget.level){
        if(budget.level>0)progress.animateTo(1f,tween(if(budget.level==1)260 else 480,easing=CubicBezierEasing(0.22f,1f,0.36f,1f)))
        onFinished()
    }
    Box(modifier.fillMaxSize().background(Color.Black),contentAlignment=Alignment.Center){
        Column(horizontalAlignment=Alignment.CenterHorizontally,modifier=Modifier.graphicsLayer{alpha=progress.value;scaleX=0.90f+0.10f*progress.value;scaleY=scaleX}){
            Image(painterResource(R.drawable.ic_lumaos),contentDescription="LumaOS",modifier=Modifier.size(104.dp))
            Spacer(Modifier.height(12.dp))
            Text("LumaOS",color=Color.White,style=MaterialTheme.typography.headlineMedium)
        }
    }
}
@Composable fun DockGlyph(page:String,selected:Boolean){
    val accent=MaterialTheme.colorScheme.primary
    val normal=MaterialTheme.colorScheme.onSurfaceVariant
    val amount by animateFloatAsState(if(selected)1f else 0f,animationSpec=motionSpec(),label="Dock selection")
    val color=if(selected)accent else normal
    Canvas(Modifier.size(24.dp).graphicsLayer{scaleX=0.94f+0.06f*amount;scaleY=scaleX}){
        val w=size.width;val h=size.height;val sw=1.9.dp.toPx()
        fun line(x1:Float,y1:Float,x2:Float,y2:Float){drawLine(color,Offset(x1*w,y1*h),Offset(x2*w,y2*h),sw,cap=androidx.compose.ui.graphics.StrokeCap.Round)}
        fun path(vararg xy:Float){val q=Path();q.moveTo(xy[0]*w,xy[1]*h);for(i in 2 until xy.size step 2)q.lineTo(xy[i]*w,xy[i+1]*h);drawPath(q,color,style=Stroke(sw,cap=androidx.compose.ui.graphics.StrokeCap.Round,join=androidx.compose.ui.graphics.StrokeJoin.Round))}
        when(page){
            "Cockpit"->{drawArc(color,145f,250f,false,topLeft=Offset(w*.12f,h*.12f),size=androidx.compose.ui.geometry.Size(w*.76f,h*.76f),style=Stroke(sw));line(.5f,.52f,.73f,.31f);drawCircle(color,w*.055f,Offset(w*.5f,h*.52f))}
            "Map"->{path(.1f,.24f,.36f,.12f,.64f,.24f,.9f,.12f,.9f,.76f,.64f,.88f,.36f,.76f,.1f,.88f,.1f,.24f);line(.36f,.12f,.36f,.76f);line(.64f,.24f,.64f,.88f)}
            "Music"->{line(.39f,.2f,.39f,.73f);line(.39f,.2f,.82f,.12f);line(.82f,.12f,.82f,.61f);drawCircle(color,w*.13f,Offset(w*.26f,h*.75f));drawCircle(color,w*.13f,Offset(w*.69f,h*.63f))}
            "Apps"->{for(row in 0..2)for(col in 0..2)drawCircle(color,w*.07f,Offset(w*(.22f+col*.28f),h*(.22f+row*.28f)))}
            "Search"->{drawCircle(color,w*.27f,Offset(w*.42f,h*.42f),style=Stroke(sw));line(.62f,.62f,.86f,.86f)}
            "Saved"->path(.25f,.13f,.75f,.13f,.75f,.88f,.5f,.68f,.25f,.88f,.25f,.13f)
            else->{drawCircle(color,w*.29f,style=Stroke(sw));drawCircle(color,w*.10f,style=Stroke(sw));for(i in 0..7){val a=i*Math.PI/4;line(.5f+(.30*kotlin.math.cos(a)).toFloat(),.5f+(.30*kotlin.math.sin(a)).toFloat(),.5f+(.43*kotlin.math.cos(a)).toFloat(),.5f+(.43*kotlin.math.sin(a)).toFloat())}}
        }
    }
}
@OptIn(ExperimentalLayoutApi::class)
@Composable fun PerformanceControls(mode:PerformanceMode,device:DeviceBudget,budget:MotionBudget,onChange:(PerformanceMode)->Unit){
    Column(verticalArrangement=Arrangement.spacedBy(6.dp)){
        Text("Performance",style=MaterialTheme.typography.titleLarge)
        FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp)){PerformanceMode.entries.forEach{m->FilterChip(mode==m,{onChange(m)},{Text(m.label)})}}
        Text("Display request: ${budget.refreshHz.toInt()} Hz",style=MaterialTheme.typography.bodyMedium)
        Text("RAM: ${device.memoryMb} MiB · thermal status: ${device.thermal}"+if(device.powerSave)" · power saver" else "",style=MaterialTheme.typography.bodySmall)
        Text("Motion level ${budget.level}/3. Display requests are not measured FPS; Android and hardware may override them.",style=MaterialTheme.typography.bodySmall)
    }
}
