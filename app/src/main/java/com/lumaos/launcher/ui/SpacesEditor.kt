package com.lumaos.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.lumaos.launcher.core.*
import com.lumaos.launcher.ui.design.LocalGlassField
import com.lumaos.launcher.ui.design.LocalOwnedGlassBackdrop
import com.lumaos.launcher.ui.design.LumaAction
import com.lumaos.launcher.ui.design.LumaChoice
import com.lumaos.launcher.ui.design.LumaSlider
import com.lumaos.launcher.ui.design.LumaSurface
import com.lumaos.launcher.ui.design.LumaToggle
import kotlin.math.roundToInt

/** A parked-only transactional workspace. The preview is geometry, not a map or media session. */
@Composable internal fun SpaceWorkspaceEditor(
    order:List<LumaSpace>,layouts:Map<LumaSpace,SpaceLayoutPreference>,initial:LumaSpace,
    grids:Map<LumaSpace,List<SpaceTileRect>>,profiles:Map<Int,NamedSpaceProfile>,
    paneWidth:Float,paneHeight:Float,fontScale:Float,onDismiss:()->Unit,
    onSave:(SpaceWorkspace,Map<Int,NamedSpaceProfile>)->Unit
){
    var draft by remember(order){mutableStateOf(order)}
    var draftLayouts by remember(layouts){mutableStateOf(layouts)}
    var draftGrids by remember(grids){mutableStateOf(grids)}
    var draftProfiles by remember(profiles){mutableStateOf(profiles)}
    var tab by remember{mutableStateOf("Order")}
    var selection by remember{mutableStateOf(initial)}
    var chosen by remember{mutableStateOf(initial.takeIf{it in order}?:LumaSpace.NAVIGATION)}
    fun snapshot()=SpaceWorkspace(draft,restoreSpaceLayouts(encodeSpaceLayouts(draftLayouts)),draftGrids,
        selectedSpace(draft,selection.name))
    fun loadWorkspace(workspace:SpaceWorkspace){
        draft=workspace.order;draftLayouts=workspace.layouts;draftGrids=workspace.grids
        selection=workspace.selected;chosen=workspace.selected
    }
    LaunchedEffect(draft){if(chosen !in draft)chosen=LumaSpace.NAVIGATION}
    val preference=draftLayouts[chosen]?:SpaceLayoutPreference()
    val split=resolveSpaceSplit(chosen,preference,paneWidth,paneHeight,fontScale,false)
    val changePreference:(SpaceLayoutPreference)->Unit={value->draftLayouts=draftLayouts+(chosen to normalizeSpaceLayout(chosen,value))}
    Dialog(onDismissRequest=onDismiss,properties=DialogProperties(usePlatformDefaultWidth=false)){
        CompositionLocalProvider(LocalGlassField provides null,LocalOwnedGlassBackdrop provides false){
        Box(Modifier.fillMaxSize().padding(8.dp),contentAlignment=Alignment.Center){
            LumaSurface(Modifier.widthIn(max=960.dp).fillMaxWidth().fillMaxHeight(.96f).testTag("space-editor"),useOptics=false,modal=true){
                Column(Modifier.fillMaxSize().padding(horizontal=12.dp,vertical=8.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                    Text("Arrange Spaces",style=MaterialTheme.typography.titleLarge)
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        LumaChoice("Order",tab=="Order",{tab="Order"},Modifier.weight(1f).testTag("space-editor-order"))
                        LumaChoice("Layout",tab=="Layout",{tab="Layout"},Modifier.weight(1f).testTag("space-editor-layout"))
                        LumaChoice("Profiles",tab=="Profiles",{tab="Profiles"},Modifier.weight(1f).testTag("space-editor-profiles"))
                    }
                    val inspector:@Composable (Modifier)->Unit={modifier->
                        when(tab){
                            "Layout"->SpaceLayoutInspector(draft,chosen,preference,{chosen=it},changePreference,modifier)
                            "Profiles"->SpaceProfileInspector(draftProfiles,{loadWorkspace(it)},
                                {slot,name->draftProfiles=draftProfiles+(slot to NamedSpaceProfile(name,snapshot()))},
                                {slot->draftProfiles=draftProfiles-slot},modifier)
                            else->SpaceOrderList(draft,{next->draft=next},{chosen=it},modifier)
                        }
                    }
                    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()){
                        val wide=maxWidth>=560.dp&&maxHeight>=160.dp&&LocalDensity.current.fontScale<=1.3f
                        // Capture constraints before entering the nested ColumnScope (Compose DSL marker).
                        val compactPreviewHeight=if(maxHeight>=300.dp)132.dp else 100.dp
                        if(wide)Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(16.dp)){
                            SpaceLayoutPreview(chosen,preference,split,draftGrids[chosen],paneWidth,paneHeight,Modifier.weight(.95f).fillMaxHeight())
                            inspector(Modifier.weight(1.05f).fillMaxHeight())
                        }else Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(8.dp)){
                            SpaceLayoutPreview(chosen,preference,split,draftGrids[chosen],paneWidth,paneHeight,
                                Modifier.fillMaxWidth().heightIn(max=compactPreviewHeight))
                            inspector(Modifier.weight(1f).fillMaxWidth())
                        }
                    }
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp),verticalAlignment=Alignment.CenterVertically){
                        TextButton(onClick={when(tab){"Layout"->draftLayouts=emptyMap();"Profiles"->loadWorkspace(SpacePreset.MAP_FIRST.workspace());else->draft=defaultSpaceOrder}},modifier=Modifier.weight(1f).heightIn(min=48.dp)){Text("Reset")}
                        TextButton(onClick=onDismiss,modifier=Modifier.weight(1f).heightIn(min=48.dp).testTag("space-cancel")){Text("Cancel")}
                        LumaAction("Save",{onSave(snapshot(),draftProfiles)},Modifier.weight(1f).heightIn(min=48.dp).testTag("space-save"),primary=true)
                    }
                }
            }
        }
        }
    }
}

