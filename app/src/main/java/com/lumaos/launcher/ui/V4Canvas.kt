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
import androidx.compose.ui.unit.dp
import com.lumaos.launcher.LumaViewModel
import com.lumaos.launcher.core.*
import kotlin.math.roundToInt

fun loadCanvas(prefs:SharedPreferences,portrait:Boolean):CanvasLayout{
    val defaults=CanvasLayout.default()
    val widgets=CanvasWidget.entries.associateWith{w->
        val k="canvas_${portrait}_${w.name}_";val d=defaults.widgets.getValue(w)
        CanvasRect(prefs.getFloat(k+"x",d.x),prefs.getFloat(k+"y",d.y),prefs.getFloat(k+"w",d.width),prefs.getFloat(k+"h",d.height)).sanitized(w)
    }
    return if(widgets.any{(w,r)->widgets.any{(other,q)->w!=other&&r.intersects(q)}})defaults else CanvasLayout(widgets)
}
fun saveCanvas(prefs:SharedPreferences,portrait:Boolean,layout:CanvasLayout){prefs.edit().apply{layout.widgets.forEach{(w,r)->val k="canvas_${portrait}_${w.name}_";putFloat(k+"x",r.x);putFloat(k+"y",r.y);putFloat(k+"w",r.width);putFloat(k+"h",r.height)}}.apply()}
@Composable fun V4MapOverlay(native:LumaViewModel.NativeState,guidance:Guidance?,speed:Float?,onSearch:()->Unit,onStop:()->Unit,onSaved:()->Unit,layout:CanvasLayout,controlsVisible:Boolean,modifier:Modifier=Modifier,externalActive:Boolean=false){
    BoxWithConstraints(modifier.fillMaxSize()){
        val active=native.route!=null||native.busy||native.error!=null||guidance!=null||externalActive
        val c=MaterialTheme.colorScheme
        val canvasW=maxWidth;val canvasH=maxHeight
        val compact=canvasW<500.dp||canvasH<260.dp
        if(active){
            val turn=layout.widgets.getValue(CanvasWidget.TURN)
            val journey=layout.widgets.getValue(CanvasWidget.JOURNEY)
            val gauge=layout.widgets.getValue(CanvasWidget.SPEED)
            if(compact){
                V4Turn(native,guidance,onSearch,onStop,Modifier.align(Alignment.TopStart).padding(start=8.dp,top=8.dp,end=64.dp).fillMaxWidth(),externalActive)
                if(native.route!=null)V4Journey(native,Modifier.align(Alignment.BottomStart).padding(start=8.dp,end=if(canvasW>=340.dp)104.dp else 8.dp,bottom=8.dp).fillMaxWidth())
                if(canvasW>=340.dp)V4Glass(Modifier.align(Alignment.BottomEnd).padding(end=8.dp,bottom=8.dp).width(88.dp)){Column(Modifier.padding(8.dp).fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally){Text(speed?.roundToInt()?.toString()?:"—",style=MaterialTheme.typography.headlineMedium,color=c.primary);Text("km/h",style=MaterialTheme.typography.labelSmall)}}
            }else{
                V4Turn(native,guidance,onSearch,onStop,Modifier.offset(canvasW*turn.x,canvasH*turn.y).width(canvasW*turn.width).heightIn(min=64.dp,max=maxOf(64.dp,canvasH*turn.height)),externalActive)
                if(native.route!=null)V4Journey(native,Modifier.offset(canvasW*journey.x,canvasH*journey.y).width(canvasW*journey.width).heightIn(min=56.dp,max=maxOf(56.dp,canvasH*journey.height)))
                V4Glass(Modifier.offset(canvasW*gauge.x,canvasH*gauge.y).width(canvasW*gauge.width).heightIn(min=56.dp,max=maxOf(56.dp,canvasH*gauge.height))){Column(Modifier.fillMaxWidth().padding(8.dp),horizontalAlignment=Alignment.CenterHorizontally){Text(speed?.roundToInt()?.toString()?:"—",style=MaterialTheme.typography.displaySmall,color=c.primary,maxLines=1);Text("km/h",style=MaterialTheme.typography.labelSmall)}}
            }
        }else if(controlsVisible){Column(Modifier.align(Alignment.TopCenter).padding(start=16.dp,end=64.dp,top=12.dp).widthIn(max=420.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Button(onClick=onSearch,modifier=Modifier.fillMaxWidth().heightIn(min=56.dp).testTag("v4-find-destination")){Text("Find destination")}
            FilledTonalButton(onClick=onSaved,modifier=Modifier.heightIn(min=48.dp)){Text("Saved places")}
        }}
    }
}
@Composable fun V4CanvasEditor(layout:CanvasLayout,onChange:(CanvasLayout)->Unit,onSave:()->Unit,modifier:Modifier=Modifier){
    var selected by remember{mutableStateOf(CanvasWidget.TURN)}
    val c=MaterialTheme.colorScheme
    V4Backdrop(modifier.fillMaxSize().testTag("v4-canvas")){
        BoxWithConstraints(Modifier.fillMaxSize().padding(16.dp)){
            val wide=maxWidth>=480.dp&&maxWidth>maxHeight
            val preview:@Composable (Modifier)->Unit={m->BoxWithConstraints(m.clip(RoundedCornerShape(24.dp)).background(c.surfaceContainerLow).border(1.dp,c.outlineVariant,RoundedCornerShape(24.dp))){
                val w=maxWidth;val h=maxHeight
                Canvas(Modifier.fillMaxSize()){for(i in 0..12)drawLine(c.outlineVariant.copy(alpha=.35f),androidx.compose.ui.geometry.Offset(size.width*i/12,0f),androidx.compose.ui.geometry.Offset(size.width*i/12,size.height));for(i in 0..6)drawLine(c.outlineVariant.copy(alpha=.35f),androidx.compose.ui.geometry.Offset(0f,size.height*i/6),androidx.compose.ui.geometry.Offset(size.width,size.height*i/6))}
                val latest by rememberUpdatedState(layout)
                val change by rememberUpdatedState(onChange)
                layout.widgets.forEach{(kind,r)->Box(Modifier.offset(w*r.x,h*r.y).size(w*r.width,h*r.height).clip(RoundedCornerShape(12.dp)).background(c.primaryContainer).border(if(selected==kind)2.dp else 1.dp,c.primary,RoundedCornerShape(12.dp)).clickable{selected=kind}.pointerInput(kind,w,h){detectDragGestures(onDragStart={selected=kind}){event,amount->event.consume();val start=latest.widgets.getValue(kind);change(latest.changed(kind,start.copy(x=start.x+amount.x/size.width*r.width,y=start.y+amount.y/size.height*r.height)))}}.testTag("canvas-widget-${kind.name}"),contentAlignment=Alignment.Center){Text(kind.label,style=MaterialTheme.typography.labelMedium,maxLines=2)}}
            }}
            val editor:@Composable (Modifier)->Unit={m->Column(m.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text("Luma Canvas",style=MaterialTheme.typography.headlineMedium);Text("Map widgets · edit while parked",style=MaterialTheme.typography.bodySmall)
                CanvasWidget.entries.forEach{w->FilterChip(selected==w,{selected=w},{Text(w.label)})}
                val r=layout.widgets.getValue(selected)
                Text("Width ${(r.width*100).roundToInt()}%")
                Slider(r.width,{onChange(layout.changed(selected,r.copy(width=it)))},valueRange=.18f.. .8f,modifier=Modifier.testTag("canvas-width"))
                Text("Height ${(r.height*100).roundToInt()}%")
                Slider(r.height,{onChange(layout.changed(selected,r.copy(height=it)))},valueRange=.18f.. .55f,modifier=Modifier.testTag("canvas-height"))
                Text("Widgets cannot overlap or leave the safe area.",style=MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){OutlinedButton(onClick={onChange(CanvasLayout.default())}){Text("Reset")};Button(onClick=onSave){Text("Save layout")}}
            }}
            if(wide)Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(16.dp)){preview(Modifier.weight(1.4f).fillMaxHeight());editor(Modifier.weight(1f).fillMaxHeight())}
            else Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(12.dp)){preview(Modifier.fillMaxWidth().weight(.8f));editor(Modifier.fillMaxWidth().weight(1.2f))}
        }
    }
}
