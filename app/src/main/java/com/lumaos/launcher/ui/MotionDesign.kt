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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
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

val LocalMotionBudget=compositionLocalOf{MotionBudget(1,60f)}

/** Native Compose timing curves shared across bounded interaction feedback. */
internal val LumaContinuityEasing=CubicBezierEasing(.22f,1f,.36f,1f)
internal val LumaPressEasing=CubicBezierEasing(.2f,0f,0f,1f)

@Composable internal fun decorativeMotionAllowed():Boolean =
    LocalV4DecorativeMotion.current && LocalMotionBudget.current.level>=2 &&
        LocalShellStyle.current!=ShellStyle.RETRO

/** Local budget already excludes Lite, driving surfaces and active guidance in the launcher.
 * Touch feedback does not require GPS confirmation or authorization for optical effects. */
@Composable internal fun interactionMotionAllowed():Boolean=LocalMotionBudget.current.level>0

@Composable internal fun feedbackSpec(pressed:Boolean):FiniteAnimationSpec<Float>{
    if(!interactionMotionAllowed())return snap()
    return when(LocalShellStyle.current){
        ShellStyle.RETRO->tween(if(pressed)70 else 100,easing=LinearEasing)
        ShellStyle.EXPRESSIVE->if(pressed)tween(90,easing=LumaPressEasing)
            else if(LocalMotionBudget.current.level>=2)spring(dampingRatio=.84f,stiffness=500f)
            else tween(180,easing=LumaContinuityEasing)
        ShellStyle.GLASS->tween(if(pressed)110 else 240,easing=if(pressed)LumaPressEasing else LumaContinuityEasing)
    }
}
/** Theme physics with a hard performance gate. Thermal/Eco/reduced motion always win. */
@Composable fun <T> motionSpec():FiniteAnimationSpec<T>{
    val level=LocalMotionBudget.current.level
    val spec=com.lumaos.launcher.ui.design.lumaTokens().motion
    return when{
        level==0->snap()
        spec.kind==com.lumaos.launcher.ui.design.MotionKind.LINEAR->tween(spec.durationMs,easing=LinearEasing)
        level==1->tween(spec.durationMs,easing=LumaContinuityEasing)
        else->spring(dampingRatio=spec.damping,stiffness=spec.stiffness)
    }
}
@Composable fun StartupReveal(onFinished:()->Unit,modifier:Modifier=Modifier){
    val progress=remember{Animatable(0f)}
    val budget=LocalMotionBudget.current
    val finish by rememberUpdatedState(onFinished)
    val accent=MaterialTheme.colorScheme.primary
    LaunchedEffect(Unit){
        if(budget.level>0)progress.animateTo(1f,tween(if(budget.level==1)280 else 520,easing=LumaContinuityEasing))
        finish()
    }
    Box(modifier.fillMaxSize().background(Color.Black),contentAlignment=Alignment.Center){
        Column(horizontalAlignment=Alignment.CenterHorizontally){
            Box(Modifier.size(126.dp),contentAlignment=Alignment.Center){
                Canvas(Modifier.fillMaxSize()){
                    val p=progress.value.coerceIn(0f,1f)
                    val d=size.minDimension*.84f
                    val top=Offset((size.width-d)/2,(size.height-d)/2)
                    drawArc(accent.copy(alpha=.12f),140f,260f,false,top,Size(d,d),style=Stroke(1.5.dp.toPx(),cap=StrokeCap.Round))
                    drawArc(brush=Brush.linearGradient(listOf(accent.copy(alpha=.1f),accent,Color.White)),startAngle=140f,sweepAngle=260f*p,useCenter=false,topLeft=top,size=Size(d,d),style=Stroke(2.dp.toPx(),cap=StrokeCap.Round))
                }
                Image(painterResource(R.drawable.ic_lumaos),contentDescription="LumaOS",modifier=Modifier.size(74.dp).graphicsLayer{alpha=progress.value;scaleX=.94f+.06f*progress.value;scaleY=scaleX})
            }
            Spacer(Modifier.height(6.dp))
            Text("LumaOS",color=Color.White,style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.SemiBold,modifier=Modifier.graphicsLayer{alpha=progress.value})
        }
    }
}
@Composable fun DockGlyph(page:String,selected:Boolean,filled:Boolean=false){
    val accent=if(filled)MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary
    val normal=MaterialTheme.colorScheme.onSurfaceVariant
    val amount by animateFloatAsState(if(selected)1f else 0f,animationSpec=motionSpec(),label="Dock selection")
    val color=if(selected)accent else normal
    Canvas(Modifier.size(24.dp).graphicsLayer{scaleX=0.94f+0.06f*amount;scaleY=scaleX}){
        val w=size.width;val h=size.height;val sw=1.9.dp.toPx()
        fun line(x1:Float,y1:Float,x2:Float,y2:Float){drawLine(color,Offset(x1*w,y1*h),Offset(x2*w,y2*h),sw,cap=androidx.compose.ui.graphics.StrokeCap.Round)}
        fun path(vararg xy:Float){val q=Path();q.moveTo(xy[0]*w,xy[1]*h);for(i in 2 until xy.size step 2)q.lineTo(xy[i]*w,xy[i+1]*h);drawPath(q,color,style=Stroke(sw,cap=androidx.compose.ui.graphics.StrokeCap.Round,join=androidx.compose.ui.graphics.StrokeJoin.Round))}
        when(page){
            "Home"->{path(.12f,.46f,.5f,.12f,.88f,.46f);path(.23f,.4f,.23f,.87f,.77f,.87f,.77f,.4f);path(.42f,.87f,.42f,.61f,.58f,.61f,.58f,.87f)}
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
        Text("Selected mode: ${mode.label}",style=MaterialTheme.typography.titleMedium)
        Text("Refresh target: ${budget.refreshHz.toInt()} Hz · not a measured frame rate",style=MaterialTheme.typography.bodyMedium)
        Text("Current display: "+(device.currentRefreshHz?.let{"${it.toInt()} Hz"}?:"Unavailable"),style=MaterialTheme.typography.bodyMedium)
        Text("Motion tier: ${budget.level} · hardware and power limits still apply",style=MaterialTheme.typography.bodyMedium)
        Text("Android API ${android.os.Build.VERSION.SDK_INT} · RAM: ${device.memoryMb} MiB",style=MaterialTheme.typography.bodySmall)
        Text("Thermal status: ${device.reportedThermal?.toString()?:"Not exposed"}"+if(device.powerSave)" · power saver" else "",style=MaterialTheme.typography.bodySmall)
        if(device.memoryPressure)Text("Android reports low available memory; conservative rendering active.",style=MaterialTheme.typography.labelMedium)
        if(device.reportedThermal==null)Text("Thermal monitoring unavailable; conservative rendering active.",style=MaterialTheme.typography.labelMedium)
        else if(device.thermal>device.reportedThermal)Text("Cooling recovery: conservative rendering remains active.",style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.primary)
        Text("Motion level ${budget.level}/3. Display refresh is not measured app FPS.",style=MaterialTheme.typography.bodySmall)
    }
}
