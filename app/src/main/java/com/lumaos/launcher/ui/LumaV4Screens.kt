package com.lumaos.launcher.ui

import android.media.session.PlaybackState
import android.os.SystemClock
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumaos.launcher.*
import com.lumaos.launcher.core.*
import com.lumaos.launcher.ui.design.*
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect

/** LumaOS 4: eight-point spacing, four semantic type levels, optical depth without costly blur. */
val LocalLumaV4 = staticCompositionLocalOf { false }
val LocalV4Opacity = staticCompositionLocalOf { .78f }
val LocalV4Glow = staticCompositionLocalOf { .55f }
val LocalV4DecorativeMotion = staticCompositionLocalOf { false }

/** A bounded native ambient field, sampled from real artwork; no looping shader or grain bitmap. */
@Composable private fun V4MusicAtmosphere(accent:Color,style:ShellStyle,modifier:Modifier=Modifier){
    val dark=LocalLumaDark.current
    val animated=LocalV4DecorativeMotion.current&&LocalMotionBudget.current.level>=2
    val tone=if(animated)animateColorAsState(accent,tween(260,easing=CubicBezierEasing(.22f,1f,.36f,1f)),label="Artwork ambient color")
        else rememberUpdatedState(accent)
    val glow=LocalV4Glow.current.coerceIn(0f,1f)
    val strength=(if(style==ShellStyle.GLASS) .23f else .29f)*(if(dark)1f else .42f)*glow
    if(strength>0f)Box(modifier.drawWithCache{
        val w=size.width.coerceAtLeast(1f);val h=size.height.coerceAtLeast(1f)
        val tint=tone.value
        val upper=Brush.radialGradient(listOf(tint.copy(alpha=strength),Color.Transparent),Offset(w*.18f,h*.16f),maxOf(w*.76f,h*.70f))
        val lower=Brush.radialGradient(listOf(tint.copy(alpha=strength*.46f),Color.Transparent),Offset(w*.87f,h*.82f),maxOf(w*.57f,h*.52f))
        onDrawBehind{drawRect(upper);if(style==ShellStyle.GLASS)drawRect(lower)}
    })
}

