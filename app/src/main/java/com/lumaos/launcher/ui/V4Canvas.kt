package com.lumaos.launcher.ui

import android.content.SharedPreferences
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.lumaos.launcher.LumaViewModel
import com.lumaos.launcher.core.*
import kotlin.math.roundToInt

fun loadCanvas(prefs:SharedPreferences,portrait:Boolean,style:ShellStyle=ShellStyle.EXPRESSIVE):CanvasLayout{
    val defaults=CanvasLayout.default(CanvasPreset.valueOf(style.name))
    val widgets=CanvasWidget.entries.associateWith{w->
        val themed="canvas_${style.name}_${portrait}_${w.name}_";val legacy="canvas_${portrait}_${w.name}_";val k=if(prefs.contains(themed+"x"))themed else legacy;val d=defaults.widgets.getValue(w)
        CanvasRect(prefs.getFloat(k+"x",d.x),prefs.getFloat(k+"y",d.y),prefs.getFloat(k+"w",d.width),prefs.getFloat(k+"h",d.height)).sanitized(w)
    }
    return if(widgets.any{(w,r)->widgets.any{(other,q)->w!=other&&r.intersects(q)}})defaults else CanvasLayout(widgets)
}
fun saveCanvas(prefs:SharedPreferences,portrait:Boolean,layout:CanvasLayout,style:ShellStyle=ShellStyle.EXPRESSIVE){prefs.edit().apply{layout.widgets.forEach{(w,r)->val k="canvas_${style.name}_${portrait}_${w.name}_";putFloat(k+"x",r.x);putFloat(k+"y",r.y);putFloat(k+"w",r.width);putFloat(k+"h",r.height)}}.apply()}
@Composable fun V4MapOverlay(native:LumaViewModel.NativeState,guidance:Guidance?,speed:Float?,onSearch:()->Unit,onStop:()->Unit,onSaved:()->Unit,layout:CanvasLayout,controlsVisible:Boolean,modifier:Modifier=Modifier,externalActive:Boolean=false,driveMode:Boolean=false,rpm:Float?=null,coolant:Float?=null){
    BoxWithConstraints(modifier.fillMaxSize()){
        val active=native.route!=null||native.busy||native.error!=null||guidance!=null||externalActive
        val c=MaterialTheme.colorScheme
        val style=LocalShellStyle.current
        // Keep the native map's 48dp control rail separate from editable widgets.
        val rail=if(controlsVisible)64.dp else 0.dp
        val canvasW=(maxWidth-rail).coerceAtLeast(1.dp)
        val canvasH=maxHeight
        val fontScale=LocalDensity.current.fontScale.coerceAtLeast(1f)
        val displayLayout=layout.fitForDisplay(canvasW.value,canvasH.value,mapOf(
            CanvasWidget.TURN to (if(externalActive)152f else 120f)*fontScale,
            CanvasWidget.JOURNEY to 100f*fontScale,
            CanvasWidget.SPEED to (if(driveMode)112f else 88f)*fontScale
        ))
        val compact=displayLayout==null
        val fitted=displayLayout?:layout
        val showJourney=native.route!=null
        val showGauge=active||driveMode
        val gaugeSize=if(driveMode)132.dp else 96.dp
        val integratedSpeed=compact&&showJourney&&showGauge&&canvasH<340.dp
        val instrument:@Composable (Modifier)->Unit={m->
            V4Glass(m){
                if(driveMode||style==ShellStyle.RETRO) V4Gauge(speed,180f,"km/h",Modifier.fillMaxSize().testTag(if(driveMode)"drive-speed" else "map-speed"))
                else Column(Modifier.fillMaxWidth().padding(8.dp),horizontalAlignment=Alignment.CenterHorizontally){
                    Text(speed?.roundToInt()?.toString()?:"—",style=MaterialTheme.typography.headlineMedium,fontWeight=androidx.compose.ui.text.font.FontWeight.Bold,color=c.primary,maxLines=1)
                    Text("km/h",style=MaterialTheme.typography.labelSmall)
                }
            }
        }
        if(active){
            val turn=fitted.widgets.getValue(CanvasWidget.TURN)
            if(compact) V4Turn(native,guidance,onSearch,onStop,Modifier.align(Alignment.TopStart).padding(start=8.dp,top=8.dp,end=if(controlsVisible)64.dp else 8.dp).fillMaxWidth(),externalActive)
            else V4Turn(native,guidance,onSearch,onStop,Modifier.offset(canvasW*turn.x,canvasH*turn.y).width(canvasW*turn.width).height(canvasH*turn.height),externalActive)
        }else if(controlsVisible){
            Row(Modifier.align(Alignment.TopStart).padding(start=8.dp,end=64.dp,top=8.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                Button(onClick=onSearch,modifier=Modifier.heightIn(min=56.dp).testTag("v4-find-destination")){Text("Find destination")}
                if(canvasW>=320.dp)FilledTonalButton(onClick=onSaved,modifier=Modifier.heightIn(min=56.dp)){Text("Saved places")}
            }
            if(canvasW<320.dp)FilledTonalButton(onClick=onSaved,modifier=Modifier.align(Alignment.TopStart).padding(start=8.dp,top=72.dp).heightIn(min=48.dp)){Text("Saved places")}
        }
        if(compact){
            if(showJourney)V4Journey(native,Modifier.align(Alignment.BottomStart).padding(start=8.dp,end=rail+8.dp,bottom=8.dp).widthIn(max=560.dp).fillMaxWidth(),showSpeed=integratedSpeed,speed=speed,driveMode=driveMode)
            if(showGauge&&!integratedSpeed){
                val bottom=if(showJourney)100.dp else 8.dp
                val size=minOf(gaugeSize,maxOf(88.dp,canvasH*.34f))
                instrument(Modifier.align(if(style==ShellStyle.RETRO)Alignment.BottomStart else Alignment.BottomEnd).padding(start=8.dp,end=rail+8.dp,bottom=bottom).size(size,if(driveMode)size else 80.dp))
            }
        }else{
            val trip=fitted.widgets.getValue(CanvasWidget.JOURNEY)
            val gauge=fitted.widgets.getValue(CanvasWidget.SPEED)
            if(showJourney)V4Journey(native,Modifier.offset(canvasW*trip.x,canvasH*trip.y).width(canvasW*trip.width).height(canvasH*trip.height))
            if(showGauge)instrument(Modifier.offset(canvasW*gauge.x,canvasH*gauge.y).width(canvasW*gauge.width).height(canvasH*gauge.height))
        }
        // Do not render placeholder ECU values. Unsupported PIDs stay on the Vehicle page.
        if(driveMode&&(rpm!=null||coolant!=null)&&!active&&canvasH>=300.dp){
            V4Glass(Modifier.align(if(style==ShellStyle.RETRO)Alignment.BottomEnd else Alignment.BottomStart).padding(start=8.dp,end=rail+8.dp,bottom=8.dp).widthIn(max=208.dp)){
                Row(Modifier.padding(12.dp),horizontalArrangement=Arrangement.spacedBy(16.dp)){
                    rpm?.let{V4Metric(it.roundToInt().toString(),"RPM",Modifier.width(80.dp))}
                    coolant?.let{V4Metric("${it.roundToInt()} °C","Coolant",Modifier.width(80.dp))}
                }
            }
        }
    }
}
@Composable fun V4CanvasEditor(layout:CanvasLayout,onChange:(CanvasLayout)->Unit,onSave:()->Unit,modifier:Modifier=Modifier,onCancel:()->Unit=onSave){
    var draft by remember(layout){mutableStateOf(layout)}
    var selected by remember{mutableStateOf(CanvasWidget.TURN)}
    val c=MaterialTheme.colorScheme
    val preset=CanvasPreset.valueOf(LocalShellStyle.current.name)
    V4Backdrop(modifier.fillMaxSize().testTag("v4-canvas")){
        Column(Modifier.fillMaxSize().padding(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()){
            val wide=maxWidth>=480.dp&&maxWidth>maxHeight
            val preview:@Composable (Modifier)->Unit={m->BoxWithConstraints(m.clip(RoundedCornerShape(24.dp)).background(c.surfaceContainerLow).border(1.dp,c.outlineVariant,RoundedCornerShape(24.dp))){
                val w=maxWidth;val h=maxHeight
                Canvas(Modifier.fillMaxSize()){for(i in 0..12)drawLine(c.outlineVariant.copy(alpha=.35f),androidx.compose.ui.geometry.Offset(size.width*i/12,0f),androidx.compose.ui.geometry.Offset(size.width*i/12,size.height));for(i in 0..6)drawLine(c.outlineVariant.copy(alpha=.35f),androidx.compose.ui.geometry.Offset(0f,size.height*i/6),androidx.compose.ui.geometry.Offset(size.width,size.height*i/6))}
                val latest by rememberUpdatedState(draft)
                val change by rememberUpdatedState<(CanvasLayout)->Unit>({draft=it})
                draft.widgets.forEach{(kind,r)->Box(Modifier.offset(w*r.x,h*r.y).size(w*r.width,h*r.height).clip(RoundedCornerShape(12.dp)).background(c.primaryContainer).border(if(selected==kind)2.dp else 1.dp,c.primary,RoundedCornerShape(12.dp)).clickable{selected=kind}.pointerInput(kind,w,h){detectDragGestures(onDragStart={selected=kind}){event,amount->event.consume();val start=latest.widgets.getValue(kind);change(latest.changed(kind,start.copy(x=start.x+amount.x/size.width*r.width,y=start.y+amount.y/size.height*r.height)))}}.testTag("canvas-widget-${kind.name}"),contentAlignment=Alignment.Center){Text(kind.label,style=MaterialTheme.typography.labelMedium,maxLines=2)}}
            }}
            val editor:@Composable (Modifier)->Unit={m->Column(m.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text("Luma Canvas",style=MaterialTheme.typography.headlineMedium);Text("Map widgets · edit while parked",style=MaterialTheme.typography.bodySmall)
                CanvasWidget.entries.forEach{w->FilterChip(selected==w,{selected=w},{Text(w.label)})}
                val r=draft.widgets.getValue(selected)
                Text("Width ${(r.width*100).roundToInt()}%")
                Slider(r.width,{draft=draft.changed(selected,r.copy(width=it))},valueRange=.18f.. .8f,modifier=Modifier.testTag("canvas-width"))
                Text("Height ${(r.height*100).roundToInt()}%")
                Slider(r.height,{draft=draft.changed(selected,r.copy(height=it))},valueRange=.18f.. .55f,modifier=Modifier.testTag("canvas-height"))
                Text("Widgets cannot overlap or leave the safe area.",style=MaterialTheme.typography.bodySmall)
                Text("The live map may adapt widget sizes on smaller displays.",style=MaterialTheme.typography.bodySmall)
            }}
            if(wide)Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(16.dp)){preview(Modifier.weight(1.4f).fillMaxHeight());editor(Modifier.weight(1f).fillMaxHeight())}
            else Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(8.dp)){preview(Modifier.fillMaxWidth().weight(.8f));editor(Modifier.fillMaxWidth().weight(1.2f))}
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
            TextButton(onClick={draft=CanvasLayout.default(preset)},modifier=Modifier.heightIn(min=48.dp)){Text("Reset")}
            TextButton(onClick=onCancel,modifier=Modifier.heightIn(min=48.dp)){Text("Cancel")}
            Button(onClick={onChange(draft);onSave()},modifier=Modifier.heightIn(min=48.dp)){Text("Save layout")}
        }
        }
    }
}
