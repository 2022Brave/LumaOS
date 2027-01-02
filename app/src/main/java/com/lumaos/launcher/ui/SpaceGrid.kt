package com.lumaos.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.lumaos.launcher.core.*
import kotlin.math.roundToInt

@Composable internal fun SpaceGridCanvas(rects:List<SpaceTileRect>,primary:@Composable ()->Unit,
    companion:@Composable (SpaceCompanion)->Unit,fallback:@Composable ()->Unit){
    BoxWithConstraints(Modifier.fillMaxSize().testTag("space-grid-canvas")){
        if(!spaceGridFits(rects,maxWidth.value,maxHeight.value,LocalDensity.current.fontScale)){fallback();return@BoxWithConstraints}
        val cw=maxWidth/4;val ch=maxHeight/4
        rects.forEach{rect->key(rect.tile){
            Box(Modifier.offset(cw*rect.x,ch*rect.y).size(cw*rect.w,ch*rect.h).padding(4.dp).clipToBounds()){
                if(rect.tile==SpaceTile.PRIMARY)primary() else companion(SpaceCompanion.valueOf(rect.tile.name))
            }
        }}
    }
}

/** The editor uses a stationary drag handle and a snapped ghost, committing only on drop.
 * Move may swap a compatible slot; size stays independent. No live media actions or map gestures are invoked in the parked editor. */
