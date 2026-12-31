package com.lumaos.launcher.ui

import android.media.session.PlaybackState
import android.os.SystemClock
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lumaos.launcher.MediaBridge
import com.lumaos.launcher.MediaSnapshot
import com.lumaos.launcher.core.*
import kotlinx.coroutines.delay
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner

@Composable
fun MusicPanel(media:MediaSnapshot,style:MusicStyle,richMotion:Boolean,compact:Boolean,allowNotifications:()->Unit,modifier:Modifier=Modifier,onStyleSettings:(()->Unit)?=null,dedicated:Boolean=false,onLaunchPlayer:(()->Unit)?=null){
    if(LocalRetro.current&&dedicated&&style==MusicStyle.IMMERSIVE){
        RetroMusicPanel(media,allowNotifications,modifier,onLaunchPlayer)
        return
    }
    val glass=style==MusicStyle.LUMA_GLASS
    val baseScheme=MaterialTheme.colorScheme
    val artColor=remember(media.artwork){artworkAccent(media.artwork)}
    // Preserve the OEM identity; album artwork adds a controlled secondary influence.
    val mixed = artColor?.let{lerp(baseScheme.primary,it,.32f)}?:baseScheme.primary
    val paletteColor=if(glass&&mixed.luminance()<.30f)lerp(mixed,Color.White,.50f)else mixed
    val ink=if(paletteColor.luminance()>.179f)Color.Black else Color.White
    val scheme=remember(baseScheme,paletteColor,ink,glass){
        baseScheme.copy(primary=paletteColor,onPrimary=ink,primaryContainer=lerp(baseScheme.surface,paletteColor,.22f),onPrimaryContainer=baseScheme.onSurface,
            onSurface=if(glass)Color.White else baseScheme.onSurface,onSurfaceVariant=if(glass)Color.White.copy(alpha=.76f)else baseScheme.onSurfaceVariant)
    }
    val motion=LocalMotionBudget.current
    MaterialTheme(colorScheme=scheme){
    var message by remember{mutableStateOf<String?>(null)}
    var showControls by remember(style,compact){mutableStateOf(true)}
    LaunchedEffect(style,compact,media.playing,media.title,motion.level,dedicated){showControls=true;if(style==MusicStyle.IMMERSIVE&&!compact&&!dedicated&&media.playing&&motion.level>=2){delay(5000);showControls=false}}
    LaunchedEffect(message){if(message!=null){delay(2500);message=null}}
    val active=media.packageName!=null
    val immersive=style==MusicStyle.IMMERSIVE
    val background=if(glass)Color.Transparent else Color.Black
    val textColor=Color.White
    val joined=LocalJoinedCockpit.current
    val panelShape=if(joined)RoundedCornerShape(10.dp) else MaterialTheme.shapes.large
    Card(modifier,shape=panelShape,colors=CardDefaults.cardColors(containerColor=background,contentColor=textColor)){
        BoxWithConstraints(Modifier.fillMaxSize().then(if(glass)Modifier.border(1.dp,glassRim(),panelShape)else Modifier)){
            val panelWidth = maxWidth
            val panelHeight = maxHeight
            val shortLandscape=!compact&&panelWidth>=360.dp&&panelWidth>panelHeight*1.15f&&panelHeight<300.dp
            if(media.artwork!=null){
                ArtworkTransition(media.artwork,Modifier.fillMaxSize().artworkRefraction(glassMusic=glass&&!compact&&!shortLandscape),null)
            }
            if(glass){
                // A translucent surface over the real art (or the underlying cockpit when art is absent).
                // This static scrim stays identical during thermal and refresh-rate changes.
                Box(Modifier.matchParentSize().background(
                    remember(paletteColor,compact,media.artwork!=null){
                        if(compact||media.artwork==null)Brush.verticalGradient(listOf(
                            Color.Black.copy(alpha=.66f),Color.Black.copy(alpha=.74f),lerp(Color.Black,paletteColor,.12f).copy(alpha=.76f)))
                        else Brush.verticalGradient(listOf(Color.Black.copy(alpha=.22f),Color.Black.copy(alpha=.37f),Color.Black.copy(alpha=.68f)))
                    }))
            }else if(media.artwork!=null){
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha=0.42f),Color.Black.copy(alpha=0.95f)))))
            }
            if(!active){
                Column(Modifier.align(Alignment.Center).padding(12.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)){
                    Text("Music",style=MaterialTheme.typography.headlineSmall)
                    Text(if(media.connected)"Start music in a compatible player" else "Enable notification access to control your music")
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        if(!media.connected)Button(onClick=allowNotifications){Text("Enable access")}
                        if(onLaunchPlayer!=null)FilledTonalButton(onClick=onLaunchPlayer){Text("Open player")}
                    }
                }
            }else{
                val controls: @Composable () -> Unit = {
                    TrackDetails(media)
                    Spacer(Modifier.height(8.dp))
                    MediaProgress(media,richMotion){message="Seek unavailable"}
                    Spacer(Modifier.height(8.dp))
                    PlaybackButtons(media,style){ok->if(!ok)message="Control unavailable in this player"}
                    message?.let{Text(it,style=MaterialTheme.typography.labelSmall)}
                }
                if(shortLandscape){
                    Row(Modifier.fillMaxSize().padding(8.dp).testTag("dedicated-landscape-player"),horizontalArrangement=Arrangement.spacedBy(10.dp),verticalAlignment=Alignment.CenterVertically){
                        Box(Modifier.weight(.40f).fillMaxHeight(),contentAlignment=Alignment.Center){
                            AlbumArtwork(media,Modifier.size(minOf(panelWidth*.36f,panelHeight-16.dp).coerceAtLeast(48.dp)),glassMusic=glass)
                        }
                        Column(Modifier.weight(.60f).fillMaxHeight().then(if(glass)Modifier.musicGlassChrome().padding(horizontal=8.dp,vertical=4.dp).testTag("luma-glass-controls")else Modifier),verticalArrangement=Arrangement.Center){
                            if(media.sessions.size>1&&panelHeight>=190.dp)SessionSwitcher(media)
                            Text(media.title.ifBlank{"Unknown track"},style=MaterialTheme.typography.titleMedium,maxLines=1,overflow=TextOverflow.Ellipsis)
                            if(panelHeight>=125.dp)Text(media.artist.ifBlank{media.appName},style=MaterialTheme.typography.labelMedium,maxLines=1,overflow=TextOverflow.Ellipsis)
                            if(panelHeight>=(if(glass)174.dp else 166.dp))MediaProgress(media,richMotion,showTimes=panelHeight>=(if(glass)220.dp else 210.dp)){message="Seek unavailable"}
                            else if(panelHeight>=130.dp)CompactMediaProgress(media)
                            PlaybackButtons(media,style,compactButtons=true){ok->if(!ok)message="Control unavailable"}
                            if(panelHeight>=210.dp)message?.let{Text(it,style=MaterialTheme.typography.labelSmall,maxLines=1,overflow=TextOverflow.Ellipsis)}
                        }
                    }
                }else if(compact&&panelHeight<100.dp&&panelWidth<310.dp){
                    Column(Modifier.fillMaxSize().padding(4.dp),verticalArrangement=Arrangement.Center){
                        Text(media.title.ifBlank{"Unknown track"},style=MaterialTheme.typography.labelLarge,maxLines=1,overflow=TextOverflow.Ellipsis)
                        PlaybackButtons(media,style,compactButtons=true){ok->if(!ok)message="Control unavailable"}
                    }
                }else if(compact&&panelHeight<100.dp){
                    Row(Modifier.fillMaxSize().padding(6.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)){
                        Column(Modifier.weight(.40f)){
                            Text(media.title.ifBlank{"Unknown track"},style=MaterialTheme.typography.labelLarge,maxLines=1,overflow=TextOverflow.Ellipsis)
                            Text(media.artist.ifBlank{media.appName},style=MaterialTheme.typography.labelSmall,maxLines=1,overflow=TextOverflow.Ellipsis)
                        }
                        Box(Modifier.weight(.60f)){PlaybackButtons(media,style,compactButtons=true){ok->if(!ok)message="Control unavailable"}}
                    }
                }else if(compact&&panelHeight>=150.dp&&panelWidth>=280.dp&&panelWidth>panelHeight*1.05f&&glass){
                    Row(Modifier.fillMaxSize().padding(10.dp),horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically){
                        AlbumArtwork(media,Modifier.size(minOf(panelHeight-20.dp,panelWidth*.34f,176.dp)))
                        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)){
                            Text(media.title.ifBlank{"Unknown track"},style=MaterialTheme.typography.titleMedium,maxLines=1,overflow=TextOverflow.Ellipsis)
                            Text(media.artist.ifBlank{media.appName},style=MaterialTheme.typography.labelMedium,maxLines=1,overflow=TextOverflow.Ellipsis)
                            if(panelHeight>=174.dp)MediaProgress(media,richMotion,showTimes=panelHeight>=210.dp){message="Seek unavailable"}
                            else CompactMediaProgress(media)
                            PlaybackButtons(media,style,compactButtons=true){ok->if(!ok)message="Control unavailable"}
                        }
                    }
                }else if(compact&&panelHeight<240.dp){
                    Column(Modifier.fillMaxSize().padding(8.dp),verticalArrangement=if(panelHeight>=180.dp)Arrangement.SpaceEvenly else Arrangement.Center){
                        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                            if(glass&&panelHeight>=124.dp&&panelWidth>=150.dp)AlbumArtwork(media,Modifier.size(if(panelHeight>=145.dp)64.dp else 40.dp))
                            Column(Modifier.weight(1f)){
                                Text(media.title.ifBlank{"Unknown track"},style=MaterialTheme.typography.titleMedium,maxLines=1,overflow=TextOverflow.Ellipsis)
                                if(panelHeight>=100.dp)Text(media.artist.ifBlank{media.appName},style=MaterialTheme.typography.labelSmall,maxLines=1,overflow=TextOverflow.Ellipsis)
                            }
                        }
                        if(panelHeight>=145.dp)CompactMediaProgress(media)
                        PlaybackButtons(media,style,compactButtons=true){ok->if(!ok)message="Control unavailable"}
                    }
                }else if(immersive&&!compact&&!showControls){
                    TextButton(onClick={showControls=true},modifier=Modifier.align(Alignment.BottomCenter).padding(16.dp)){Text("Show controls",color=Color.White)}
                }else if(glass&&!compact){
                    // On wide screens artwork occupies the left side; on portrait the panel floats at the bottom.
                    val sidePanel=panelWidth>=440.dp&&panelWidth>panelHeight*1.15f
                    Column(Modifier.align(if(sidePanel)Alignment.CenterEnd else Alignment.BottomCenter)
                        .fillMaxWidth(if(sidePanel).52f else 1f).padding(if(sidePanel)16.dp else 14.dp)
                        .heightIn(max=(panelHeight-32.dp).coerceAtLeast(48.dp))
                        .musicGlassChrome().verticalScroll(rememberScrollState()).padding(18.dp)
                        .testTag("luma-glass-controls"),verticalArrangement=Arrangement.Center){
                        controls()
                    }
                }else{
                    Column(Modifier.fillMaxSize().padding(if(compact)12.dp else 20.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.Bottom,horizontalAlignment=Alignment.CenterHorizontally){
                        controls()
                    }
                }
            }
            if(onStyleSettings!=null)FilledTonalIconButton(onClick=onStyleSettings,modifier=Modifier.align(Alignment.TopEnd).padding(4.dp).size(48.dp).semantics{contentDescription="Change music style"}){Text("⋯",style=MaterialTheme.typography.titleLarge)}
        }
    }
    }
}
@Composable private fun SessionSwitcher(media:MediaSnapshot){
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp),verticalAlignment=Alignment.CenterVertically){
        media.sessions.forEach{session->
            val active=session.packageName==media.packageName
            FilterChip(
                selected=active,
                onClick={MediaBridge.selectSession(session.packageName)},
                label={Text(if(session.playing)"▸ ${session.appName}" else session.appName,maxLines=1,overflow=TextOverflow.Ellipsis)}
            )
        }
    }
}
@Composable private fun TrackDetails(media:MediaSnapshot){
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(3.dp)){
        if(media.sessions.size>1)SessionSwitcher(media)
        Text(media.appName.uppercase(),style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.primary,maxLines=1,overflow=TextOverflow.Ellipsis)
        Text(media.title.ifBlank{"Unknown track"},style=MaterialTheme.typography.headlineMedium,maxLines=2,overflow=TextOverflow.Ellipsis)
        Text(media.artist.ifBlank{"Unknown artist"},style=MaterialTheme.typography.bodyMedium,maxLines=1,overflow=TextOverflow.Ellipsis)
    }
}
/** Cached translucent tint and reflective rim; no map readback or continuously animated shader. */
@Composable private fun glassRim():Brush=remember {
    Brush.linearGradient(listOf(Color.White.copy(alpha=.48f),Color.White.copy(alpha=.09f),Color.White.copy(alpha=.23f)))
}
@Composable private fun Modifier.musicGlassChrome():Modifier {
    val shape=RoundedCornerShape(24.dp)
    val tint=remember { Brush.verticalGradient(listOf(Color.Black.copy(alpha=.47f),Color.Black.copy(alpha=.59f))) }
    val sheen=remember { Brush.verticalGradient(listOf(Color.White.copy(alpha=.17f),Color.White.copy(alpha=.04f))) }
    return this.clip(shape).background(tint).background(sheen).border(1.dp,glassRim(),shape)
}
@Composable private fun AlbumArtwork(media:MediaSnapshot,modifier:Modifier,glassMusic:Boolean=false){
    val shape=RoundedCornerShape(if(glassMusic)20.dp else 28.dp)
    Box(modifier.clip(shape).background(MaterialTheme.colorScheme.primaryContainer),contentAlignment=Alignment.Center){
        ArtworkTransition(media.artwork,Modifier.fillMaxSize().artworkRefraction(glassMusic=glassMusic),"Album artwork")
    }
}
@Composable private fun ArtworkTransition(artwork:android.graphics.Bitmap?,modifier:Modifier,description:String?){
    val level=LocalMotionBudget.current.level
    Crossfade(targetState=artwork,modifier=modifier,animationSpec=if(level>=2&&!LocalJoinedCockpit.current)tween(240) else snap(),label="Artwork transition"){bitmap->
        if(bitmap!=null)Image(bitmap.asImageBitmap(),description,Modifier.fillMaxSize(),contentScale=ContentScale.Crop)
        else Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center){Text("♪",style=MaterialTheme.typography.displayMedium,color=MaterialTheme.colorScheme.primary)}
    }
}
/** Do not run playback timers in an obscured/stopped activity or for unknown durations. */
@Composable private fun rememberMediaTime(media:MediaSnapshot,intervalMs:Long=1000L):Long{
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    var now by remember{mutableLongStateOf(SystemClock.elapsedRealtime())}
    LaunchedEffect(media.playing,media.clock,lifecycle,intervalMs){
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED){
            now=SystemClock.elapsedRealtime()
            while(media.playing&&(media.clock?.duration?:0)>0){delay(intervalMs);now=SystemClock.elapsedRealtime()}
        }
    }
    return now
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun MediaProgress(media:MediaSnapshot,richMotion:Boolean,showTimes:Boolean=true,onError:()->Unit){
    val smooth=richMotion&&LocalMotionBudget.current.level>=2&&media.playing
    val now=rememberMediaTime(media,if(smooth)500L else 1000L)
    val clock=media.clock
    val duration=clock?.duration?:0L
    val position=clock?.positionAt(now)
    var dragging by remember(media.sessionRevision,media.trackRevision,media.packageName,media.title){mutableStateOf<Float?>(null)}
    val fraction=dragging?:if(duration>0&&position!=null)(position.toDouble()/duration).toFloat().coerceIn(0f,1f)else 0f
    if(duration>0&&position!=null){
        val visualFraction=key(media.sessionRevision,media.title,media.packageName){
            val animated by animateFloatAsState(fraction,
                animationSpec=if(smooth&&dragging==null)tween(420,easing=LinearEasing)else snap(),
                label="Playback progress")
            dragging?:animated
        }
        val interaction=remember{MutableInteractionSource()}
        val isDragged by interaction.collectIsDraggedAsState()
        val level=LocalMotionBudget.current.level
        val elastic by animateFloatAsState(if(isDragged&&level>=1)1f else 0f,animationSpec=motionSpec(),label="Seek elasticity")
        val enabled=media.supports(PlaybackState.ACTION_SEEK_TO)
        val primary=MaterialTheme.colorScheme.primary
        val muted=MaterialTheme.colorScheme.onSurface.copy(alpha=.22f)

        Slider(value=visualFraction,onValueChange={dragging=it},onValueChangeFinished={
            val target=dragging;dragging=null
            if(target!=null&&!MediaBridge.seek((target*duration).toLong(),media.sessionRevision,media.trackRevision))onError()
        },enabled=enabled,interactionSource=interaction,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),
            thumb={_->Box(Modifier.size(if(isDragged)18.dp else 14.dp).background(if(enabled)primary else muted,CircleShape))},
            track={sliderState->
                Canvas(Modifier.fillMaxWidth().height(20.dp)){
                    val f=sliderState.value.coerceIn(0f,1f)
                    val rtl=layoutDirection==LayoutDirection.Rtl
                    val path=Path()
                    fun x(t:Float)=if(rtl)size.width*(1f-t) else size.width*t
                    val amplitude=0f
                    val segments=if(elastic<=.001f)1 else 48
                    for(i in 0..segments){
                        val t=i.toFloat()/segments
                        val y=size.height/2+seekTrackOffset(t,f,elastic,amplitude,4.dp.toPx())
                        if(i==0)path.moveTo(x(t),y)else path.lineTo(x(t),y)
                    }
                    drawPath(path,muted,style=Stroke(4.dp.toPx(),cap=StrokeCap.Round))
                    clipRect(left=if(rtl)size.width*(1f-f) else 0f,right=if(rtl)size.width else size.width*f){
                        drawPath(path,if(enabled)primary else primary.copy(alpha=.45f),style=Stroke(4.dp.toPx(),cap=StrokeCap.Round))
                    }
                }
            })
        if(showTimes)Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(time((fraction*duration).toLong()),style=MaterialTheme.typography.labelSmall);Text(time(duration),style=MaterialTheme.typography.labelSmall)}
    }else Text("Playback position unavailable",style=MaterialTheme.typography.labelSmall)
}
private fun time(ms:Long):String=String.format(java.util.Locale.ROOT,"%d:%02d",ms/60000,(ms/1000)%60)
@Composable private fun PlaybackButtons(media:MediaSnapshot,style:MusicStyle,compactButtons:Boolean=false,result:(Boolean)->Unit){
    val retro=LocalRetro.current
    val shape=if(retro)MaterialTheme.shapes.medium else CircleShape
    val glass=style==MusicStyle.LUMA_GLASS
    val tonalColors=if(glass)ButtonDefaults.filledTonalButtonColors(
        containerColor=Color.White.copy(alpha=.15f),contentColor=Color.White,
        disabledContainerColor=Color.White.copy(alpha=.06f),disabledContentColor=Color.White.copy(alpha=.38f))
        else ButtonDefaults.filledTonalButtonColors()
    val mainColors=if(glass)ButtonDefaults.buttonColors(
        containerColor=MaterialTheme.colorScheme.primary.copy(alpha=.82f),contentColor=MaterialTheme.colorScheme.onPrimary,
        disabledContainerColor=Color.White.copy(alpha=.06f),disabledContentColor=Color.White.copy(alpha=.38f))
        else ButtonDefaults.buttonColors()
    val radius by animateDpAsState(if(media.playing)16.dp else 32.dp,animationSpec=motionSpec(),label="Play pause shape")
    val canToggle=if(media.playing)media.supports(PlaybackState.ACTION_PAUSE)||media.supports(PlaybackState.ACTION_PLAY_PAUSE) else media.supports(PlaybackState.ACTION_PLAY)||media.supports(PlaybackState.ACTION_PLAY_PAUSE)
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp),verticalAlignment=Alignment.CenterVertically){
        FilledTonalButton(onClick={result(MediaBridge.previous(media.sessionRevision))},enabled=media.supports(PlaybackState.ACTION_SKIP_TO_PREVIOUS),shape=shape,colors=tonalColors,contentPadding=PaddingValues(0.dp),modifier=Modifier.weight(1f).height(if(compactButtons)48.dp else 52.dp).semantics{contentDescription="Previous track"}){PlaybackGlyph(-1,false)}
        Button(onClick={result(MediaBridge.toggle(media.sessionRevision))},enabled=canToggle,shape=if(retro)MaterialTheme.shapes.medium else RoundedCornerShape(radius),colors=mainColors,contentPadding=PaddingValues(0.dp),modifier=Modifier.weight(if(compactButtons)1.10f else 1.35f).height(if(compactButtons)48.dp else 60.dp).semantics{contentDescription=if(media.playing)"Pause" else "Play"}){PlaybackGlyph(0,media.playing)}
        FilledTonalButton(onClick={result(MediaBridge.next(media.sessionRevision))},enabled=media.supports(PlaybackState.ACTION_SKIP_TO_NEXT),shape=shape,colors=tonalColors,contentPadding=PaddingValues(0.dp),modifier=Modifier.weight(1f).height(if(compactButtons)48.dp else 52.dp).semantics{contentDescription="Next track"}){PlaybackGlyph(1,false)}
    }
}