@Composable private fun SpaceLayoutPreview(space:LumaSpace,preference:SpaceLayoutPreference,split:SpaceSplit?,
    grid:List<SpaceTileRect>?,viewportWidth:Float,viewportHeight:Float,modifier:Modifier){
    val scheme=MaterialTheme.colorScheme
    val style=LocalShellStyle.current
    val shape=when(style){
        ShellStyle.RETRO->CutCornerShape(2.dp)
        ShellStyle.EXPRESSIVE->RoundedCornerShape(topStart=18.dp,topEnd=6.dp,bottomEnd=18.dp,bottomStart=6.dp)
        ShellStyle.GLASS->RoundedCornerShape(20.dp)
    }
    val showGrid=grid!=null&&spaceGridFits(grid,viewportWidth,viewportHeight,LocalDensity.current.fontScale)
    Column(modifier.testTag("space-layout-preview"),verticalArrangement=Arrangement.spacedBy(4.dp)){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
            Text(space.label,Modifier.weight(1f),style=MaterialTheme.typography.titleMedium,maxLines=1,overflow=TextOverflow.Ellipsis)
            Text(if(showGrid)"Custom" else if(split==null)"Full" else "${(split.primaryFraction*100).roundToInt()}/${100-(split.primaryFraction*100).roundToInt()}",
                color=scheme.onSurfaceVariant,style=MaterialTheme.typography.labelMedium,modifier=Modifier.testTag("space-preview-ratio"))
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center){
            // Use the actual measured pager aspect; never render a synthetic route or reading.
            val aspect=if(viewportWidth>0&&viewportHeight>0)(viewportWidth/viewportHeight).coerceIn(.45f,3f)else 1.6f
            val w=minOf(maxWidth,maxHeight*aspect)
            val h=w/aspect
            val tile:@Composable (String,Modifier,Boolean)->Unit={label,m,primary->
                Box(m.clip(shape).background(if(primary)scheme.surfaceContainerHigh else scheme.surfaceContainerLow)
                    .then(if(style==ShellStyle.EXPRESSIVE)Modifier else Modifier.border(1.dp,scheme.outlineVariant,shape)).padding(4.dp),
                    contentAlignment=Alignment.Center){
                    Text(label,style=MaterialTheme.typography.labelMedium,color=scheme.onSurface,textAlign=TextAlign.Center,
                        maxLines=2,overflow=TextOverflow.Ellipsis)
                }
            }
            val preview=Modifier.size(w,h).clip(shape).background(scheme.surfaceContainerLowest).padding(3.dp)
            if(showGrid&&grid!=null){
                BoxWithConstraints(preview){
                    grid.forEach{rect->
                        tile(if(rect.tile==SpaceTile.PRIMARY)space.label else rect.tile.label,
                            Modifier.offset(maxWidth*(rect.x/4f),maxHeight*(rect.y/4f))
                                .size(maxWidth*(rect.w/4f),maxHeight*(rect.h/4f)).padding(2.dp),
                            rect.tile==SpaceTile.PRIMARY)
                    }
                }
            }else when(split?.axis){
                SpaceSplitAxis.HORIZONTAL->Row(preview,horizontalArrangement=Arrangement.spacedBy(4.dp)){
                    if(preference.placement==SpacePlacement.COMPANION_FIRST)
                        tile(preference.companion.label,Modifier.weight(1f-split.primaryFraction).fillMaxHeight(),false)
                    tile(space.label,Modifier.weight(split.primaryFraction).fillMaxHeight(),true)
                    if(preference.placement==SpacePlacement.PRIMARY_FIRST)
                        tile(preference.companion.label,Modifier.weight(1f-split.primaryFraction).fillMaxHeight(),false)
                }
                SpaceSplitAxis.VERTICAL->Column(preview,verticalArrangement=Arrangement.spacedBy(4.dp)){
                    if(preference.placement==SpacePlacement.COMPANION_FIRST)
                        tile(preference.companion.label,Modifier.weight(1f-split.primaryFraction).fillMaxWidth(),false)
                    tile(space.label,Modifier.weight(split.primaryFraction).fillMaxWidth(),true)
                    if(preference.placement==SpacePlacement.PRIMARY_FIRST)
                        tile(preference.companion.label,Modifier.weight(1f-split.primaryFraction).fillMaxWidth(),false)
                }
                null->tile(space.label,preview,true)
            }
        }
        if(grid!=null)Text(if(showGrid)"Custom canvas overrides split." else "Custom canvas saved; this display uses the standard layout.",
            style=MaterialTheme.typography.labelSmall,color=scheme.onSurfaceVariant)
        else if(split==null&&preference.companion!=SpaceCompanion.NONE)
            Text("Companion saved; this display uses one pane.",style=MaterialTheme.typography.labelSmall,color=scheme.onSurfaceVariant)
    }
}