@Composable internal fun SpaceGridEditor(space:LumaSpace,initial:List<SpaceTileRect>,onDismiss:()->Unit,
    onSave:(List<SpaceTileRect>)->Unit,onReset:()->Unit,viewportWidthDp:Float=0f,viewportHeightDp:Float=0f,viewportFontScale:Float=1f){
    var draft by remember(space){mutableStateOf(initial)}
    var selected by remember(space){mutableStateOf(initial.first().tile)}
    var ghost by remember{mutableStateOf<SpaceTileRect?>(null)}
    var ghostRaw by remember{mutableStateOf<Offset?>(null)}
    var resizing by remember{mutableStateOf(false)}
    val latestDraft by rememberUpdatedState(draft)
    val scheme=MaterialTheme.colorScheme
    fun change(candidate:SpaceTileRect){draft=changeSpaceTile(draft,candidate)}
    val active=draft.firstOrNull{it.tile==selected}
    val viewportKnown=viewportWidthDp>0f&&viewportHeightDp>0f
    val fits=!viewportKnown||spaceGridFits(draft,viewportWidthDp,viewportHeightDp,viewportFontScale)
    Dialog(onDismissRequest=onDismiss,properties=DialogProperties(usePlatformDefaultWidth=false)){
        Surface(Modifier.fillMaxSize().safeDrawingPadding().padding(12.dp)){
            Column(Modifier.fillMaxSize().padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                    Text("${space.label} canvas",Modifier.weight(1f),style=MaterialTheme.typography.headlineSmall)
                    TextButton(onClick=onDismiss,modifier=Modifier.heightIn(min=48.dp)){Text("Cancel")}
                    Button(onClick={onSave(draft)},enabled=validSpaceGrid(draft)&&fits,modifier=Modifier.heightIn(min=48.dp).testTag("space-grid-save")){Text("Save")}
                }
                Text(if(fits)"Drag to move or swap · drag ↘ to resize" else "This layout is too small for the current display. Enlarge or remove widgets.",
                    style=MaterialTheme.typography.bodySmall,color=if(fits)scheme.onSurfaceVariant else scheme.error)
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().background(scheme.surfaceContainerLowest).clipToBounds().testTag("space-grid-preview")){
                    val cw=maxWidth/4;val ch=maxHeight/4
                    val density=LocalDensity.current
                    val pxW=with(density){cw.toPx()};val pxH=with(density){ch.toPx()}
                    repeat(16){i->
                        Box(Modifier.offset(cw*(i%4),ch*(i/4)).size(cw,ch).border(1.dp,scheme.outlineVariant.copy(alpha=.45f)))
                    }
                    draft.forEach{rect->key(rect.tile){
                        val isSelected=selected==rect.tile
                        fun handle(resize:Boolean):Modifier=Modifier.pointerInput(rect,pxW,pxH,resize){
                            var delta=Offset.Zero
                            detectDragGestures(onDragStart={selected=rect.tile;delta=Offset.Zero;ghost=rect;ghostRaw=Offset.Zero;resizing=resize},
                                onDragCancel={ghost=null;ghostRaw=null},
                                onDragEnd={ghost?.let{draft=if(resize)changeSpaceTile(latestDraft,it) else dropSpaceTile(latestDraft,it)};ghost=null;ghostRaw=null}){change,amount->
                                change.consume();delta+=amount
                                if(pxW<=0f||pxH<=0f)return@detectDragGestures
                                ghostRaw=Offset(delta.x/pxW,delta.y/pxH)
                                val dx=(delta.x/pxW).roundToInt();val dy=(delta.y/pxH).roundToInt()
                                ghost=if(resize)rect.copy(w=(rect.w+dx).coerceIn(2,4-rect.x),h=(rect.h+dy).coerceIn(2,4-rect.y))
                                    else rect.copy(x=(rect.x+dx).coerceIn(0,4-rect.w),y=(rect.y+dy).coerceIn(0,4-rect.h))
                            }
                        }
                        Surface(Modifier.offset(cw*rect.x,ch*rect.y).size(cw*rect.w,ch*rect.h).padding(3.dp)
                            .border(if(isSelected)2.dp else 1.dp,if(isSelected)scheme.primary else scheme.outlineVariant)
                            .clickable{selected=rect.tile}.testTag("grid-tile-${rect.tile.name}"),color=scheme.surfaceContainer){
                            Box(Modifier.fillMaxSize()){
                                Text(rect.tile.label,Modifier.align(Alignment.Center).padding(8.dp),style=MaterialTheme.typography.titleMedium,maxLines=2)
                                Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().height(48.dp).then(handle(false))
                                    .semantics{contentDescription="Move ${rect.tile.label}"},contentAlignment=Alignment.Center){Text("━")}
                                Box(Modifier.align(Alignment.BottomEnd).size(48.dp).then(handle(true))
                                    .semantics{contentDescription="Resize ${rect.tile.label}"},contentAlignment=Alignment.Center){Text("↘",style=MaterialTheme.typography.titleLarge)}
                            }
                        }
                    }}
                    ghost?.let{r->
                        val valid=(if(resizing)changeSpaceTile(draft,r) else dropSpaceTile(draft,r))!=draft||r in draft
                        val color=if(valid)scheme.primary else scheme.error
                        // The paint-only ghost follows the raw pointer; the outline shows the
                        // exact snapped candidate. Hit targets and the persisted draft stay put.
                        Box(Modifier.offset(cw*r.x,ch*r.y).size(cw*r.w,ch*r.h).padding(3.dp).border(2.dp,color))
                        val base=draft.firstOrNull{it.tile==r.tile}
                        val raw=ghostRaw
                        if(base!=null&&raw!=null){
                            val x=if(resizing)base.x.toFloat() else (base.x+raw.x).coerceIn(0f,4f-base.w)
                            val y=if(resizing)base.y.toFloat() else (base.y+raw.y).coerceIn(0f,4f-base.h)
                            val w=if(resizing)(base.w+raw.x).coerceIn(2f,4f-base.x) else base.w.toFloat()
                            val h=if(resizing)(base.h+raw.y).coerceIn(2f,4f-base.y) else base.h.toFloat()
                            Box(Modifier.offset(cw*x,ch*y).size(cw*w,ch*h).padding(3.dp)
                                .background(color.copy(alpha=.14f)).border(1.dp,color.copy(alpha=.7f)))
                        }
                    }
                }
                // Accessible alternatives: no precision gesture is required.
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),verticalAlignment=Alignment.CenterVertically){
                    active?.let{r->
                        listOf("←" to r.copy(x=r.x-1),"→" to r.copy(x=r.x+1),"↑" to r.copy(y=r.y-1),"↓" to r.copy(y=r.y+1),
                            "W−" to r.copy(w=r.w-1),"W+" to r.copy(w=r.w+1),"H−" to r.copy(h=r.h-1),"H+" to r.copy(h=r.h+1)).forEach{(label,proposal)->
                            TextButton(onClick={change(proposal)},enabled=changeSpaceTile(draft,proposal)!=draft,
                                modifier=Modifier.sizeIn(minWidth=48.dp,minHeight=48.dp)){Text(label)}
                        }
                        draft.filter{it.tile!=selected}.forEach{other->
                            val swapped=swapSpaceTiles(draft,selected,other.tile)
                            TextButton(onClick={draft=swapped},enabled=swapped!=draft,modifier=Modifier.heightIn(min=48.dp)){
                                Text("Swap with ${other.tile.label}")
                            }
                        }
                        TextButton(onClick={draft=draft.filterNot{it.tile==selected};selected=draft.first().tile},enabled=draft.size>1){Text("Remove")}
                    }
                    TextButton(onClick=onReset){Text("Use default Space")}
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),verticalAlignment=Alignment.CenterVertically){
                    Text("Add",Modifier.padding(end=8.dp),style=MaterialTheme.typography.labelLarge)
                    SpaceTile.entries.filter{kind->draft.none{it.tile==kind}}.forEach{kind->
                        val next=addSpaceTile(draft,kind)
                        TextButton(onClick={draft=next;selected=kind},enabled=next!=draft,
                            modifier=Modifier.heightIn(min=48.dp)){Text(kind.label)}
                    }
                }
            }
        }
    }
}