@Composable fun V4Backdrop(modifier:Modifier=Modifier,content:@Composable BoxScope.()->Unit){
    val tokens=lumaTokens()
    val c=tokens.colors.scheme
    val glow=LocalV4Glow.current.coerceIn(0f,1f)
    val optical=tokens.dark&&tokens.style==ShellStyle.GLASS&&glassQualityEnabled()&&glow>0f
    var viewport by remember{mutableStateOf(IntSize.Zero)}
    var origin by remember{mutableStateOf(Offset.Zero)}
    val field=if(optical&&viewport.width>0&&viewport.height>0)GlassField(origin,viewport,c.background,c.primary,glow)else null
    Box(modifier.background(c.background).then(if(optical)Modifier.onGloballyPositioned{viewport=it.size;origin=it.positionInRoot()}else Modifier)){
        if(tokens.dark&&tokens.materials.ambientStrength>0f&&glow>0f)
            Box(Modifier.matchParentSize().background(Brush.radialGradient(listOf(c.primary.copy(alpha=tokens.materials.ambientStrength*glow),Color.Transparent))).glassFieldOptics(field,false))
        CompositionLocalProvider(LocalGlassField provides field,LocalOwnedGlassBackdrop provides true){content()}
    }
}
@Composable fun V4PageCanvas(modifier:Modifier,decorated:Boolean,content:@Composable BoxScope.()->Unit){
    if(decorated)V4Backdrop(modifier,content)else Box(modifier,content=content)
}
@Composable fun V4Glass(modifier:Modifier=Modifier,content:@Composable BoxScope.()->Unit)=LumaSurface(modifier,content=content)
@Composable fun V4Header(title:String,onHome:(()->Unit)?=null,onSettings:(()->Unit)?=null,phone:Boolean=false){
    val c=MaterialTheme.colorScheme
    val time by produceState(initialValue=clockText()){while(true){value=clockText();delay(15000)}}
    val showText=title!="LumaOS"||androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp>=360
    Row(Modifier.fillMaxWidth().heightIn(min=48.dp).padding(horizontal=if(showText)16.dp else 8.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
        onHome?.let{IconButton(onClick=it,modifier=Modifier.size(48.dp).semantics{contentDescription="Home"}){DockGlyph("Home",false,false)}}
        Box(Modifier.size(20.dp).clip(RoundedCornerShape(topStart=15.dp,topEnd=5.dp,bottomStart=5.dp,bottomEnd=15.dp)).background(Brush.linearGradient(listOf(c.primary,lerp(c.primary,c.onBackground,.5f)))))
        if(showText)Text(title,Modifier.weight(1f),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold,maxLines=1,overflow=TextOverflow.Ellipsis)
        else Spacer(Modifier.weight(1f))
        if(phone && androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp>=400)Text("Linked",color=c.primary,style=MaterialTheme.typography.labelMedium)
        Text(time,style=MaterialTheme.typography.titleMedium,maxLines=1)
        V4Mute()
        onSettings?.let{IconButton(onClick=it,modifier=Modifier.size(48.dp).testTag("home-Settings").semantics{contentDescription="Settings"}){DockGlyph("Settings",false,false)}}
    }
}
private fun clockText()=java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(java.util.Date())
private val homeDestinations=listOf("Map" to "Navigation","Phone" to "Phone","Music" to "Music","Cockpit" to "Drive","Vehicle" to "Vehicle","Apps" to "All apps")
@Composable private fun v4Accent(index:Int):Color{
    val c=MaterialTheme.colorScheme
    if(LocalMonochrome.current||LocalRetro.current)return c.primary
    // Keep Home coherent with the selected OEM palette rather than a fixed rainbow.
    return when(index%6){
        0,3->c.primary
        1->lerp(c.primary,c.onSurface,.16f)
        2->lerp(c.primary,c.surfaceContainerHighest,.24f)
        4->lerp(c.primary,c.onSurface,.28f)
        else->lerp(c.primary,c.secondary,.35f)
    }
}
@Composable internal fun V4Glyph(page:String,modifier:Modifier=Modifier,color:Color=MaterialTheme.colorScheme.primary){
    val retro=LocalRetro.current
    Canvas(modifier){
        val w=size.width;val h=size.height; val s=3.4.dp.toPx()
        fun line(a:Float,b:Float,c:Float,d:Float)=drawLine(color,Offset(a*w,b*h),Offset(c*w,d*h),s,cap=StrokeCap.Round)
        fun path(vararg p:Float){val q=androidx.compose.ui.graphics.Path();q.moveTo(p[0]*w,p[1]*h);for(i in 2 until p.size step 2)q.lineTo(p[i]*w,p[i+1]*h);drawPath(q,color,style=Stroke(s,cap=StrokeCap.Round))}
        when(page){
            "Home"->{path(.08f,.47f,.5f,.1f,.92f,.47f);path(.19f,.42f,.19f,.88f,.40f,.88f,.40f,.64f,.60f,.64f,.60f,.88f,.81f,.88f,.81f,.42f)}
            "Map"->{if(retro)path(.5f,.08f,.86f,.88f,.5f,.68f,.14f,.88f,.5f,.08f)else{
                val p=androidx.compose.ui.graphics.Path().apply{moveTo(w*.5f,h*.06f);lineTo(w*.9f,h*.88f);lineTo(w*.5f,h*.67f);lineTo(w*.1f,h*.88f);close()}
                drawPath(p,Brush.linearGradient(listOf(color,lerp(color,Color.White,.40f)),Offset(0f,h),Offset(w,0f)))
            }}
            "Phone"->path(.22f,.1f,.42f,.1f,.45f,.3f,.33f,.42f,.58f,.67f,.7f,.55f,.9f,.58f,.9f,.78f,.75f,.9f,.51f,.78f,.22f,.49f,.1f,.25f,.22f,.1f)
            "Music"->{line(.4f,.18f,.4f,.78f);line(.4f,.18f,.83f,.1f);line(.83f,.1f,.83f,.68f);drawCircle(color,w*.12f,Offset(w*.28f,h*.78f));drawCircle(color,w*.12f,Offset(w*.71f,h*.68f))}
            "Cockpit"->{drawArc(color,140f,260f,false,Offset(w*.08f,h*.08f),Size(w*.84f,h*.84f),style=Stroke(s,cap=StrokeCap.Round));line(.5f,.55f,.78f,.24f)}
            "Vehicle"->{path(.12f,.65f,.15f,.42f,.25f,.24f,.75f,.24f,.85f,.42f,.88f,.65f,.12f,.65f);line(.15f,.45f,.85f,.45f);line(.22f,.66f,.22f,.82f);line(.78f,.66f,.78f,.82f);drawCircle(color,w*.055f,Offset(w*.25f,h*.56f));drawCircle(color,w*.055f,Offset(w*.75f,h*.56f))}
            else->for(y in 0..1)for(x in 0..1)drawRoundRect(color,Offset(w*(.09f+x*.48f),h*(.09f+y*.48f)),Size(w*.34f,h*.34f),androidx.compose.ui.geometry.CornerRadius(w*.08f),style=if(retro)Stroke(s)else androidx.compose.ui.graphics.drawscope.Fill)
        }
    }
}
/** Real state only: Wi-Fi reports active transport, never an inferred radio toggle. */
data class HomeQuickState(val bluetooth:String="Unknown",val wifi:Boolean?=null,val gps:String="Unknown",val weather:String?=null)

@Composable private fun HomeQuickGlyph(key:String,color:Color,modifier:Modifier=Modifier){
    Canvas(modifier){
        val w=size.width;val h=size.height;val stroke=2.dp.toPx()
        fun line(x1:Float,y1:Float,x2:Float,y2:Float)=drawLine(color,Offset(w*x1,h*y1),Offset(w*x2,h*y2),stroke,cap=StrokeCap.Round)
        fun path(vararg v:Float){
            val p=androidx.compose.ui.graphics.Path().apply{moveTo(v[0]*w,v[1]*h);for(i in 2 until v.size step 2)lineTo(v[i]*w,v[i+1]*h)}
            drawPath(p,color,style=Stroke(stroke,cap=StrokeCap.Round))
        }
        when(key){
            "Bluetooth"->{path(.5f,.08f,.77f,.28f,.23f,.73f);path(.23f,.27f,.77f,.72f,.5f,.92f,.5f,.08f)}
            "Wi-Fi"->{for(i in 0..2){val d=w*(.85f-i*.27f);drawArc(color,225f,90f,false,Offset((w-d)/2,h*.74f-d/2),Size(d,d),style=Stroke(stroke,cap=StrokeCap.Round))};drawCircle(color,w*.055f,Offset(w*.5f,h*.76f))}
            "GPS"->{drawCircle(color,w*.31f,Offset(w*.5f,h*.5f),style=Stroke(stroke));drawCircle(color,w*.08f,Offset(w*.5f,h*.5f));line(.5f,.03f,.5f,.19f);line(.5f,.81f,.5f,.97f);line(.03f,.5f,.19f,.5f);line(.81f,.5f,.97f,.5f)}
            else->{drawCircle(color,w*.21f,Offset(w*.5f,h*.5f),style=Stroke(stroke));for(i in 0..7){val a=i*Math.PI/4;line((.5+.30*kotlin.math.cos(a)).toFloat(),(.5+.30*kotlin.math.sin(a)).toFloat(),(.5+.44*kotlin.math.cos(a)).toFloat(),(.5+.44*kotlin.math.sin(a)).toFloat())}}
        }
    }
}
@Composable private fun HomeQuickAction(name:String,value:String,active:Boolean,onClick:()->Unit,modifier:Modifier=Modifier){
    val c=MaterialTheme.colorScheme
    val shape=if(LocalRetro.current)CutCornerShape(5.dp)else RoundedCornerShape(12.dp)
    val tint=if(active)c.primary else c.onSurfaceVariant
    Surface(onClick=onClick,modifier=modifier.heightIn(min=48.dp).testTag("home-quick-$name").semantics{contentDescription="$name: $value"},shape=shape,
        color=if(active)c.primary.copy(alpha=.12f)else c.surfaceContainerLow,contentColor=c.onSurface){
        BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal=4.dp,vertical=4.dp),contentAlignment=Alignment.Center){
            if(maxWidth>=104.dp)Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)){
                HomeQuickGlyph(name,tint,Modifier.size(22.dp))
                Column(Modifier.weight(1f)){
                    Text(name,style=MaterialTheme.typography.labelMedium,maxLines=1,overflow=TextOverflow.Ellipsis)
                    Text(value,style=MaterialTheme.typography.labelSmall,color=tint,maxLines=1,overflow=TextOverflow.Ellipsis)
                }
            }else{
                val compactName=if(maxWidth<78.dp&&name=="Bluetooth")"BT" else name
                val compactValue=if(maxWidth<86.dp)when(value){
                    "Permission","Permission required"->"Allow"
                    "Connected","A2DP connected"->"Linked"
                    "Not connected"->"Off"
                    "Unavailable"->"N/A"
                    else->value
                } else value
                Column(Modifier.fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally){
                    HomeQuickGlyph(name,tint,Modifier.size(20.dp))
                    Text(compactName,style=MaterialTheme.typography.labelSmall,maxLines=1,overflow=TextOverflow.Ellipsis)
                    Text(compactValue,style=MaterialTheme.typography.labelSmall,color=tint,maxLines=1,overflow=TextOverflow.Ellipsis)
                }
            }
        }
    }
}
@Composable private fun V4HomeHeader(state:HomeQuickState,onQuick:(String)->Unit,onSpaces:()->Unit,onSettings:()->Unit){
    val c=MaterialTheme.colorScheme
    val time by produceState(initialValue=clockText()){while(true){value=clockText();delay(15000)}}
    val weatherStatus=state.weather?.substringBefore(" · ")?.takeIf{it.contains("°")}?:if(state.weather!=null)"Unavailable" else "Off"
    val quick:@Composable RowScope.()->Unit={
        HomeQuickAction("Bluetooth",when(state.bluetooth){"A2DP connected"->"Connected";"Permission required"->"Permission";else->state.bluetooth},state.bluetooth in setOf("A2DP connected","Connected","On"),{onQuick("Bluetooth")},Modifier.weight(1f))
        HomeQuickAction("Wi-Fi",when(state.wifi){true->"Connected";false->"Not connected";null->"Unknown"},state.wifi==true,{onQuick("Wi-Fi")},Modifier.weight(1f))
        HomeQuickAction("GPS",state.gps,state.gps=="Fix",{onQuick("GPS")},Modifier.weight(1f))
        HomeQuickAction("Weather",weatherStatus,state.weather?.contains("°")==true,{onQuick("Weather")},Modifier.weight(1f))
    }
    val brand:@Composable RowScope.()->Unit={
        Box(Modifier.size(17.dp).clip(RoundedCornerShape(topStart=13.dp,topEnd=4.dp,bottomStart=4.dp,bottomEnd=13.dp)).background(c.primary))
        TextButton(onClick=onSpaces,modifier=Modifier.heightIn(min=48.dp).testTag("home-Spaces"),contentPadding=PaddingValues(horizontal=4.dp)){Text("Spaces",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold,maxLines=1)}
    }
    val trailing:@Composable RowScope.()->Unit={
        Text(time,style=MaterialTheme.typography.titleSmall,maxLines=1)
        V4Mute()
        IconButton(onClick=onSettings,modifier=Modifier.size(48.dp).testTag("home-Settings").semantics{contentDescription="Settings"}){DockGlyph("Settings",false,false)}
    }
    BoxWithConstraints(Modifier.fillMaxWidth()){
        if(maxWidth>=620.dp){
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)){
                brand()
                Row(Modifier.weight(1f),horizontalArrangement=Arrangement.spacedBy(4.dp),content=quick)
                trailing()
            }
        }else{
            Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(4.dp)){
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)){
                    brand();Spacer(Modifier.weight(1f));trailing()
                }
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp),content=quick)
            }
        }
    }
}

