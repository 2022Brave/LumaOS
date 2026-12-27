package com.lumaos.launcher.ui

import android.media.session.PlaybackState
import android.os.SystemClock
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumaos.launcher.*
import com.lumaos.launcher.core.*
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/** LumaOS 4: eight-point spacing, four semantic type levels, optical depth without costly blur. */
val LocalLumaV4 = staticCompositionLocalOf { false }
val LocalV4Opacity = staticCompositionLocalOf { .78f }
val LocalV4Glow = staticCompositionLocalOf { .55f }

@Composable fun V4Backdrop(modifier:Modifier=Modifier, content:@Composable BoxScope.()->Unit){
    val c=MaterialTheme.colorScheme; val glow=LocalV4Glow.current
    val dark=LocalLumaDark.current
    Box(modifier.background(c.background)){
        if(dark && glow>0f) Box(Modifier.matchParentSize().background(Brush.radialGradient(listOf(c.primary.copy(alpha=.14f*glow),Color.Transparent))))
        content()
    }
}
@Composable fun V4Glass(modifier:Modifier=Modifier,content:@Composable BoxScope.()->Unit){
    val c=MaterialTheme.colorScheme
    // A stable translucent tint (no framebuffer readback or per-frame blur on the head unit).
    val alpha=LocalV4Opacity.current.coerceIn(.68f,.95f)
    val fill=remember(c.surface,c.primary,alpha){Brush.verticalGradient(listOf(lerp(c.surface,c.primary,.16f).copy(alpha=alpha),c.surface.copy(alpha=alpha)))}
    Box(modifier.clip(RoundedCornerShape(24.dp)).background(fill)){content()}
}
@Composable fun V4Header(title:String,onHome:(()->Unit)?=null,onSettings:(()->Unit)?=null,phone:Boolean=false){
    val c=MaterialTheme.colorScheme
    val time by produceState(initialValue=clockText()){while(true){value=clockText();delay(15000)}}
    Row(Modifier.fillMaxWidth().heightIn(min=48.dp).padding(horizontal=16.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
        onHome?.let{IconButton(onClick=it,modifier=Modifier.size(48.dp).semantics{contentDescription="Home"}){DockGlyph("Home",false,false)}}
        Box(Modifier.size(20.dp).clip(RoundedCornerShape(topStart=15.dp,topEnd=5.dp,bottomStart=5.dp,bottomEnd=15.dp)).background(Brush.linearGradient(listOf(c.primary,lerp(c.primary,c.onBackground,.5f)))))
        Text(title,Modifier.weight(1f),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold,maxLines=1,overflow=TextOverflow.Ellipsis)
        if(phone && androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp>=400)Text("Linked",color=c.primary,style=MaterialTheme.typography.labelMedium)
        Text(time,style=MaterialTheme.typography.titleMedium,maxLines=1)
        V4Mute()
        onSettings?.let{IconButton(onClick=it,modifier=Modifier.size(48.dp).testTag("home-Settings").semantics{contentDescription="Settings"}){DockGlyph("Settings",false,false)}}
    }
}
private fun clockText()=java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(java.util.Date())
private val homeDestinations=listOf("Map" to "Navigation","Phone" to "Phone","Music" to "Music & audio","Cockpit" to "Drive","Vehicle" to "Vehicle","Apps" to "All apps")
@Composable private fun v4Accent(index:Int):Color{
    val c=MaterialTheme.colorScheme
    return if(LocalMonochrome.current||LocalRetro.current) c.primary else listOf(c.primary,Color(0xff39a9ff),Color(0xffce7aff),Color(0xff00d9ec),Color(0xffffbc4b),Color(0xffff8050))[index%6]
}
@Composable private fun V4Glyph(page:String,modifier:Modifier=Modifier,color:Color=MaterialTheme.colorScheme.primary){
    Canvas(modifier){
        val w=size.width;val h=size.height; val s=2.4.dp.toPx()
        fun line(a:Float,b:Float,c:Float,d:Float)=drawLine(color,Offset(a*w,b*h),Offset(c*w,d*h),s,cap=StrokeCap.Round)
        fun path(vararg p:Float){val q=androidx.compose.ui.graphics.Path();q.moveTo(p[0]*w,p[1]*h);for(i in 2 until p.size step 2)q.lineTo(p[i]*w,p[i+1]*h);drawPath(q,color,style=Stroke(s,cap=StrokeCap.Round))}
        when(page){
            "Map"->path(.5f,.08f,.86f,.88f,.5f,.68f,.14f,.88f,.5f,.08f)
            "Phone"->path(.22f,.1f,.42f,.1f,.45f,.3f,.33f,.42f,.58f,.67f,.7f,.55f,.9f,.58f,.9f,.78f,.75f,.9f,.51f,.78f,.22f,.49f,.1f,.25f,.22f,.1f)
            "Music"->{line(.4f,.18f,.4f,.78f);line(.4f,.18f,.83f,.1f);line(.83f,.1f,.83f,.68f);drawCircle(color,w*.12f,Offset(w*.28f,h*.78f));drawCircle(color,w*.12f,Offset(w*.71f,h*.68f))}
            "Cockpit"->{drawArc(color,140f,260f,false,Offset(w*.08f,h*.08f),Size(w*.84f,h*.84f),style=Stroke(s,cap=StrokeCap.Round));line(.5f,.55f,.78f,.24f)}
            "Vehicle"->{path(.12f,.65f,.15f,.42f,.25f,.24f,.75f,.24f,.85f,.42f,.88f,.65f,.12f,.65f);line(.15f,.45f,.85f,.45f);line(.22f,.66f,.22f,.82f);line(.78f,.66f,.78f,.82f);drawCircle(color,w*.055f,Offset(w*.25f,h*.56f));drawCircle(color,w*.055f,Offset(w*.75f,h*.56f))}
            else->for(y in 0..1)for(x in 0..1)drawRoundRect(color,Offset(w*(.09f+x*.48f),h*(.09f+y*.48f)),Size(w*.34f,h*.34f),androidx.compose.ui.geometry.CornerRadius(w*.08f),style=Stroke(s))
        }
    }
}
@OptIn(ExperimentalFoundationApi::class)
@Composable fun V4Home(media:MediaSnapshot,phoneLinked:Boolean,obdConnected:Boolean,onSelect:(String)->Unit,modifier:Modifier=Modifier,order:List<String> = defaultHomeOrder,tileScale:Float=1f,onEdit:()->Unit={},weather:String?=null){
    val c=MaterialTheme.colorScheme
    val destinations=remember(order){normalizeHomeOrder(order).map{key->homeDestinations.first{it.first==key}}}
    V4Backdrop(modifier.fillMaxSize().testTag("home-screen")){
        BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal=16.dp,vertical=8.dp)){
            val wide=maxWidth>=520.dp||maxWidth>=440.dp&&maxWidth>maxHeight*1.2f
            val columnCount=if(wide)3 else 2
            val rows=if(wide)2 else 3
            Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(8.dp)){
                V4Header("LumaOS",onSettings={onSelect("Settings")},phone=phoneLinked)
                weather?.let{Text(it,style=MaterialTheme.typography.bodySmall,color=c.onSurfaceVariant,maxLines=2,overflow=TextOverflow.Ellipsis)}
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()){
                    val tileHeight=(((maxHeight-8.dp*(rows-1))/rows)*tileScale.coerceIn(.8f,1.25f)).coerceAtLeast(80.dp)
                    LazyVerticalGrid(GridCells.Fixed(columnCount),Modifier.fillMaxSize().testTag("home-grid"),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                        itemsIndexed(destinations,key={_,v->v.first}){i,(page,label)->
                            val accent=v4Accent(i)
                            val retro=LocalRetro.current
                            val shape=RoundedCornerShape(if(retro)12.dp else 24.dp)
                            val fill=Brush.linearGradient(listOf(lerp(c.surface,accent,if(LocalLumaDark.current).24f else .16f),c.surfaceContainerLow))
                            val detail=when(page){"Map"->"Find a destination";"Phone"->if(phoneLinked)"Luma Link connected" else "Connect phone";"Music"->media.title.takeIf{it.isNotBlank()}?:"Phone & local audio";"Cockpit"->"Digital instruments";"Vehicle"->if(obdConnected)"Live OBD-II" else "Connect OBD-II";else->"Your favourites"}
                            Box(Modifier.fillMaxWidth().height(tileHeight).clip(shape).background(fill).border(1.dp,accent.copy(alpha=.48f),shape).combinedClickable(role=Role.Button,onClick={onSelect(page)},onLongClick=onEdit,onLongClickLabel="Customize Home").testTag("home-$page").semantics{contentDescription=page}){
                                if(tileHeight<126.dp)Row(Modifier.fillMaxSize().padding(12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
                                    V4Glyph(page,Modifier.size(36.dp),accent)
                                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)){
                                        Text(label,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold,maxLines=2,overflow=TextOverflow.Ellipsis)
                                        if(wide&&tileHeight>=96.dp)Text(detail,style=MaterialTheme.typography.bodySmall,color=c.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis)
                                    }
                                }else Column(Modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.SpaceBetween){
                                    V4Glyph(page,Modifier.size(48.dp),accent)
                                    Column(verticalArrangement=Arrangement.spacedBy(4.dp)){
                                        Text(label,style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold,maxLines=1,overflow=TextOverflow.Ellipsis)
                                        Text(detail,style=MaterialTheme.typography.bodySmall,color=c.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
                V4MiniPlayer(media,Modifier.fillMaxWidth(),onMusic={onSelect("Music")},compact=!wide)
            }
        }
    }
}
@Composable fun V4MiniPlayer(media:MediaSnapshot,modifier:Modifier=Modifier,onMusic:()->Unit,compact:Boolean=false){
    V4Glass(modifier.heightIn(min=56.dp)){
        Row(Modifier.fillMaxWidth().padding(horizontal=8.dp,vertical=4.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primaryContainer).clickable{onMusic()},contentAlignment=Alignment.Center){
                media.artwork?.let{Image(it.asImageBitmap(),null,Modifier.fillMaxSize(),contentScale=ContentScale.Crop)}?:V4Glyph("Music",Modifier.size(24.dp))
            }
            Column(Modifier.weight(1f).clickable{onMusic()}){
                Text(media.title.ifBlank{"No audio playing"},style=MaterialTheme.typography.titleMedium,maxLines=1,overflow=TextOverflow.Ellipsis)
                Text(media.artist.ifBlank{if(media.fromPhone)"Phone audio" else media.appName.ifBlank{"Open music"}},color=MaterialTheme.colorScheme.onSurfaceVariant,style=MaterialTheme.typography.bodySmall,maxLines=1,overflow=TextOverflow.Ellipsis)
            }
            if(media.packageName!=null){V4Playback(media,compact=compact)}else FilledTonalButton(onClick=onMusic,modifier=Modifier.heightIn(min=48.dp)){Text("Music")}
        }
    }
}
@Composable private fun V4Playback(media:MediaSnapshot,compact:Boolean=false,large:Boolean=false){
    val c=MaterialTheme.colorScheme
    val context=androidx.compose.ui.platform.LocalContext.current
    fun report(ok:Boolean){if(!ok)android.widget.Toast.makeText(context,"Player changed or command unavailable",android.widget.Toast.LENGTH_SHORT).show()}
    val toggle=media.supports(if(media.playing)PlaybackState.ACTION_PAUSE else PlaybackState.ACTION_PLAY)||media.supports(PlaybackState.ACTION_PLAY_PAUSE)
    Row(horizontalArrangement=Arrangement.spacedBy(if(large)12.dp else 2.dp),verticalAlignment=Alignment.CenterVertically){
        if(!compact) IconButton(onClick={report(MediaBridge.previous(media.sessionRevision))},enabled=media.supports(PlaybackState.ACTION_SKIP_TO_PREVIOUS),modifier=Modifier.size(if(large)64.dp else 48.dp).semantics{contentDescription="Previous track"}){PlaybackGlyph(-1,false)}
        FilledIconButton(onClick={report(MediaBridge.toggle(media.sessionRevision))},enabled=toggle,modifier=Modifier.size(if(large)76.dp else 48.dp).semantics{contentDescription=if(media.playing)"Pause" else "Play"},colors=IconButtonDefaults.filledIconButtonColors(containerColor=c.primary,contentColor=c.onPrimary)){PlaybackGlyph(0,media.playing)}
        if(!compact) IconButton(onClick={report(MediaBridge.next(media.sessionRevision))},enabled=media.supports(PlaybackState.ACTION_SKIP_TO_NEXT),modifier=Modifier.size(if(large)64.dp else 48.dp).semantics{contentDescription="Next track"}){PlaybackGlyph(1,false)}
    }
}
@Composable fun V4Dock(page:String,onSelect:(String)->Unit,modifier:Modifier=Modifier){
    val all=listOf("Home","Map","Cockpit","Music","Vehicle","Phone","Apps")
    val selected=when(page){"Search","Saved"->"Map";"Canvas","HomeEditor","Settings","Control"->"Home";"VehicleAnalytics","VehicleDiagnostics"->"Vehicle";else->page}
    val c=MaterialTheme.colorScheme
    BoxWithConstraints(modifier.fillMaxWidth(),contentAlignment=Alignment.Center){
        // Narrow displays keep one row with fewer entries; every page remains on Home.
        val pages=if(maxWidth<376.dp)listOf("Home","Map","Music","Vehicle","Apps")else all
        V4Glass(Modifier.widthIn(max=760.dp).fillMaxWidth().padding(horizontal=8.dp,vertical=4.dp)){
            Row(Modifier.fillMaxWidth().padding(4.dp),horizontalArrangement=Arrangement.spacedBy(2.dp)){
                pages.forEach{p->
                    val active=selected==p
                    Column(Modifier.weight(1f).height(52.dp).clip(RoundedCornerShape(16.dp)).background(if(active)c.primary.copy(alpha=.15f) else Color.Transparent).selectable(active,role=Role.Tab,onClick={onSelect(p)}).semantics{contentDescription=p},horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
                        if(p=="Vehicle"||p=="Phone")V4Glyph(p,Modifier.size(22.dp),if(active)c.primary else c.onSurfaceVariant)else DockGlyph(p,active,false)
                        Text(when(p){"Cockpit"->"Drive";"Map"->"Maps";else->p},style=MaterialTheme.typography.labelSmall,color=if(active)c.primary else c.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}
@Composable private fun V4Gauge(value:Float?,maximum:Float,label:String,modifier:Modifier=Modifier){
    val c=MaterialTheme.colorScheme
    val valid=value?.takeIf{it.isFinite()&&it>=0}
    BoxWithConstraints(modifier,contentAlignment=Alignment.Center){
        val gaugeSize=minOf(maxWidth,maxHeight).coerceAtLeast(1.dp)
        val latest by rememberUpdatedState(valid)
        Box(Modifier.size(gaugeSize).drawWithCache {
            val inset=14.dp.toPx();val dim=(size.minDimension-2*inset).coerceAtLeast(1f)
            val origin=Offset((size.width-dim)/2,(size.height-dim)/2)
            val sw=8.dp.toPx()
            val ticks=(0..12).map{i->val a=Math.toRadians(140+260*i/12.0);val cx=size.width/2;val cy=size.height/2;val r=dim*.43f;val inner=r-if(i%3==0)7.dp.toPx() else 3.dp.toPx();Offset(cx+(inner*kotlin.math.cos(a)).toFloat(),cy+(inner*kotlin.math.sin(a)).toFloat()) to Offset(cx+(r*kotlin.math.cos(a)).toFloat(),cy+(r*kotlin.math.sin(a)).toFloat())}
            val track=Stroke(sw,cap=StrokeCap.Round)
            val active=Stroke(sw+3.dp.toPx(),cap=StrokeCap.Round)
            val tickColor=c.onSurfaceVariant.copy(alpha=.55f)
            val tickWidth=1.dp.toPx()
            onDrawBehind{
                drawArc(c.outlineVariant,140f,260f,false,origin,Size(dim,dim),style=track)
                latest?.let{drawArc(c.primary,140f,260f*(it/maximum).coerceIn(0f,1f),false,origin,Size(dim,dim),style=active)}
                ticks.forEach{(a,b)->drawLine(tickColor,a,b,tickWidth)}
            }
        })
        Column(horizontalAlignment=Alignment.CenterHorizontally){Text(valid?.roundToInt()?.toString()?:"—",fontSize=(gaugeSize.value*.25f).coerceIn(32f,86f).sp,lineHeight=(gaugeSize.value*.27f).coerceIn(36f,92f).sp,fontWeight=FontWeight.Bold,maxLines=1,color=c.onBackground);Text(label,style=MaterialTheme.typography.bodyMedium,color=c.onSurfaceVariant)}
    }
}
@Composable private fun V4Metric(value:String,label:String,modifier:Modifier=Modifier){Column(modifier,verticalArrangement=Arrangement.spacedBy(4.dp)){Text(value,style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold,maxLines=1,overflow=TextOverflow.Ellipsis);Text(label,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis)}}
@Composable private fun journeyValues(native:LumaViewModel.NativeState):List<Pair<String,String>>{
    val p=native.progress
    val okay=!native.busy&&p!=null&&confirmedRouteMatch(p)
    val s=if(okay)p?.remainingS else null
    val d=if(okay)p?.remainingM else null
    return listOf("Remaining" to (s?.let{"${(it/60).roundToInt()} min"}?:"—"),"Distance" to (d?.let(::v4Distance)?:"—"),"Arrival" to (s?.let{java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(java.util.Date(System.currentTimeMillis()+(it*1000).toLong()))}?:"—"))
}
@Composable fun V4Journey(native:LumaViewModel.NativeState,modifier:Modifier=Modifier){
    V4Glass(modifier){Row(Modifier.fillMaxWidth().padding(12.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)){journeyValues(native).forEach{(label,v)->V4Metric(v,label,Modifier.weight(1f))}}}
}
@Composable fun V4Turn(native:LumaViewModel.NativeState,guidance:Guidance?,onSearch:()->Unit,onStop:()->Unit,modifier:Modifier=Modifier,externalActive:Boolean=false){
    val p=native.progress;val c=MaterialTheme.colorScheme
    val status=when{guidance!=null->guidance.title;externalActive->"Selected source not reporting guidance";native.busy->"Calculating route…";native.error!=null->native.error;native.route==null->"Find destination";p?.arrived==true->"Arrived";p==null||p.gpsLost->"GPS unavailable — guidance paused";p.matchAmbiguous->"Confirming road position";p.offRoute->"Recalculating…";else->p.nextInstruction.ifBlank{"Continue"}}
    val distance=p?.turnDistanceM?.takeIf{guidance==null&&!native.busy&&p!=null&&confirmedRouteMatch(p)}
    V4Glass(modifier){
        Row(Modifier.fillMaxWidth().padding(12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
            if(distance!=null&&p!=null)ManoeuvreIcon(progressManoeuvre(p)) else V4Glyph("Map",Modifier.size(30.dp),c.primary)
            Column(Modifier.weight(1f).clickable{onSearch()},verticalArrangement=Arrangement.spacedBy(4.dp)){
                if(distance!=null)Text(v4Distance(distance),style=MaterialTheme.typography.headlineMedium,color=c.primary,fontWeight=FontWeight.Bold,maxLines=1)
                Text(status.orEmpty(),style=MaterialTheme.typography.titleMedium,maxLines=2,overflow=TextOverflow.Ellipsis)
                if(externalActive)Text("External route line unavailable",style=MaterialTheme.typography.bodySmall,color=c.onSurfaceVariant)
                guidance?.detail?.takeIf{it.isNotBlank()}?.let{Text(it,style=MaterialTheme.typography.bodySmall,maxLines=1,overflow=TextOverflow.Ellipsis)}
            }
            if(native.route!=null||native.busy)TextButton(onClick=onStop,modifier=Modifier.heightIn(min=48.dp)){Text("Stop")}
        }
    }
}
@Composable fun V4Drive(fix:Fix?,native:LumaViewModel.NativeState,guidance:Guidance?,rpm:Float?,coolant:Float?,onMap:()->Unit,onSearch:()->Unit,onStop:()->Unit,modifier:Modifier=Modifier,externalActive:Boolean=false,weather:String?=null){
    V4Backdrop(modifier.fillMaxSize().testTag("v4-drive")){
        BoxWithConstraints(Modifier.fillMaxSize().padding(16.dp)){
            val wide=maxWidth>maxHeight*1.12f&&maxWidth>=440.dp
            val details:@Composable ()->Unit={Column(verticalArrangement=Arrangement.spacedBy(12.dp)){
                V4Turn(native,guidance,onSearch,onStop,Modifier.fillMaxWidth(),externalActive)
                Row(horizontalArrangement=Arrangement.spacedBy(16.dp)){V4Metric(rpm?.roundToInt()?.toString()?:"—","Engine RPM",Modifier.weight(1f));V4Metric(coolant?.roundToInt()?.let{"$it °C"}?:"—","Coolant",Modifier.weight(1f))}
                weather?.let{Text(it,style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)}
                Button(onClick=onMap,modifier=Modifier.fillMaxWidth().heightIn(min=56.dp)){Text("Return to map")}
            }}
            if(wide)Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(8.dp)){
                Row(Modifier.weight(1f).fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(16.dp)){
                    V4Gauge(fix?.speedKmh,180f,"km/h",Modifier.weight(1.2f).fillMaxHeight())
                    Box(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),contentAlignment=Alignment.Center){details()}
                }
                V4Journey(native,Modifier.fillMaxWidth())
            }else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(16.dp)){
                V4Gauge(fix?.speedKmh,180f,"km/h",Modifier.fillMaxWidth().heightIn(min=160.dp,max=260.dp).aspectRatio(1.4f))
                details();V4Journey(native,Modifier.fillMaxWidth())
            }
        }
    }
}
@Composable fun V4Music(media:MediaSnapshot,onAccess:()->Unit,onLaunch:()->Unit,modifier:Modifier=Modifier){
    val c=MaterialTheme.colorScheme
    val artwork=media.artwork
    V4Backdrop(modifier.fillMaxSize().testTag("full-music-panel")){
        artwork?.let{Image(it.asImageBitmap(),null,Modifier.matchParentSize(),contentScale=ContentScale.Crop)}
        if(artwork!=null)Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha=.55f),Color.Black.copy(alpha=.84f)))))
        val ink=if(artwork!=null)Color.White else c.onBackground
        val muted=if(artwork!=null)Color.White.copy(alpha=.8f) else c.onSurfaceVariant
        BoxWithConstraints(Modifier.fillMaxSize().padding(16.dp)){
            val artSize=minOf(maxWidth,280.dp)
            val wide=maxWidth>=440.dp&&maxWidth>maxHeight*1.12f
            val art:@Composable (Modifier)->Unit={m->Box(m.clip(RoundedCornerShape(32.dp)).background(Brush.linearGradient(listOf(c.primaryContainer,c.surface))),contentAlignment=Alignment.Center){artwork?.let{Image(it.asImageBitmap(),"Album artwork",Modifier.fillMaxSize(),contentScale=ContentScale.Crop)}?:V4Glyph("Music",Modifier.size(72.dp),c.primary)}}
            val controls:@Composable (Modifier)->Unit={m->Column(m,verticalArrangement=Arrangement.spacedBy(12.dp)){
                Text(if(media.fromPhone)"PHONE AUDIO" else media.appName.ifBlank{"MUSIC & AUDIO"},style=MaterialTheme.typography.labelLarge,color=muted)
                Text(media.title.ifBlank{"No audio playing"},style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold,color=ink,maxLines=2,overflow=TextOverflow.Ellipsis)
                Text(media.artist,style=MaterialTheme.typography.bodyLarge,color=muted,maxLines=2,overflow=TextOverflow.Ellipsis)
                val clock=media.clock
                val position by produceState(initialValue=clock?.positionAt(SystemClock.elapsedRealtime()),key1=clock){if(clock!=null&&media.playing)while(true){value=clock.positionAt(SystemClock.elapsedRealtime());delay(1000)}}
                if(clock!=null&&clock.duration>0&&position!=null){if(!media.fromPhone&&media.supports(PlaybackState.ACTION_SEEK_TO)){
                    var draft by remember(media.sessionRevision,clock.duration){mutableStateOf<Float?>(null)}
                    val context=androidx.compose.ui.platform.LocalContext.current
                    Slider(value=draft?:(position!!.toFloat()/clock.duration).coerceIn(0f,1f),onValueChange={draft=it},onValueChangeFinished={
                        draft?.let{if(!MediaBridge.seek((it*clock.duration).toLong(),media.sessionRevision))android.widget.Toast.makeText(context,"Seek unavailable",android.widget.Toast.LENGTH_SHORT).show()};draft=null
                    })
                }else LinearProgressIndicator(progress={(position!!.toFloat()/clock.duration).coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth().height(5.dp),color=c.primary,trackColor=muted.copy(alpha=.25f));Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(mediaTime(position!!),color=muted);Text(mediaTime(clock.duration),color=muted)}}
                if(media.packageName!=null) V4Playback(media,large=true) else Button(onClick=onLaunch,modifier=Modifier.heightIn(min=56.dp)){Text("Open music app")}
                if(!media.connected&&!media.fromPhone)TextButton(onClick=onAccess){Text("Allow media access",color=ink)}
                if(media.sessions.size>1)FlowSources(media)
            }}
            if(wide)Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(24.dp),verticalAlignment=Alignment.CenterVertically){art(Modifier.weight(.85f).fillMaxHeight());controls(Modifier.weight(1.15f).verticalScroll(rememberScrollState()))}
            else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(16.dp),horizontalAlignment=Alignment.CenterHorizontally){art(Modifier.size(artSize));controls(Modifier.fillMaxWidth())}
        }
    }
}
@Composable private fun FlowSources(media:MediaSnapshot){
    var open by remember{mutableStateOf(false)}
    Box{FilledTonalButton(onClick={open=true}){Text("Source")};DropdownMenu(open,{open=false}){media.sessions.forEach{item->DropdownMenuItem(text={Text(item.appName)},onClick={MediaBridge.selectSession(item.packageName);open=false})}}}
}
private fun mediaTime(ms:Long)=String.format(java.util.Locale.ROOT,"%d:%02d",ms/60000,(ms/1000)%60)

private fun v4Distance(m:Double)=if(m>=1000)String.format(java.util.Locale.getDefault(),"%.1f km",m/1000)else "${m.roundToInt()} m"