@Composable private fun CompactMediaProgress(media:MediaSnapshot){
    val now=rememberMediaTime(media)
    val c=media.clock
    val position=c?.positionAt(now)
    if(c!=null&&c.duration>0&&position!=null){
        val fraction=(position.toDouble()/c.duration).toFloat().coerceIn(0f,1f)
        LinearProgressIndicator(progress={fraction},modifier=Modifier.fillMaxWidth().padding(vertical=5.dp).height(4.dp).clip(CircleShape))
    }
}

/** Native vector symbols: no font-dependent emoji or external assets. */
@Composable internal fun PlaybackGlyph(direction:Int,playing:Boolean,glyphSize:androidx.compose.ui.unit.Dp=24.dp){
    val color=LocalContentColor.current
    Canvas(Modifier.size(glyphSize)){
        val w=size.width;val h=size.height
        if(direction==0&&playing){
            drawLine(color,Offset(w*.36f,h*.22f),Offset(w*.36f,h*.78f),w*.16f,cap=StrokeCap.Round)
            drawLine(color,Offset(w*.64f,h*.22f),Offset(w*.64f,h*.78f),w*.16f,cap=StrokeCap.Round)
        }else{
            val backwards=direction<0
            val tip=if(backwards).25f else .75f
            val edge=if(backwards).72f else .28f
            val p=Path().apply{moveTo(edge*w,h*.18f);lineTo(tip*w,h*.5f);lineTo(edge*w,h*.82f);close()}
            drawPath(p,color)
            if(direction!=0){val x=if(backwards).16f else .84f;drawLine(color,Offset(w*x,h*.20f),Offset(w*x,h*.80f),w*.10f,cap=StrokeCap.Round)}
        }
    }
}