/** A read-only glance strip; icons represent actual reported connection state, not radio on/off. */
@Composable fun V4DriveStatusBar(state:HomeQuickState,modifier:Modifier=Modifier,overlay:Boolean=false){
    val t=lumaTokens()
    val c=t.colors.scheme
    val locale=java.util.Locale.getDefault()
    val dateFormat=remember(locale){java.text.SimpleDateFormat("EEE, d MMM",locale)}
    val timeFormat=remember(locale){java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT,locale)}
    val dateTime by produceState(initialValue=java.util.Date()){
        while(true){value=java.util.Date();delay(15000)}
    }
    val date=dateFormat.format(dateTime)
    val time=timeFormat.format(dateTime)
    val weatherFull=state.weather?.substringBefore(" · ")?.takeIf{it.contains("°")}?:if(state.weather==null)"Weather off" else "Weather unavailable"
    val weatherLabel=state.weather?.substringBefore(" · ")?.takeIf{it.contains("°")}?:if(state.weather==null)"Off" else "—"
    val gpsEnabled=state.gps in setOf("Fix","Searching","Approximate","Permission")
    val barBg=when(t.materials.kind){
        MaterialKind.VFD->c.background.copy(alpha=if(overlay).91f else 1f)
        MaterialKind.GLASS->c.surface.copy(alpha=.86f)
        MaterialKind.TONAL->c.surfaceContainerHigh.copy(alpha=if(overlay).90f else 1f)
    }
    val barBorder=when(t.materials.kind){
        MaterialKind.VFD->Modifier.drawWithCache{onDrawBehind{drawLine(c.primary.copy(alpha=.55f),Offset(0f,size.height-1.dp.toPx()),Offset(size.width,size.height-1.dp.toPx()),1.dp.toPx())}}
        MaterialKind.GLASS->Modifier.border(1.dp,Brush.horizontalGradient(listOf(c.onSurface.copy(alpha=.28f),c.primary.copy(alpha=.22f),c.onSurface.copy(alpha=.16f))),RoundedCornerShape(14.dp))
        MaterialKind.TONAL->Modifier
    }
    val barPad=if(t.materials.kind==MaterialKind.GLASS)4.dp else 0.dp
    Row(modifier.fillMaxWidth().padding(horizontal=barPad).height(40.dp)
        .clip(if(t.materials.kind==MaterialKind.GLASS)RoundedCornerShape(14.dp)else CutCornerShape(0.dp))
        .background(barBg).then(barBorder).padding(horizontal=12.dp)
         .testTag("drive-status-bar"),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
        Text(time,style=MaterialTheme.typography.titleMedium,fontFamily=if(t.materials.kind==MaterialKind.VFD)LumaMono else LumaSans,fontWeight=FontWeight.Bold,color=if(t.materials.kind==MaterialKind.VFD)c.primary else c.onSurface,maxLines=1)
        Text(date,style=MaterialTheme.typography.labelMedium,color=c.onSurfaceVariant,modifier=Modifier.weight(1f),maxLines=1,overflow=TextOverflow.Ellipsis)
        HomeQuickGlyph("Wi-Fi",if(state.wifi==true)c.primary else c.onSurfaceVariant,Modifier.size(18.dp).semantics{contentDescription=when(state.wifi){true->"Wi-Fi connected";false->"Wi-Fi disconnected";null->"Wi-Fi unknown"}})
        HomeQuickGlyph("Bluetooth",if(state.bluetooth in setOf("A2DP connected","Connected"))c.primary else c.onSurfaceVariant,Modifier.size(18.dp).semantics{contentDescription="Bluetooth: ${state.bluetooth}"})
        HomeQuickGlyph("GPS",if(gpsEnabled&&state.gps=="Fix")c.primary else c.onSurfaceVariant,Modifier.size(18.dp).semantics{contentDescription="GPS: ${state.gps}"})
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp),modifier=Modifier.semantics(mergeDescendants=true){contentDescription=weatherFull}){
            HomeQuickGlyph("Weather",if(state.weather?.contains("°")==true)c.primary else c.onSurfaceVariant,Modifier.size(18.dp))
            Text(weatherLabel,style=MaterialTheme.typography.labelMedium,color=c.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis,modifier=Modifier.widthIn(max=72.dp))
        }
    }
}