/** Load or store a draft; neither a preset nor a slot modifies persistent state until Save. */
@Composable private fun SpaceProfileInspector(profiles:Map<Int,NamedSpaceProfile>,
    onLoad:(SpaceWorkspace)->Unit,onStore:(Int,String)->Unit,onRemove:(Int)->Unit,modifier:Modifier){
    var name by remember{mutableStateOf("")}
    var pending by remember{mutableStateOf<Int?>(null)}
    LazyColumn(modifier.testTag("space-profile-inspector"),verticalArrangement=Arrangement.spacedBy(4.dp)){
        item{Text("Presets",style=MaterialTheme.typography.titleSmall)}
        item{Text("Store your layout first if you want to keep it. Save applies all draft changes.",
            style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)}
        items(SpacePreset.entries,key={"preset-"+it.name}){preset->
            LumaChoice(preset.label,false,{onLoad(preset.workspace())},Modifier.fillMaxWidth().testTag("space-preset-${preset.name}"))
        }
        item{Text("My cockpits",style=MaterialTheme.typography.titleSmall)}
        item{OutlinedTextField(name,{name=it.take(24)},label={Text("Profile name")},
            singleLine=true,modifier=Modifier.fillMaxWidth().testTag("space-profile-name"))}
        items((1..SPACE_PROFILE_SLOTS).toList(),key={"slot-"+it}){slot->
            val profile=profiles[slot]
            Column(Modifier.fillMaxWidth()){
                Text(profile?.name?:"Empty slot $slot",style=MaterialTheme.typography.titleSmall,
                    maxLines=1,overflow=TextOverflow.Ellipsis)
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                    TextButton(onClick={profile?.let{onLoad(it.workspace);name=it.name}},enabled=profile!=null,
                        modifier=Modifier.weight(1f).heightIn(min=48.dp).testTag("space-profile-load-$slot")){Text("Load")}
                    TextButton(onClick={
                        val label=validSpaceProfileName(name)?:profile?.name?:"My layout $slot"
                        onStore(slot,label);name=""
                    },enabled=name.isBlank()||validSpaceProfileName(name)!=null,
                        modifier=Modifier.weight(1f).heightIn(min=48.dp).testTag("space-profile-store-$slot")){Text(if(profile==null)"Store" else "Replace")}
                    if(profile!=null)TextButton(onClick={pending=slot},
                        modifier=Modifier.weight(1f).heightIn(min=48.dp).testTag("space-profile-remove-$slot")){Text("Remove")}
                }
            }
        }
    }
    pending?.let{slot->AlertDialog(onDismissRequest={pending=null},title={Text("Remove saved cockpit?")},
        text={Text("Your current draft is kept. Save to confirm removal.")},
        confirmButton={TextButton(onClick={onRemove(slot);pending=null}){Text("Remove")}},
        dismissButton={TextButton(onClick={pending=null}){Text("Cancel")}})}
}