/** Static instrument styling around actual session data; no fabricated waveform. */
@Composable private fun RetroMusicPanel(media:MediaSnapshot,allowNotifications:()->Unit,modifier:Modifier,onLaunchPlayer:(()->Unit)?){
    val c=MaterialTheme.colorScheme
    var message by remember{mutableStateOf<String?>(null)}
    SignatureSurface(modifier){
        BoxWithConstraints(Modifier.fillMaxSize().padding(16.dp)){
            val wide=maxWidth>maxHeight&&maxWidth>=400.dp
            val art:@Composable (Modifier)->Unit={m->
                Box(m.background(c.surfaceContainerLowest,RoundedCornerShape(24.dp)),contentAlignment=Alignment.Center){
                    if(media.artwork!=null)Image(media.artwork.asImageBitmap(),null,Modifier.fillMaxSize().clip(RoundedCornerShape(24.dp)),contentScale=ContentScale.Crop)
                    else Canvas(Modifier.fillMaxSize().padding(24.dp)){
                        val r=size.minDimension*.40f
                        drawCircle(c.primary.copy(alpha=.25f),r,style=Stroke(2.dp.toPx()))
                        drawCircle(c.primary,r*.62f,style=Stroke(2.dp.toPx()))
                        drawCircle(c.primary,r*.13f)
                    }
                }
            }
            val controls:@Composable (Modifier)->Unit={m->
                Column(m.verticalScroll(rememberScrollState()).padding(12.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
                    Text("AUDIO / ${if(media.fromPhone)"PHONE" else "LOCAL"}",style=MaterialTheme.typography.labelLarge,color=c.primary)
                    if(media.packageName!=null){
                        TrackDetails(media)
                        MediaProgress(media,false){message="Seek unavailable in this player"}
                        PlaybackButtons(media,MusicStyle.IMMERSIVE){if(!it)message="Control unavailable in this player"}
                        Text(if(media.playing)"PLAYING" else "PAUSED",style=MaterialTheme.typography.labelMedium)
                    }else{
                        Text("No audio playing",style=MaterialTheme.typography.headlineMedium)
                        Text("Connect your phone or start a music app on this device.")
                        if(!media.connected)FilledTonalButton(onClick=allowNotifications,modifier=Modifier.heightIn(min=56.dp)){Text("Enable media access")}
                        onLaunchPlayer?.let{FilledTonalButton(onClick=it,modifier=Modifier.heightIn(min=56.dp)){Text("Open player")}}
                    }
                    if(media.fromPhone)Text("Bluetooth audio plays through the factory receiver.",style=MaterialTheme.typography.bodySmall)
                    message?.let{Text(it,style=MaterialTheme.typography.bodySmall)}
                }
            }
            if(wide)Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(16.dp),verticalAlignment=Alignment.CenterVertically){
                art(Modifier.weight(.40f).fillMaxHeight());controls(Modifier.weight(.60f).fillMaxHeight())
            }else Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(12.dp)){
                art(Modifier.fillMaxWidth().weight(.36f));controls(Modifier.fillMaxWidth().weight(.64f))
            }
        }
    }
}