/** Only the large transport buttons need individual surfaces. Track data is optional. */
@Composable fun V4DrivePlayer(media:MediaSnapshot,modifier:Modifier=Modifier,onMusic:()->Unit,inlineTrack:Boolean=false){
    BoxWithConstraints(modifier,contentAlignment=Alignment.Center){
        val width=maxWidth
        if(media.packageName==null){
            LumaAction("Open music",onMusic,Modifier.widthIn(max=200.dp),primary=true)
        }else{
            val showTrack=inlineTrack&&width>=440.dp
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp,Alignment.CenterHorizontally)){
                if(showTrack) V4Glass(Modifier.weight(1f).heightIn(min=48.dp).clickable(onClick=onMusic)){
                    Column(Modifier.padding(horizontal=8.dp,vertical=4.dp)){
                        Text(media.title.ifBlank{"Now playing"},style=MaterialTheme.typography.titleMedium,maxLines=1,overflow=TextOverflow.Ellipsis)
                        Text(media.artist.ifBlank{"Connected audio"},style=MaterialTheme.typography.labelSmall,maxLines=1,overflow=TextOverflow.Ellipsis)
                    }
                }
                V4Playback(media,Modifier.width(minOf(244.dp,width)),large=true)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable fun V4Home(media:MediaSnapshot,phoneLinked:Boolean,obdConnected:Boolean,onSelect:(String)->Unit,modifier:Modifier=Modifier,order:List<String> = defaultHomeOrder,tileScale:Float=1f,onEdit:()->Unit={},weather:String?=null,quickState:HomeQuickState=HomeQuickState(weather=weather),onQuick:(String)->Unit={},destinationWaiting:Boolean=false,onSpaces:()->Unit={onSelect("Spaces")}){
    val c=MaterialTheme.colorScheme
    val destinations=remember(order){normalizeHomeOrder(order).map{key->homeDestinations.first{it.first==key}}}
    V4Backdrop(modifier.fillMaxSize().testTag("home-screen")){
        BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.displayCutout).padding(horizontal=8.dp,vertical=8.dp)){
            val style=LocalShellStyle.current
            val wide=maxWidth>=520.dp||maxWidth>=440.dp&&maxWidth>maxHeight*1.2f
            val glassSplit=style==ShellStyle.GLASS&&maxWidth>=720.dp&&maxHeight>=320.dp
            val expressiveHero=style==ShellStyle.EXPRESSIVE&&maxWidth>=680.dp
            val columns=when(style){
                ShellStyle.RETRO->if(wide)3 else 1
                ShellStyle.EXPRESSIVE->if(expressiveHero)4 else if(wide)3 else 2
                ShellStyle.GLASS->if(glassSplit)2 else if(wide)3 else 2
            }
            val rows=when {style==ShellStyle.RETRO&&!wide->6;glassSplit||!wide->3;else->2}
            Column(Modifier.fillMaxSize().testTag("home-layout-${style.name}"),verticalArrangement=Arrangement.spacedBy(8.dp)){
                V4HomeHeader(quickState,onQuick,onSpaces){onSelect("Settings")}
                val grid:@Composable (Modifier)->Unit={m->
                    BoxWithConstraints(m){
                        val rowGap=if(style==ShellStyle.RETRO)2.dp else 8.dp
                        val heights=homeRowHeights(maxHeight.value,rows,rowGap.value,tileScale)
                        val tilesPerRow=if(expressiveHero)3 else columns
                        LazyVerticalGrid(GridCells.Fixed(columns),Modifier.fillMaxSize().testTag("home-grid").then(
                            if(style==ShellStyle.RETRO)Modifier.background(c.surfaceContainerLowest)else Modifier
                        ),horizontalArrangement=Arrangement.spacedBy(if(style==ShellStyle.RETRO)2.dp else 8.dp),verticalArrangement=Arrangement.spacedBy(rowGap)){
                            itemsIndexed(destinations,key={_,v->v.first},span={i,_->GridItemSpan(if(expressiveHero&&(i==0||i==5))2 else 1)}){i,(page,label)->
                                val detail=when(page){"Map"->"Find a destination";"Phone"->if(destinationWaiting)"Destination waiting" else if(phoneLinked)"Connected" else "Link phone";"Music"->media.title.ifBlank{"Phone & local"};"Cockpit"->"Live instruments";"Vehicle"->if(obdConnected)"OBD-II connected" else "Connect OBD-II";else->"Your favourites"}
                                val accent=v4Accent(homeDestinations.indexOfFirst{it.first==page}.coerceAtLeast(0))
                                ThemedHomeTile(style,page,label,detail,accent,i,heights[(i/tilesPerRow).coerceIn(heights.indices)].dp.coerceAtLeast(64.dp),{onSelect(page)},onEdit)
                            }
                        }
                    }
                }
                if(glassSplit){
                    Row(Modifier.weight(1f).fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        grid(Modifier.weight(1.65f).fillMaxHeight())
                        GlassHomeMedia(media,{onSelect("Music")},Modifier.weight(1f).fillMaxHeight())
                    }
                }else{
                    grid(Modifier.weight(1f).fillMaxWidth())
                    if(style==ShellStyle.RETRO)RetroHomeMedia(media,{onSelect("Music")},Modifier.fillMaxWidth(),wide)
                    else V4MiniPlayer(media,Modifier.fillMaxWidth(),onMusic={onSelect("Music")},compact=!wide)
                }
            }
        }
    }
}