@Composable private fun SpaceLayoutInspector(order:List<LumaSpace>,chosen:LumaSpace,preference:SpaceLayoutPreference,
    onChoose:(LumaSpace)->Unit,onPreference:(SpaceLayoutPreference)->Unit,modifier:Modifier){
    LazyColumn(modifier.testTag("space-layout-inspector"),verticalArrangement=Arrangement.spacedBy(4.dp)){
        item{Text("Space",style=MaterialTheme.typography.titleSmall)}
        items(order,key={"space-"+it.name}){space->
            LumaChoice(space.label,chosen==space,{onChoose(space)},Modifier.fillMaxWidth().testTag("space-layout-select-${space.name}"))
        }
        item{Text("Companion",style=MaterialTheme.typography.titleSmall)}
        items(availableSpaceCompanions(chosen),key={"companion-"+it.name}){option->
            LumaChoice(option.label,preference.companion==option,{onPreference(preference.copy(companion=option))},
                Modifier.fillMaxWidth().testTag("space-layout-${option.name}"))
        }
        if(preference.companion!=SpaceCompanion.NONE){
            item{
                Text("Primary width / height: ${requestedSpacePrimaryPercent(preference)}%",style=MaterialTheme.typography.titleSmall)
                // Direct manipulation: preview follows the draft, without moving a real map.
                LumaSlider(requestedSpacePrimaryPercent(preference).toFloat(),
                    {onPreference(preference.copy(primaryPercent=it.roundToInt().coerceIn(50,75)))},
                    50f..75f,"Primary pane size",Modifier.fillMaxWidth().testTag("space-layout-size"))
            }
            item{
                Text("Pane placement",style=MaterialTheme.typography.titleSmall)
                LumaChoice("Companion first",preference.placement==SpacePlacement.COMPANION_FIRST,
                    {onPreference(preference.copy(placement=if(preference.placement==SpacePlacement.COMPANION_FIRST)
                        SpacePlacement.PRIMARY_FIRST else SpacePlacement.COMPANION_FIRST))},
                    Modifier.fillMaxWidth().testTag("space-layout-companion-first"))
            }
            items(SpaceBalance.entries,key={"balance-"+it.name}){balance->
                LumaChoice(balance.label,preference.primaryPercent==null&&preference.balance==balance,
                    {onPreference(preference.copy(balance=balance,primaryPercent=null))},Modifier.fillMaxWidth())
            }
        }
    }
}

/** Dedicated drag handle; preserve the source slot while painting a drag ghost.
 * Only six fixed entries: keep all row identities composed in a scrolling column. */
