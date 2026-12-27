package com.lumaos.launcher.ui

import android.media.session.PlaybackState
import android.os.SystemClock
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
        if(dark && glow>0f && LocalShellStyle.current==ShellStyle.GLASS) Box(Modifier.matchParentSize().background(Brush.radialGradient(listOf(c.primary.copy(alpha=.26f*glow),Color.Transparent))))
        content()
    }
}
@Composable fun V4Glass(modifier:Modifier=Modifier,content:@Composable BoxScope.()->Unit){
    val c=MaterialTheme.colorScheme
    val style=LocalShellStyle.current
    val alpha=LocalV4Opacity.current.coerceIn(.80f,.97f)
    val shape=if(style==ShellStyle.RETRO)CutCornerShape(8.dp) else RoundedCornerShape(22.dp)
    val fill=when(style){
        ShellStyle.RETRO->Brush.verticalGradient(listOf(c.surface.copy(alpha=.97f),c.background.copy(alpha=.96f)))
        ShellStyle.EXPRESSIVE->Brush.verticalGradient(listOf(c.surfaceContainerHigh.copy(alpha=.98f),c.surface.copy(alpha=.98f)))
        ShellStyle.GLASS->Brush.verticalGradient(listOf(lerp(c.surface,c.primary,.18f).copy(alpha=alpha),c.surface.copy(alpha=alpha)))
    }
    // A tinted, low-cost translucent layer, not expensive real-time refraction.
    Box(modifier.clip(shape).background(fill)){content()}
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
private val homeDestinations=listOf("Map" to "Navigation","Phone" to "Phone","Music" to "Music","Cockpit" to "Drive","Vehicle" to "Vehicle","Apps" to "All apps")
@Composable private fun v4Accent(index:Int):Color{
    val c=MaterialTheme.colorScheme
    return if(LocalMonochrome.current||LocalRetro.current) c.primary else listOf(c.primary,Color(0xff39a9ff),Color(0xffce7aff),Color(0xff00d9ec),Color(0xffffbc4b),Color(0xffff8050))[index%6]
}
@Composable private fun V4Glyph(page:String,modifier:Modifier=Modifier,color:Color=MaterialTheme.colorScheme.primary){
    val retro=LocalRetro.current
    Canvas(modifier){
        val w=size.width;val h=size.height; val s=3.4.dp.toPx()
        fun line(a:Float,b:Float,c:Float,d:Float)=drawLine(color,Offset(a*w,b*h),Offset(c*w,d*h),s,cap=StrokeCap.Round)
        fun path(vararg p:Float){val q=androidx.compose.ui.graphics.Path();q.moveTo(p[0]*w,p[1]*h);for(i in 2 until p.size step 2)q.lineTo(p[i]*w,p[i+1]*h);drawPath(q,color,style=Stroke(s,cap=StrokeCap.Round))}
        when(page){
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
            }else Column(Modifier.fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally){
                HomeQuickGlyph(name,tint,Modifier.size(20.dp))
                Text(name,style=MaterialTheme.typography.labelSmall,maxLines=1,overflow=TextOverflow.Ellipsis)
                Text(value,style=MaterialTheme.typography.labelSmall,color=tint,maxLines=1,overflow=TextOverflow.Ellipsis)
            }
        }
    }
}
@Composable private fun V4HomeHeader(state:HomeQuickState,onQuick:(String)->Unit,onSettings:()->Unit){
    val c=MaterialTheme.colorScheme
    val time by produceState(initialValue=clockText()){while(true){value=clockText();delay(15000)}}
    val weatherStatus=state.weather?.substringBefore(" · ")?.takeIf{it.contains("°")}?:if(state.weather!=null)"Unavailable" else "Off"
    val quick:@Composable RowScope.()->Unit={
        HomeQuickAction("Bluetooth",when(state.bluetooth){"A2DP connected"->"Connected";"Permission required"->"Permission";else->state.bluetooth},state.bluetooth=="A2DP connected"||state.bluetooth=="On",{onQuick("Bluetooth")},Modifier.weight(1f))
        HomeQuickAction("Wi-Fi",when(state.wifi){true->"Connected";false->"Not connected";null->"Unknown"},state.wifi==true,{onQuick("Wi-Fi")},Modifier.weight(1f))
        HomeQuickAction("GPS",state.gps,state.gps=="Fix",{onQuick("GPS")},Modifier.weight(1f))
        HomeQuickAction("Weather",weatherStatus,state.weather?.contains("°")==true,{onQuick("Weather")},Modifier.weight(1f))
    }
    val brand:@Composable RowScope.()->Unit={
        Box(Modifier.size(17.dp).clip(RoundedCornerShape(topStart=13.dp,topEnd=4.dp,bottomStart=4.dp,bottomEnd=13.dp)).background(c.primary))
        Text("LumaOS",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold,maxLines=1)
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

@OptIn(ExperimentalFoundationApi::class)
@Composable fun V4Home(media:MediaSnapshot,phoneLinked:Boolean,obdConnected:Boolean,onSelect:(String)->Unit,modifier:Modifier=Modifier,order:List<String> = defaultHomeOrder,tileScale:Float=1f,onEdit:()->Unit={},weather:String?=null,quickState:HomeQuickState=HomeQuickState(weather=weather),onQuick:(String)->Unit={}){
    val c=MaterialTheme.colorScheme
    val destinations=remember(order){normalizeHomeOrder(order).map{key->homeDestinations.first{it.first==key}}}
    V4Backdrop(modifier.fillMaxSize().testTag("home-screen")){
        BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.displayCutout).padding(horizontal=4.dp,vertical=4.dp)){
            val wide=maxWidth>=520.dp||maxWidth>=440.dp&&maxWidth>maxHeight*1.2f
            val columnCount=if(wide)3 else 2
            val rows=if(wide)2 else 3
            Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(4.dp)){
                V4HomeHeader(quickState,onQuick){onSelect("Settings")}
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()){
                    val tileHeight=(((maxHeight-4.dp*(rows-1))/rows)*tileScale.coerceIn(.8f,1.25f)).coerceAtLeast(64.dp)
                    LazyVerticalGrid(GridCells.Fixed(columnCount),Modifier.fillMaxSize().testTag("home-grid"),horizontalArrangement=Arrangement.spacedBy(4.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
                        itemsIndexed(destinations,key={_,v->v.first}){i,(page,label)->
                            val style=LocalShellStyle.current
                            val retro=style==ShellStyle.RETRO
                            val glass=style==ShellStyle.GLASS
                            // Color is keyed to the destination, not its editable grid position.
                            val accent=v4Accent(homeDestinations.indexOfFirst{it.first==page}.coerceAtLeast(0))
                            val shape=when(style){
                                ShellStyle.RETRO->CutCornerShape(8.dp)
                                ShellStyle.EXPRESSIVE->instrumentShape(i,false)
                                ShellStyle.GLASS->RoundedCornerShape(20.dp)
                            }
                            val bright=lerp(accent,Color.White,.10f)
                            val glassTop=lerp(Color(0xff101923),accent,.49f)
                            val glassBottom=lerp(Color(0xff061016),accent,.17f)
                            val ink=when{
                                retro->c.primary
                                glass->Color.White
                                bright.luminance()>.179f->Color(0xff0b1517)
                                else->Color.White
                            }
                            val glyphInk=if(glass)lerp(accent,Color.White,.36f) else ink
                            val fill=when(style){
                                ShellStyle.RETRO->Brush.verticalGradient(listOf(lerp(c.surface,c.primary,.08f),c.background))
                                ShellStyle.EXPRESSIVE->Brush.verticalGradient(listOf(bright,bright))
                                ShellStyle.GLASS->Brush.linearGradient(listOf(glassTop,glassBottom))
                            }
                            val detail=when(page){"Map"->"Find a destination";"Phone"->if(phoneLinked)"Connected" else "Link phone";"Music"->media.title.takeIf{it.isNotBlank()}?:"Phone & local audio";"Cockpit"->"Live instruments";"Vehicle"->if(obdConnected)"OBD-II connected" else "Connect OBD-II";else->"Your favourites"}
                            val stroke=when(style){ShellStyle.RETRO->c.primary.copy(alpha=.82f);ShellStyle.GLASS->accent.copy(alpha=.85f);else->Color.Transparent}
                            Box(Modifier.fillMaxWidth().height(tileHeight).clip(shape).background(fill)
                                .then(if(style!=ShellStyle.EXPRESSIVE)Modifier.border(if(glass)1.5.dp else 1.dp,stroke,shape)else Modifier)
                                .combinedClickable(role=Role.Button,onClick={onSelect(page)},onLongClick=onEdit,onLongClickLabel="Customize Home").testTag("home-$page").semantics{contentDescription=page}){
                                // Use a centered, readable instrument face; compact tiles keep one horizontal row.
                                if(tileHeight<115.dp)Row(Modifier.fillMaxSize().padding(8.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                                    V4Glyph(page,Modifier.size(36.dp),glyphInk)
                                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)){
                                        Text(if(retro)label.uppercase()else label,style=MaterialTheme.typography.titleMedium,fontFamily=if(retro)LumaMono else LumaSans,fontWeight=FontWeight.Bold,color=ink,maxLines=2)
                                        if(tileHeight>=96.dp)Text(detail,style=MaterialTheme.typography.bodySmall,color=ink.copy(alpha=.83f),maxLines=1,overflow=TextOverflow.Ellipsis)
                                    }
                                }else Column(Modifier.fillMaxSize().padding(12.dp),verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally){
                                    val glyphSize=(tileHeight*.34f).coerceIn(40.dp,72.dp)
                                    V4Glyph(page,Modifier.size(glyphSize),glyphInk)
                                    Spacer(Modifier.height(8.dp))
                                    Text(if(retro)label.uppercase()else label,style=MaterialTheme.typography.titleLarge,fontFamily=if(retro)LumaMono else LumaSans,fontWeight=FontWeight.Bold,color=ink,maxLines=2,textAlign=androidx.compose.ui.text.style.TextAlign.Center)
                                    if(tileHeight>=140.dp)Text(detail,style=MaterialTheme.typography.bodySmall,color=ink.copy(alpha=.86f),maxLines=1,overflow=TextOverflow.Ellipsis,textAlign=androidx.compose.ui.text.style.TextAlign.Center)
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
    BoxWithConstraints(modifier){
        val availableWidth=maxWidth
        val wide=availableWidth>=520.dp&&!compact
        val controlsWidth=if(wide)236.dp else if(availableWidth>=350.dp)190.dp else 166.dp
        V4Glass(Modifier.fillMaxWidth().heightIn(min=if(wide)82.dp else 64.dp)){
            Row(Modifier.fillMaxWidth().padding(horizontal=4.dp,vertical=4.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
                if(availableWidth>=300.dp||media.packageName==null)Box(Modifier.size(if(wide)58.dp else 40.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.primaryContainer).clickable{onMusic()},contentAlignment=Alignment.Center){
                    media.artwork?.let{Image(it.asImageBitmap(),null,Modifier.fillMaxSize(),contentScale=ContentScale.Crop)}?:V4Glyph("Music",Modifier.size(24.dp))
                }
                Column(Modifier.weight(1f).clickable{onMusic()}){
                    Text(media.title.ifBlank{"No audio playing"},style=if(wide)MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,maxLines=1,overflow=TextOverflow.Ellipsis)
                    Text(media.artist.ifBlank{if(media.fromPhone)"Phone audio" else media.appName.ifBlank{"Open music"}},color=MaterialTheme.colorScheme.onSurfaceVariant,style=MaterialTheme.typography.bodySmall,maxLines=1,overflow=TextOverflow.Ellipsis)
                }
                if(media.packageName!=null)V4Playback(media,modifier=Modifier.width(controlsWidth),large=wide)else FilledTonalButton(onClick=onMusic,modifier=Modifier.heightIn(min=56.dp)){Text("Music")}
            }
        }
    }
}
@Composable internal fun V4Playback(media:MediaSnapshot,modifier:Modifier=Modifier,large:Boolean=false){
    val c=MaterialTheme.colorScheme
    val context=androidx.compose.ui.platform.LocalContext.current
    fun report(ok:Boolean){if(!ok)android.widget.Toast.makeText(context,"Player changed or command unavailable",android.widget.Toast.LENGTH_SHORT).show()}
    val toggle=media.supports(if(media.playing)PlaybackState.ACTION_PAUSE else PlaybackState.ACTION_PLAY)||media.supports(PlaybackState.ACTION_PLAY_PAUSE)
    BoxWithConstraints(modifier){
        val gap=if(large)6.dp else 4.dp
        val side=minOf(if(large)76.dp else 60.dp,(maxWidth-gap*2)/3.14f).coerceAtLeast(48.dp)
        val primary=(side*1.14f).coerceAtMost(if(large)88.dp else 68.dp)
        val glyph=if(side>=70.dp)36.dp else if(side>=56.dp)32.dp else 28.dp
        val shape=if(LocalRetro.current)CutCornerShape(8.dp)else RoundedCornerShape(if(large)24.dp else 18.dp)
        Row(Modifier.fillMaxWidth().testTag("v4-playback-controls"),horizontalArrangement=Arrangement.spacedBy(gap,Alignment.CenterHorizontally),verticalAlignment=Alignment.CenterVertically){
            FilledTonalButton(onClick={report(MediaBridge.previous(media.sessionRevision))},enabled=media.supports(PlaybackState.ACTION_SKIP_TO_PREVIOUS),shape=shape,contentPadding=PaddingValues(0.dp),modifier=Modifier.size(side).testTag("v4-previous").semantics{contentDescription="Previous track"}){PlaybackGlyph(-1,false,glyph)}
            Button(onClick={report(MediaBridge.toggle(media.sessionRevision))},enabled=toggle,shape=shape,contentPadding=PaddingValues(0.dp),modifier=Modifier.size(primary).testTag("v4-play-pause").semantics{contentDescription=if(media.playing)"Pause" else "Play"},colors=ButtonDefaults.buttonColors(containerColor=c.primary,contentColor=c.onPrimary)){PlaybackGlyph(0,media.playing,(glyph+4.dp))}
            FilledTonalButton(onClick={report(MediaBridge.next(media.sessionRevision))},enabled=media.supports(PlaybackState.ACTION_SKIP_TO_NEXT),shape=shape,contentPadding=PaddingValues(0.dp),modifier=Modifier.size(side).testTag("v4-next").semantics{contentDescription="Next track"}){PlaybackGlyph(1,false,glyph)}
        }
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
@Composable internal fun V4Gauge(value:Float?,maximum:Float,label:String,modifier:Modifier=Modifier){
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
        Column(horizontalAlignment=Alignment.CenterHorizontally){Text(valid?.roundToInt()?.toString()?:"—",fontSize=(gaugeSize.value*.25f).coerceIn(32f,86f).sp,lineHeight=(gaugeSize.value*.27f).coerceIn(36f,92f).sp,fontFamily=if(LocalRetro.current)LumaMono else LumaSans,fontWeight=FontWeight.Bold,maxLines=1,color=c.onBackground);Text(label,style=MaterialTheme.typography.bodyMedium,color=c.onSurfaceVariant)}
    }
}
@Composable internal fun V4Metric(value:String,label:String,modifier:Modifier=Modifier){
    val c=MaterialTheme.colorScheme
    BoxWithConstraints(modifier){
        val fs=when{maxWidth<76.dp->16.sp;maxWidth<108.dp->20.sp;else->24.sp}
        // Put units on a separate line on narrow displays rather than cutting off a distance.
        val parts=value.split(" ",limit=2)
        Column(verticalArrangement=Arrangement.spacedBy(2.dp)){
            Text(parts.first(),fontFamily=LumaSans,fontSize=fs,lineHeight=(fs.value+3).sp,fontWeight=FontWeight.Bold,maxLines=1,color=c.onSurface)
            Text(if(parts.size==2)"${parts[1]} · $label" else label,style=MaterialTheme.typography.bodySmall,color=c.onSurfaceVariant,maxLines=2)
        }
    }
}
private fun journeyValues(native:LumaViewModel.NativeState):List<Pair<String,String>>?{
    val p=native.progress?:return null
    if(native.busy||!confirmedRouteMatch(p))return null
    val s=p.remainingS;val d=p.remainingM
    if(s==null||d==null)return null
    return listOf("Remaining" to "${(s/60).roundToInt()} min","Distance" to v4Distance(d),"Arrival" to java.text.SimpleDateFormat("HH:mm",java.util.Locale.getDefault()).format(java.util.Date(System.currentTimeMillis()+(s*1000).toLong())))
}
@Composable fun V4Journey(native:LumaViewModel.NativeState,modifier:Modifier=Modifier){
    val valid=journeyValues(native)
    var last by remember(native.route){mutableStateOf<List<Pair<String,String>>?>(null)}
    SideEffect{if(valid!=null&&valid!=last)last=valid}
    val values=valid?:last?:listOf("Remaining" to "—","Distance" to "—","Arrival" to "—")
    V4Glass(modifier){Column(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=8.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
        if(valid==null&&last!=null)Text("Last confirmed · not live",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){values.forEach{(label,v)->V4Metric(v,label,Modifier.weight(1f))}}
    }}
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
@OptIn(ExperimentalMaterial3Api::class,ExperimentalLayoutApi::class)
@Composable fun V4Music(media:MediaSnapshot,onAccess:()->Unit,onLaunch:()->Unit,modifier:Modifier=Modifier){
    val context=androidx.compose.ui.platform.LocalContext.current
    val metrolist=remember(context){runCatching{context.packageManager.getLaunchIntentForPackage("com.metrolist.music")}.getOrNull()}
    var queueOpen by remember{mutableStateOf(false)}
    val c=MaterialTheme.colorScheme
    val artwork=media.artwork
    val artAccent=remember(artwork){artworkAccent(artwork)}?:c.primary
    V4Backdrop(modifier.fillMaxSize().testTag("full-music-panel")){
        // Full-bleed color atmosphere from the actual media metadata, not duplicate cover images.
        if(artwork!=null)Box(Modifier.matchParentSize().background(Brush.radialGradient(listOf(artAccent.copy(alpha=.43f),Color(0xff080c12)))))
        val ink=if(artwork!=null)Color.White else c.onBackground
        val muted=if(artwork!=null)Color.White.copy(alpha=.8f) else c.onSurfaceVariant
        BoxWithConstraints(Modifier.fillMaxSize().padding(16.dp)){
            val availableHeight=maxHeight
            val artSize=minOf(maxWidth,availableHeight*.50f,340.dp).coerceAtLeast(88.dp)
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
                }else LinearProgressIndicator(progress={(position!!.toFloat()/clock.duration).coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth().height(5.dp),color=artAccent,trackColor=muted.copy(alpha=.25f));Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(mediaTime(position!!),color=muted);Text(mediaTime(clock.duration),color=muted)}}
                if(media.packageName!=null) V4Playback(media,Modifier.fillMaxWidth(),large=true) else Button(onClick=onLaunch,modifier=Modifier.heightIn(min=56.dp)){Text("Open music app")}
                if(!media.connected&&!media.fromPhone)TextButton(onClick=onAccess){Text("Allow media access",color=ink)}
                FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    if(media.sessions.size>1)FlowSources(media)
                    if(media.queue.isNotEmpty()&&!media.fromPhone)FilledTonalButton(onClick={queueOpen=true},modifier=Modifier.heightIn(min=48.dp)){Text("Queue")}
                    if(metrolist!=null&&media.packageName!="com.metrolist.music")FilledTonalButton(onClick={runCatching{context.startActivity(metrolist)}} ,modifier=Modifier.heightIn(min=48.dp)){Text("Metrolist")}
                    if(media.packageName!=null)TextButton(onClick=onLaunch,modifier=Modifier.heightIn(min=48.dp)){Text("Music apps",color=ink)}
                }
            }}
            if(wide)Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(24.dp),verticalAlignment=Alignment.CenterVertically){art(Modifier.weight(1f).aspectRatio(1f).heightIn(max=availableHeight));controls(Modifier.weight(1.05f).verticalScroll(rememberScrollState()))}
            else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(16.dp),horizontalAlignment=Alignment.CenterHorizontally){art(Modifier.size(artSize));controls(Modifier.fillMaxWidth())}
        }
    }
    if(queueOpen)ModalBottomSheet(onDismissRequest={queueOpen=false}){
        Text("Playback queue",Modifier.padding(horizontal=16.dp,vertical=8.dp),style=MaterialTheme.typography.headlineSmall)
        if(media.fromPhone||media.queue.isEmpty())Text("Queue unavailable from this source",Modifier.padding(16.dp))
        else androidx.compose.foundation.lazy.LazyColumn(Modifier.fillMaxWidth().heightIn(max=400.dp)){
            items(media.queue.size){index->
                val item=media.queue[index]
                val selected=item.id==media.activeQueueId
                ListItem(headlineContent={Text(item.title,maxLines=2)},supportingContent={if(item.subtitle.isNotBlank())Text(item.subtitle,maxLines=1)},leadingContent={Text(if(selected)"♪" else (index+1).toString(),color=if(selected)c.primary else c.onSurfaceVariant)},modifier=Modifier.heightIn(min=56.dp).clickable(enabled=media.advertised(PlaybackState.ACTION_SKIP_TO_QUEUE_ITEM)){
                    if(MediaBridge.selectQueueTrack(item.id,media.sessionRevision))queueOpen=false
                    else android.widget.Toast.makeText(context,"Queue item unavailable",android.widget.Toast.LENGTH_SHORT).show()
                })
            }
        }
    }
}
@Composable private fun FlowSources(media:MediaSnapshot){
    var open by remember{mutableStateOf(false)}
    Box{FilledTonalButton(onClick={open=true}){Text("Source")};DropdownMenu(open,{open=false}){media.sessions.forEach{item->DropdownMenuItem(text={Text(item.appName)},onClick={MediaBridge.selectSession(item.packageName);open=false})}}}
}
private fun mediaTime(ms:Long)=String.format(java.util.Locale.ROOT,"%d:%02d",ms/60000,(ms/1000)%60)

private fun v4Distance(m:Double)=if(m>=1000)String.format(java.util.Locale.getDefault(),"%.1f km",m/1000)else "${m.roundToInt()} m"