/** Home and Drive share real media transport. Metadata yields to the controls on narrow screens. */
@Composable fun V4MiniPlayer(media:MediaSnapshot,modifier:Modifier=Modifier,onMusic:()->Unit,compact:Boolean=false){
    BoxWithConstraints(modifier){
        val width=maxWidth
        val wide=width>=520.dp&&!compact
        val hasSession=media.packageName!=null
        val controlsWidth=if(width>=320.dp)244.dp else minOf(224.dp,(width-8.dp).coerceAtLeast(1.dp))
        val showInfo=!hasSession||width>=310.dp&&!compact
        val showArt=width>=420.dp&&!compact||!hasSession&&width>=260.dp
        V4Glass(Modifier.fillMaxWidth().heightIn(min=if(hasSession)88.dp else 64.dp)){
            Row(Modifier.fillMaxWidth().padding(4.dp),verticalAlignment=Alignment.CenterVertically,
                horizontalArrangement=Arrangement.spacedBy(4.dp,Alignment.CenterHorizontally)){
                if(showArt)Box(Modifier.size(if(wide)56.dp else 40.dp).clip(lumaTokens().shapes.control).background(MaterialTheme.colorScheme.primaryContainer).clickable{onMusic()},contentAlignment=Alignment.Center){
                    media.artwork?.let{Image(it.asImageBitmap(),null,Modifier.fillMaxSize(),contentScale=ContentScale.Crop)}?:V4Glyph("Music",Modifier.size(24.dp))
                }
                if(showInfo)Column(Modifier.weight(1f).clickable{onMusic()}){
                    Text(media.title.ifBlank{"No audio playing"},style=if(wide)MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,maxLines=1,overflow=TextOverflow.Ellipsis)
                    Text(media.artist.ifBlank{if(media.fromPhone)"Phone audio" else media.appName.ifBlank{"Open music"}},color=MaterialTheme.colorScheme.onSurfaceVariant,style=MaterialTheme.typography.bodySmall,maxLines=1,overflow=TextOverflow.Ellipsis)
                }
                if(hasSession)V4Playback(media,modifier=Modifier.width(controlsWidth),large=true)
                else LumaButton(onClick=onMusic,label="Open music",modifier=Modifier.heightIn(min=56.dp),primary=true){Text("Music",Modifier.padding(12.dp),maxLines=1)}
            }
        }
    }
}
@Composable internal fun V4Playback(media:MediaSnapshot,modifier:Modifier=Modifier,large:Boolean=false){
    val context=androidx.compose.ui.platform.LocalContext.current
    val tokens=lumaTokens()
    fun report(ok:Boolean){if(!ok)android.widget.Toast.makeText(context,"Player changed or command unavailable",android.widget.Toast.LENGTH_SHORT).show()}
    val toggle=media.supports(if(media.playing)PlaybackState.ACTION_PAUSE else PlaybackState.ACTION_PLAY)||media.supports(PlaybackState.ACTION_PLAY_PAUSE)
    BoxWithConstraints(modifier){
        val geometry=playbackGeometry(maxWidth.value,large)
        val side=geometry.side.dp
        val primary=geometry.primary.dp
        val gap=geometry.gap.dp
        val glyph=if(side>=70.dp)36.dp else if(side>=56.dp)32.dp else 28.dp
        val shape=tokens.shapes.control
        val leftShape=if(tokens.style==ShellStyle.EXPRESSIVE)RoundedCornerShape(topStart=28.dp,topEnd=12.dp,bottomStart=28.dp,bottomEnd=12.dp)else shape
        val rightShape=if(tokens.style==ShellStyle.EXPRESSIVE)RoundedCornerShape(topStart=12.dp,topEnd=28.dp,bottomStart=12.dp,bottomEnd=28.dp)else shape
        Row(Modifier.fillMaxWidth().testTag("v4-playback-controls"),horizontalArrangement=Arrangement.spacedBy(gap,Alignment.CenterHorizontally),verticalAlignment=Alignment.CenterVertically){
            LumaButton(onClick={report(MediaBridge.previous(media.sessionRevision))},label="Previous track",enabled=media.supports(PlaybackState.ACTION_SKIP_TO_PREVIOUS),shape=leftShape,modifier=Modifier.size(side).testTag("v4-previous")){PlaybackGlyph(-1,false,glyph)}
            LumaButton(onClick={report(MediaBridge.toggle(media.sessionRevision))},label=if(media.playing)"Pause" else "Play",enabled=toggle,primary=true,modifier=Modifier.size(primary).testTag("v4-play-pause")){PlaybackGlyph(0,media.playing,glyph+4.dp)}
            LumaButton(onClick={report(MediaBridge.next(media.sessionRevision))},label="Next track",enabled=media.supports(PlaybackState.ACTION_SKIP_TO_NEXT),shape=rightShape,modifier=Modifier.size(side).testTag("v4-next")){PlaybackGlyph(1,false,glyph)}
        }
    }
}
@Composable fun V4Dock(page:String,onSelect:(String)->Unit,modifier:Modifier=Modifier,destinationWaiting:Boolean=false){
    val all=listOf("Home","Map","Cockpit","Music","Vehicle","Phone","Apps")
    val selected=when(page){"Search","Saved"->"Map";"Canvas","HomeEditor","Settings","Control"->"Home";"VehicleAnalytics","VehicleDiagnostics"->"Vehicle";else->page}
    val c=MaterialTheme.colorScheme
    val style=LocalShellStyle.current
    // Animate only the visual focus, never tab bounds, selected semantics or touch response.
    val animateFocus=interactionMotionAllowed()&&page !in setOf("Map","Cockpit")
    val focusShape=when(style){
        ShellStyle.RETRO->CutCornerShape(4.dp)
        ShellStyle.EXPRESSIVE->RoundedCornerShape(topStart=20.dp,topEnd=12.dp,bottomStart=12.dp,bottomEnd=20.dp)
        ShellStyle.GLASS->RoundedCornerShape(24.dp)
    }
    BoxWithConstraints(modifier.fillMaxWidth(),contentAlignment=Alignment.Center){
        // Narrow displays keep one row with fewer entries; every page remains on Home.
        val pages=if(maxWidth<376.dp)listOf("Home","Map","Music","Vehicle","Apps")else all
        val driving=page=="Cockpit"||page=="Map"
        val dockWidth=if(style==ShellStyle.GLASS&&!driving)Modifier.widthIn(max=840.dp).fillMaxWidth()else Modifier.fillMaxWidth()
        val targetIndex=pages.indexOf(selected)
        // One lens travels under the stationary tabs. Selection is immediate, even
        // when the visual indicator is interrupted, and unavailable tabs get no lens.
        val lensPosition=if(style==ShellStyle.GLASS&&animateFocus&&targetIndex>=0)
            animateFloatAsState(targetIndex.toFloat(),tween(240,easing=LumaContinuityEasing),label="Dock lens")
        else rememberUpdatedState(targetIndex.toFloat())
        V4Glass(dockWidth.padding(horizontal=4.dp,vertical=if(driving)0.dp else 4.dp)){
            Row(Modifier.fillMaxWidth().padding(if(driving)2.dp else 4.dp)
                .then(if(style==ShellStyle.GLASS)Modifier.drawWithCache{
                    val gap=2.dp.toPx()
                    val cell=((size.width-gap*(pages.size-1))/pages.size).coerceAtLeast(1f)
                    val inset=2.dp.toPx()
                    val h=(size.height-2*inset).coerceAtLeast(1f)
                    val lensWidth=(cell-2*inset).coerceAtLeast(1f)
                    val radius=CornerRadius(minOf(h,lensWidth)*.42f)
                    val body=Brush.verticalGradient(listOf(c.onSurface.copy(alpha=.20f),c.primary.copy(alpha=.15f),c.surface.copy(alpha=.40f)))
                    val edge=Brush.verticalGradient(listOf(c.onSurface.copy(alpha=.58f),c.primary.copy(alpha=.13f),c.primary.copy(alpha=.54f)))
                    onDrawBehind{
                        if(targetIndex>=0){
                            val index=lensPosition.value.coerceIn(0f,(pages.size-1).toFloat())
                            val x=if(layoutDirection==androidx.compose.ui.unit.LayoutDirection.Rtl)size.width-cell-(cell+gap)*index else (cell+gap)*index
                            val origin=Offset(x+inset,inset)
                            val extent=Size(lensWidth,h)
                            drawRoundRect(body,origin,extent,radius)
                            drawRoundRect(edge,origin,extent,radius,style=Stroke(1.dp.toPx()))
                        }
                    }
                }else Modifier),horizontalArrangement=Arrangement.spacedBy(2.dp)){
                pages.forEach{p->
                    val active=selected==p
                    val target=if(active)1f else 0f
                    val focus=if(animateFocus&&style!=ShellStyle.GLASS)animateFloatAsState(target,motionSpec<Float>(),label="Dock focus").value else target
                    val tintAlpha=when(style){ShellStyle.RETRO->.08f;ShellStyle.EXPRESSIVE->.90f;ShellStyle.GLASS->.20f}
                    val ink=if(active&&style==ShellStyle.EXPRESSIVE)c.onPrimary else if(active)c.primary else c.onSurfaceVariant
                    Column(Modifier.weight(1f).height(if(driving)48.dp else 52.dp).clip(focusShape)
                        .drawWithCache{
                            val center=size.width*.5f;val half=minOf(size.width*.19f,12.dp.toPx())
                            val markerY=size.height-3.dp.toPx()
                            onDrawBehind{
                                if(focus>0f){
                                    if(style!=ShellStyle.GLASS)drawRect(c.primary.copy(alpha=tintAlpha*focus))
                                    if(style==ShellStyle.RETRO)drawLine(c.primary.copy(alpha=focus),Offset(center-half,markerY),Offset(center+half,markerY),2.dp.toPx())
                                }
                            }
                        }
                        .selectable(active,role=Role.Tab,onClick={onSelect(p)}).semantics{contentDescription=p;if(p=="Phone"&&destinationWaiting)stateDescription="Destination waiting"},horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
                        Box{
                            V4Glyph(p,Modifier.size(if(active&&style==ShellStyle.EXPRESSIVE)26.dp else 22.dp),ink)
                            if(p=="Phone"&&destinationWaiting)Box(Modifier.align(Alignment.TopEnd).size(7.dp).background(ink,CircleShape).testTag("dock-phone-destination-waiting"))
                        }
                        Text(when(p){"Cockpit"->"Drive";"Map"->"Maps";else->p}.let{if(style==ShellStyle.RETRO)it.uppercase()else it},style=MaterialTheme.typography.labelSmall,color=ink,maxLines=1,overflow=TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}
@Composable internal fun V4Gauge(value:Float?,maximum:Float,label:String,modifier:Modifier=Modifier){
    val c=MaterialTheme.colorScheme
    val valid=value?.takeIf{it.isFinite()&&it>=0}
    val style=LocalShellStyle.current
    if(style==ShellStyle.RETRO){
        RetroSpeedReadout(valid,maximum,label,modifier)
        return
    }
    BoxWithConstraints(modifier,contentAlignment=Alignment.Center){
        val gaugeSize=minOf(maxWidth,maxHeight).coerceAtLeast(1.dp)
        val latest by rememberUpdatedState(valid)
        Box(Modifier.size(gaugeSize).drawWithCache {
            val inset=14.dp.toPx();val dim=(size.minDimension-2*inset).coerceAtLeast(1f)
            val origin=Offset((size.width-dim)/2,(size.height-dim)/2)
            val sw=8.dp.toPx()
            val ticks=(0..12).map{i->val a=Math.toRadians(140+260*i/12.0);val cx=size.width/2;val cy=size.height/2;val r=dim*.43f;val inner=r-if(i%3==0)7.dp.toPx() else 3.dp.toPx();Offset(cx+(inner*kotlin.math.cos(a)).toFloat(),cy+(inner*kotlin.math.sin(a)).toFloat()) to Offset(cx+(r*kotlin.math.cos(a)).toFloat(),cy+(r*kotlin.math.sin(a)).toFloat())}
            val track=Stroke(if(style==ShellStyle.GLASS)sw*.55f else sw,cap=StrokeCap.Round)
            val active=Stroke(sw+3.dp.toPx(),cap=StrokeCap.Round)
            val tickColor=c.onSurfaceVariant.copy(alpha=.55f)
            val tickWidth=1.dp.toPx()
            onDrawBehind{
                val start=if(style==ShellStyle.GLASS) -90f else 140f
                val sweep=if(style==ShellStyle.GLASS)360f else 260f
                drawArc(c.outlineVariant,start,sweep,false,origin,Size(dim,dim),style=track)
                latest?.let{
                    val amount=sweep*(it/maximum).coerceIn(0f,1f)
                    if(style==ShellStyle.GLASS)drawArc(c.primary.copy(alpha=.16f),start,amount,false,origin,Size(dim,dim),style=Stroke(sw*2.5f,cap=StrokeCap.Round))
                    drawArc(c.primary,start,amount,false,origin,Size(dim,dim),style=active)
                }
                if(style==ShellStyle.EXPRESSIVE)ticks.forEach{(a,b)->drawLine(tickColor,a,b,tickWidth)}
            }
        })
        Column(horizontalAlignment=Alignment.CenterHorizontally){Text(valid?.roundToInt()?.toString()?:"—",style=MaterialTheme.typography.headlineLarge.copy(fontFeatureSettings="tnum"),fontSize=(gaugeSize.value*.25f).coerceIn(32f,86f).sp,lineHeight=(gaugeSize.value*.27f).coerceIn(36f,92f).sp,fontFamily=if(LocalRetro.current)LumaMono else LumaSans,fontWeight=FontWeight.Bold,maxLines=1,color=c.onBackground);Text(label,style=MaterialTheme.typography.bodyMedium,color=c.onSurfaceVariant)}
    }
}
@Composable internal fun V4Metric(value:String,label:String,modifier:Modifier=Modifier){
    val c=MaterialTheme.colorScheme
    BoxWithConstraints(modifier){
        val fs=when{maxWidth<76.dp->16.sp;maxWidth<108.dp->20.sp;else->24.sp}
        // Put units on a separate line on narrow displays rather than cutting off a distance.
        val parts=value.split(" ",limit=2)
        Column(verticalArrangement=Arrangement.spacedBy(2.dp)){
            Text(parts.first(),style=MaterialTheme.typography.titleLarge.copy(fontFeatureSettings="tnum"),fontFamily=if(LocalRetro.current)LumaMono else LumaSans,fontSize=fs,lineHeight=(fs.value+3).sp,fontWeight=FontWeight.Bold,maxLines=1,color=c.onSurface)
            Text(if(parts.size==2)"${parts[1]} · $label" else label,style=MaterialTheme.typography.bodySmall,color=c.onSurfaceVariant,maxLines=2)
        }
    }
}
@Composable fun V4Journey(native:LumaViewModel.NativeState,modifier:Modifier=Modifier,showSpeed:Boolean=false,speed:Float?=null,driveMode:Boolean=false){
    val snapshot=native.lastConfirmed
    val live=!native.busy&&native.progress?.let(::confirmedRouteMatch)==true
    val values=if(snapshot!=null)listOf(
        "Remaining" to "${(snapshot.remainingS/60).roundToInt()} min",
        "Distance" to v4Distance(snapshot.remainingM),
        "Arrival" to java.text.SimpleDateFormat("HH:mm",java.util.Locale.getDefault()).format(java.util.Date(snapshot.arrivalWallMs))
    )else listOf("Remaining" to "—","Distance" to "—","Arrival" to "—")
    V4Glass(modifier){Column(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=8.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
        if(!live&&snapshot!=null)Text("Last confirmed · not live",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            if(showSpeed)V4Metric(speed?.roundToInt()?.toString()?: "—","km/h",Modifier.weight(1f).testTag(if(driveMode)"drive-speed" else "map-speed"))
            values.forEach{(label,v)->V4Metric(v,label,Modifier.weight(1f))}
        }
    }}
}
@OptIn(ExperimentalLayoutApi::class)
@Composable fun DestinationReviewPanel(destination:Destination,gpsReady:Boolean,onStart:()->Unit,onSave:()->Unit,onClose:()->Unit,modifier:Modifier=Modifier,allowSave:Boolean=true,guidanceAvailable:Boolean=true){
    V4Glass(modifier.testTag("destination-review")){
        Column(Modifier.fillMaxWidth().padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
            Text("Destination preview",style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.primary)
            Text(destination.name,style=MaterialTheme.typography.titleLarge,maxLines=2,overflow=TextOverflow.Ellipsis)
            if(destination.address.isNotBlank())Text(destination.address,style=MaterialTheme.typography.bodySmall,maxLines=2,overflow=TextOverflow.Ellipsis)
            Text(if(!guidanceAvailable)"Google Navigation SDK is not available in this build" else if(gpsReady)"No route started" else "Waiting for reliable GPS to start a route",style=MaterialTheme.typography.bodySmall)
            FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                LumaAction("Start guidance",onStart,Modifier.testTag("review-start-route"),enabled=gpsReady&&guidanceAvailable,primary=true)
                if(allowSave)LumaAction("Save",onSave)
                TextButton(onClick=onClose,modifier=Modifier.heightIn(min=48.dp)){Text("Close")}
            }
        }
    }
}
@Composable fun V4Turn(native:LumaViewModel.NativeState,guidance:Guidance?,onSearch:()->Unit,onStop:()->Unit,modifier:Modifier=Modifier,externalActive:Boolean=false,onRetry:(()->Unit)?=null){
    val p=native.progress;val c=MaterialTheme.colorScheme
    val status=when{guidance!=null->guidance.title;externalActive->"Selected source not reporting guidance";native.busy->"Calculating route…";native.error!=null->native.error;native.route==null->"Find destination";p?.arrived==true->"Arrived";p==null||p.gpsLost->"GPS unavailable — guidance paused";p.matchAmbiguous->"Confirming road position";p.offRoute->"Recalculating…";else->p.nextInstruction.ifBlank{"Continue"}}
    val distance=p?.turnDistanceM?.takeIf{guidance==null&&!native.busy&&p!=null&&confirmedRouteMatch(p)}
    V4Glass(modifier){
        Row(Modifier.fillMaxWidth().padding(12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
            if(distance!=null&&p!=null)ManoeuvreIcon(progressManoeuvre(p)) else V4Glyph("Map",Modifier.size(30.dp),c.primary)
            Column(Modifier.weight(1f).clickable{onSearch()},verticalArrangement=Arrangement.spacedBy(4.dp)){
                if(distance!=null)Text(v4Distance(distance),style=MaterialTheme.typography.headlineMedium,fontFamily=if(LocalRetro.current)LumaMono else LumaSans,color=c.primary,fontWeight=FontWeight.Bold,maxLines=1)
                Text(if(LocalRetro.current)status.orEmpty().uppercase(java.util.Locale.ROOT) else status.orEmpty(),style=MaterialTheme.typography.titleMedium,maxLines=2,overflow=TextOverflow.Ellipsis)
                if(externalActive)Text("External route line unavailable",style=MaterialTheme.typography.bodySmall,color=c.onSurfaceVariant)
                guidance?.detail?.takeIf{it.isNotBlank()}?.let{Text(if(externalActive) "${guidance?.provider?.label.orEmpty()} · $it" else it,style=MaterialTheme.typography.bodySmall,maxLines=1,overflow=TextOverflow.Ellipsis)}
            }
            if(native.route!=null||native.busy)TextButton(onClick=onStop,modifier=Modifier.heightIn(min=48.dp)){Text("Stop")}
            else if(native.failedDestination!=null&&onRetry!=null)TextButton(onClick=onRetry,modifier=Modifier.heightIn(min=48.dp).testTag("route-retry")){Text("Retry")}
        }
    }
}
@OptIn(ExperimentalMaterial3Api::class,ExperimentalLayoutApi::class)
@Composable fun V4Music(media:MediaSnapshot,onAccess:()->Unit,onLaunch:()->Unit,modifier:Modifier=Modifier){
    val context=androidx.compose.ui.platform.LocalContext.current
    val metrolist=remember(context){runCatching{context.packageManager.getLaunchIntentForPackage("com.metrolist.music")}.getOrNull()}
    var queueOpen by remember{mutableStateOf(false)}
    LaunchedEffect(Unit){com.lumaos.launcher.PhoneLink.controlEvents.collect{android.widget.Toast.makeText(context,it,android.widget.Toast.LENGTH_SHORT).show()}}
    val c=MaterialTheme.colorScheme
    val artwork=media.artwork
    val artAccent=remember(artwork){artworkAccent(artwork)}?:c.primary
    val style=LocalShellStyle.current
    V4Backdrop(modifier.fillMaxSize().testTag("full-music-panel")){
        if(artwork!=null&&style!=ShellStyle.RETRO)V4MusicAtmosphere(artAccent,style,Modifier.matchParentSize())
        BoxWithConstraints(Modifier.fillMaxSize().padding(8.dp).testTag("music-layout-${style.name}")){
            val availableHeight=maxHeight
            val wide=maxWidth>=440.dp&&maxWidth>maxHeight*1.12f
            val short=availableHeight<300.dp
            val artSize=minOf(maxWidth,availableHeight*if(short).30f else .43f,340.dp).coerceAtLeast(48.dp)
            val clock=media.clock
            val position by produceState(initialValue=clock?.positionAt(SystemClock.elapsedRealtime()),key1=clock,key2=media.playing){if(clock!=null){value=clock.positionAt(SystemClock.elapsedRealtime());if(media.playing)while(true){delay(1000);value=clock.positionAt(SystemClock.elapsedRealtime())}}}
            val art:@Composable (Modifier)->Unit={m->ThemedArtwork(media,style,m)}
            val info:@Composable (Modifier)->Unit={m->Column(m,verticalArrangement=Arrangement.spacedBy(4.dp)){
                Text(if(media.fromPhone)"PHONE AUDIO" else media.appName.ifBlank{"MUSIC & AUDIO"},style=MaterialTheme.typography.labelLarge,color=c.primary,maxLines=1,overflow=TextOverflow.Ellipsis)
                Text(media.title.ifBlank{"No audio playing"},style=if(short)MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold,fontFamily=if(style==ShellStyle.RETRO)LumaMono else LumaSans,color=c.onBackground,maxLines=if(short)1 else 2,overflow=TextOverflow.Ellipsis)
                if(media.artist.isNotBlank())Text(media.artist,style=MaterialTheme.typography.bodyLarge,color=c.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis)
            }}
            val progress:@Composable ()->Unit={
                if(clock!=null&&clock.duration>0&&position!=null){
                    val fraction=(position!!.toFloat()/clock.duration).coerceIn(0f,1f)
                    // All styles use the real media clock. Only the real seek-capable session can change it.
                    key(media.trackRevision){ThemedMediaProgress(fraction,style,artAccent,animateProgress=true)}
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){RollingMediaTime(mediaTime(position!!));Text(mediaTime(clock.duration),style=MaterialTheme.typography.labelMedium.copy(fontFeatureSettings="tnum"))}
                    if(media.supports(PlaybackState.ACTION_SEEK_TO)&&!short){
                        var draft by remember(media.sessionRevision,media.trackRevision,clock.duration){mutableStateOf<Float?>(null)}
                        Slider(value=draft?:fraction,onValueChange={draft=it},onValueChangeFinished={
                            draft?.let{if(!MediaBridge.seek((it*clock.duration).toLong(),media.sessionRevision,media.trackRevision))android.widget.Toast.makeText(context,"Seek unavailable",android.widget.Toast.LENGTH_SHORT).show()};draft=null
                        },modifier=Modifier.heightIn(min=48.dp).semantics{contentDescription="Seek playback"})
                    }
                }
            }
            val transport:@Composable ()->Unit={
                if(media.packageName!=null)V4Playback(media,Modifier.fillMaxWidth(),large=!short)
                else LumaAction("Open music app",onLaunch,Modifier.fillMaxWidth().heightIn(min=56.dp),primary=true)
            }
            val utilities:@Composable ()->Unit={FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                if(!media.connected&&!media.fromPhone)TextButton(onClick=onAccess,modifier=Modifier.heightIn(min=48.dp)){Text("Allow media access")}
                if(media.sessions.size>1)FlowSources(media)
                if(media.queue.isNotEmpty())LumaAction("Queue",{queueOpen=true})
                if(metrolist!=null&&media.packageName!="com.metrolist.music")LumaAction("Metrolist",{runCatching{context.startActivity(metrolist)}})
                if(media.packageName!=null)TextButton(onClick=onLaunch,modifier=Modifier.heightIn(min=48.dp)){Text("Music apps")}
            }}
            when(style){
                ShellStyle.RETRO->Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(8.dp)){
                    V4Glass(Modifier.weight(1f).fillMaxWidth()){
                        Row(Modifier.fillMaxSize().padding(8.dp),horizontalArrangement=Arrangement.spacedBy(16.dp),verticalAlignment=Alignment.CenterVertically){
                            art(Modifier.size(if(wide)minOf(artSize,160.dp) else 72.dp))
                            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(4.dp)){info(Modifier.fillMaxWidth());progress();utilities()}
                        }
                    }
                    transport()
                }
                ShellStyle.EXPRESSIVE->if(wide)Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(16.dp),verticalAlignment=Alignment.CenterVertically){
                    art(Modifier.weight(.9f).fillMaxHeight())
                    Column(Modifier.weight(1.1f).fillMaxHeight(),verticalArrangement=Arrangement.spacedBy(8.dp)){
                        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){info(Modifier.fillMaxWidth());progress();utilities()}
                        transport()
                    }
                }else Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(8.dp)){
                    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)){art(Modifier.size(artSize));info(Modifier.fillMaxWidth());progress();utilities()}
                    transport()
                }
                ShellStyle.GLASS->{
                    // Unlike the Expressive split-pane, Water Drop is an artwork-led stage
                    // with an optical transport console over the owned media content.
                    ArtworkGlassStage(artwork,Modifier.fillMaxSize().testTag("glass-music-stage")){
                        ThemedArtwork(media,style,Modifier.matchParentSize(),refract=false)
                        Box(Modifier.matchParentSize().background(if(wide)Brush.horizontalGradient(listOf(Color.Transparent,Color.Black.copy(alpha=.60f)))else Brush.verticalGradient(listOf(Color.Transparent,Color.Black.copy(alpha=.72f)))))
                        val console=if(wide)Modifier.align(Alignment.CenterEnd).fillMaxWidth(.56f).fillMaxHeight().padding(8.dp)
                            else Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(.57f).padding(8.dp)
                        V4Glass(console){
                            Column(Modifier.fillMaxSize().padding(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){info(Modifier.fillMaxWidth());progress();utilities()}
                                transport()
                            }
                        }
                    }
                }
            }
        }
    }
    if(queueOpen)ModalBottomSheet(onDismissRequest={queueOpen=false}){
        Text("Playback queue",Modifier.padding(horizontal=16.dp,vertical=8.dp),style=MaterialTheme.typography.headlineSmall)

        if(media.queueTotal>media.queue.size)Text("Showing ${media.queueOffset+1}–${media.queueOffset+media.queue.size} of ${media.queueTotal} reported tracks",Modifier.padding(horizontal=16.dp),style=MaterialTheme.typography.bodySmall)
        if(media.queue.isEmpty())Text("Queue unavailable from this source",Modifier.padding(16.dp))
        else androidx.compose.foundation.lazy.LazyColumn(Modifier.fillMaxWidth().heightIn(max=400.dp)){
            items(media.queue.size){index->
                val item=media.queue[index]
                val selected=item.id==media.activeQueueId
                ListItem(headlineContent={Text(item.title,maxLines=2)},supportingContent={if(item.subtitle.isNotBlank())Text(item.subtitle,maxLines=1)},leadingContent={Text(if(selected)"♪" else (media.queueOffset+index+1).toString(),color=if(selected)c.primary else c.onSurfaceVariant)},modifier=Modifier.heightIn(min=56.dp).clickable(enabled=media.advertised(PlaybackState.ACTION_SKIP_TO_QUEUE_ITEM)){
                    if(MediaBridge.selectQueueTrack(item.id,media.sessionRevision,media.queueRevision))queueOpen=false
                    else android.widget.Toast.makeText(context,"Queue item unavailable",android.widget.Toast.LENGTH_SHORT).show()
                })
            }
        }
    }
}
@Composable private fun FlowSources(media:MediaSnapshot){
    var open by remember{mutableStateOf(false)}
    Box{LumaAction("Source",{open=true});DropdownMenu(open,{open=false}){media.sessions.forEach{item->DropdownMenuItem(text={Text(item.appName)},onClick={MediaBridge.selectSession(item.packageName);open=false})}}}
}
/** Stable tabular digit slots; only changed elapsed-time characters roll.
 * Never use this for GPS speed, ETA, guidance or the actual seek state. */