@Composable private fun SpaceOrderList(order:List<LumaSpace>,onChange:(List<LumaSpace>)->Unit,onChoose:(LumaSpace)->Unit,modifier:Modifier){
    val scrollState=rememberScrollState()
    val rowCoordinates=remember{mutableMapOf<LumaSpace,LayoutCoordinates>()}
    val viewportCoordinates=remember{arrayOfNulls<LayoutCoordinates>(1)}
    val revealers=remember{LumaSpace.entries.associateWith{BringIntoViewRequester()}}
    var reveal by remember{mutableStateOf<LumaSpace?>(null)}
    LaunchedEffect(reveal){
        val requested=reveal?:return@LaunchedEffect
        withFrameNanos{}
        revealers.getValue(requested).bringIntoView()
        reveal=null
    }
    val latestOrder by rememberUpdatedState(order)
    val latestChange by rememberUpdatedState(onChange)
    val latestChoose by rememberUpdatedState(onChoose)
    var dragging by remember{mutableStateOf<LumaSpace?>(null)}
    var target by remember{mutableStateOf<LumaSpace?>(null)}
    var origin by remember{mutableFloatStateOf(0f)}
    var dragOffset by remember{mutableFloatStateOf(0f)}
    var ghostHeight by remember{mutableIntStateOf(0)}
    val density=LocalDensity.current
    val c=MaterialTheme.colorScheme
    fun rowBounds(space:LumaSpace):Pair<Float,Int>?{
        val viewport=viewportCoordinates[0]?.takeIf{it.isAttached}?:return null
        val row=rowCoordinates[space]?.takeIf{it.isAttached}?:return null
        val top=row.positionInRoot().y-viewport.positionInRoot().y
        val height=row.size.height
        return if(height>0&&top<viewport.size.height&&top+height>0)top to height else null
    }
    fun centers():Map<LumaSpace,Float> = latestOrder.mapNotNull{space->
        rowBounds(space)?.let{(top,height)->space to (top+height*.5f)}
    }.toMap()
    fun clearDrag(){dragging=null;target=null;dragOffset=0f;ghostHeight=0}
    fun applyReorder(next:List<LumaSpace>,space:LumaSpace,ensureVisible:Boolean=false){
        if(next==latestOrder)return
        latestChange(next)
        // A drag ends in an existing visible slot; the ordinary scroll offset stays
        // stable. Accessible arrows may move to a slot outside the viewport.
        if(ensureVisible)reveal=space
    }
    val shown=order+LumaSpace.entries.filterNot{it in order}
    // Keep the gesture target at its original layout coordinates. Only the non-interactive
    // ghost is translated, so successive pointer deltas are measured in one coordinate space.
    BoxWithConstraints(modifier.clipToBounds().onGloballyPositioned{viewportCoordinates[0]=it}){
    // Measure the inspector once; rows no longer own a subcomposition that might
    // be invalidated by drag-state changes on older Compose/Android render paths.
    val wideRow=maxWidth>=330.dp
    Column(Modifier.fillMaxSize().testTag("space-order-list").verticalScroll(scrollState),
        verticalArrangement=Arrangement.spacedBy(4.dp)){
        shown.forEach{space->key(space){
            val enabled=space in order
            val index=order.indexOf(space)
            val isDragged=dragging==space
            val highlighted=target==space&&!isDragged
            val controls:@Composable RowScope.()->Unit={
                if(enabled){
                    Box(Modifier.size(48.dp).testTag("space-order-drag-${space.name}")
                        .semantics{
                            contentDescription="Drag ${space.label} to reorder"
                            stateDescription=when{
                                isDragged->"Dragging; Position ${index+1} of ${order.size}"
                                highlighted->"Drop target; Position ${index+1} of ${order.size}"
                                else->"Position ${index+1} of ${order.size}"
                            }
                        }
                        .pointerInput(space){
                            awaitEachGesture{
                                // The dedicated handle claims the initial pass before the
                                // scroll column sees motion in Main. No slop handover or pointer
                                // replacement: a second pointer or cancellation aborts safely.
                                val down=awaitFirstDown(requireUnconsumed=true,pass=PointerEventPass.Initial)
                                if(dragging!=null||space !in latestOrder)return@awaitEachGesture
                                val (top,height)=rowBounds(space)?:return@awaitEachGesture
                                down.consume()
                                origin=top+height*.5f
                                ghostHeight=height;dragOffset=0f;dragging=space;target=space
                                // Do not change the outside preview while the pointer is down.
                                try{
                                    var completed=false
                                    while(true){
                                        val event=awaitPointerEvent(PointerEventPass.Initial)
                                        val change=event.changes.firstOrNull{it.id==down.id}?:break
                                        if(change.isConsumed||event.changes.any{it.id!=down.id&&it.pressed})break
                                        val visible=centers()
                                        if(visible.isNotEmpty()){
                                            // Absolute displacement from the stationary source,
                                            // including the final up event. No cumulative slop loss.
                                            dragOffset=(change.position.y-down.position.y).coerceIn(
                                                visible.values.minOrNull()!!-origin,visible.values.maxOrNull()!!-origin)
                                            target=spaceDropTarget(latestOrder,visible,origin+dragOffset,space)
                                        }
                                        change.consume()
                                        if(!change.pressed){completed=true;break}
                                    }
                                    // A consumed/cancelled stream must not edit the draft.
                                    val drop=target
                                    if(completed&&drop!=null&&drop!=space&&dragging==space){
                                        applyReorder(moveSpaceTo(latestOrder,space,drop),space)
                                    }
                                    if(completed)latestChoose(space)
                                }finally{clearDrag()}
                            }
                        },contentAlignment=Alignment.Center){
                        Text("≡",style=MaterialTheme.typography.headlineSmall,color=if(isDragged)c.primary else c.onSurfaceVariant)
                    }
                    IconButton(onClick={applyReorder(moveSpace(latestOrder,space,-1),space,true);onChoose(space)},enabled=index>0,
                        modifier=Modifier.size(48.dp).semantics{contentDescription="Move ${space.label} earlier"}){Text("↑")}
                    IconButton(onClick={applyReorder(moveSpace(latestOrder,space,1),space,true);onChoose(space)},enabled=index<order.lastIndex,
                        modifier=Modifier.size(48.dp).semantics{contentDescription="Move ${space.label} later"}){Text("↓")}
                }
            }
            Box(Modifier.fillMaxWidth().bringIntoViewRequester(revealers.getValue(space))
                .onGloballyPositioned{rowCoordinates[space]=it}
                .background(if(isDragged)c.surfaceContainerLow else Color.Transparent)
                .then(if(highlighted)Modifier.border(1.dp,c.primary)else Modifier)
                .testTag("space-order-row-${space.name}")){
                if(wideRow){
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                        LumaToggle(space.label,enabled,{onChange(setSpaceEnabled(order,space,it))},Modifier.weight(1f),enabled=space!=LumaSpace.NAVIGATION)
                        controls()
                    }
                }else Column(Modifier.fillMaxWidth()){
                    LumaToggle(space.label,enabled,{onChange(setSpaceEnabled(order,space,it))},Modifier.fillMaxWidth(),enabled=space!=LumaSpace.NAVIGATION)
                    if(enabled)Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.End,verticalAlignment=Alignment.CenterVertically,content=controls)
                }
            }
        }}
    }
    // Non-interactive paint-only ghost; the actual row keeps its measured slot and hit targets.
    val moving=dragging
    if(moving!=null&&ghostHeight>0){
        val ghostY=(origin+dragOffset-ghostHeight*.5f).roundToInt()
        Row(Modifier.fillMaxWidth().offset{IntOffset(0,ghostY)}
            .height(with(density){ghostHeight.toDp()})
            .background(c.surfaceContainerHigh).border(1.dp,c.primary)
            .clearAndSetSemantics{}.padding(horizontal=12.dp),
            verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
            Text(moving.label,style=MaterialTheme.typography.titleMedium,maxLines=1,overflow=TextOverflow.Ellipsis)
            Text("≡",style=MaterialTheme.typography.headlineSmall,color=c.primary)
        }
    }
    }
}