@Composable private fun RollingMediaTime(value:String){
    val style=MaterialTheme.typography.labelMedium.copy(fontFeatureSettings="tnum")
    val roll=LocalShellStyle.current!=ShellStyle.RETRO&&LocalMotionBudget.current.level>=2&&decorativeMotionAllowed()
    if(!roll){Text(value,style=style);return}
    Row(Modifier.clearAndSetSemantics{contentDescription="Elapsed $value"}){
        value.forEachIndexed{index,ch->
            key(index){
                if(ch.isDigit())AnimatedContent(targetState=ch,label="Elapsed digit",transitionSpec={
                    (slideInVertically(tween(160,easing=LumaContinuityEasing)){it/2}+fadeIn(tween(140))) togetherWith
                        (slideOutVertically(tween(160,easing=LumaContinuityEasing)){-it/2}+fadeOut(tween(110)))
                }){digit->Text(digit.toString(),style=style,maxLines=1)}
                else Text(ch.toString(),style=style,maxLines=1)
            }
        }
    }
}

private fun mediaTime(ms:Long)=String.format(java.util.Locale.ROOT,"%d:%02d",ms/60000,(ms/1000)%60)

private fun v4Distance(m:Double)=if(m>=1000)String.format(java.util.Locale.getDefault(),"%.1f km",m/1000)else "${m.roundToInt()} m"
