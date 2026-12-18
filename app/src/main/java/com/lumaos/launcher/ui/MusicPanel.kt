package com.lumaos.launcher.ui

import android.media.session.PlaybackState
import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.DrawScope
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
import kotlin.math.sin

@Composable
fun MusicPanel(media:MediaSnapshot,style:MusicStyle,richMotion:Boolean,compact:Boolean,allowNotifications:()->Unit,modifier:Modifier=Modifier,onStyleSettings:(()->Unit)?=null,dedicated:Boolean=false){
    val baseScheme=MaterialTheme.colorScheme
    val artColor=remember(media.artwork){artworkAccent(media.artwork)}
    // Preserve the OEM identity; album artwork adds a controlled secondary influence.
    val paletteColor = artColor?.let{lerp(baseScheme.primary,it,.32f)}?:baseScheme.primary
    val ink=if(paletteColor.luminance()>.179f)Color.Black else Color.White
    val scheme=remember(baseScheme,paletteColor,ink){baseScheme.copy(primary=paletteColor,onPrimary=ink,primaryContainer=lerp(baseScheme.surface,paletteColor,.22f),onPrimaryContainer=baseScheme.onSurface)}
    val motion=LocalMotionBudget.current
    MaterialTheme(colorScheme=scheme){
    var message by remember{mutableStateOf<String?>(null)}
    var showControls by remember(style,compact){mutableStateOf(true)}
    LaunchedEffect(style,compact,media.playing,media.title,motion.level,dedicated){showControls=true;if(style==MusicStyle.IMMERSIVE&&!compact&&!dedicated&&media.playing&&motion.level>=2){delay(5000);showControls=false}}
    LaunchedEffect(message){if(message!=null){delay(2500);message=null}}
    val active=media.packageName!=null
    val immersive=style==MusicStyle.IMMERSIVE
    val background=if(style==MusicStyle.MINIMAL||immersive)Color.Black else scheme.surface
    val textColor=if(style==MusicStyle.MINIMAL||immersive)Color.White else scheme.onSurface
    val joined=LocalJoinedCockpit.current
    Card(modifier,shape=RoundedCornerShape(if(joined)8.dp else 28.dp),colors=CardDefaults.cardColors(containerColor=background,contentColor=textColor)){
        BoxWithConstraints(Modifier.fillMaxSize()){
            val panelWidth = maxWidth
            val panelHeight = maxHeight
            if(!immersive&&style!=MusicStyle.MINIMAL){
                Box(Modifier.matchParentSize().background(Brush.linearGradient(listOf(lerp(background,paletteColor,.14f),background,lerp(background,paletteColor,.06f)))))
            }
            if(immersive&&media.artwork!=null){
                ArtworkTransition(media.artwork,Modifier.fillMaxSize().artworkRefraction(),null)
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha=0.42f),Color.Black.copy(alpha=0.95f)))))
            }
            if(!active){
                Column(Modifier.align(Alignment.Center).padding(12.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)){
                    Text("Music",style=MaterialTheme.typography.headlineSmall)
                    Text(if(media.connected)"Start music in a compatible player" else "Enable notification access to control your music")
                    if(!media.connected)Button(onClick=allowNotifications){Text("Enable access")}
                }
            }else{
                val controls: @Composable () -> Unit = {
                    TrackDetails(media,style)
                    Spacer(Modifier.height(8.dp))
                    MediaProgress(media,style,richMotion){message="Seek unavailable"}
                    Spacer(Modifier.height(8.dp))
                    PlaybackButtons(media,style,richMotion){ok->if(!ok)message="Control unavailable in this player"}
                    message?.let{Text(it,style=MaterialTheme.typography.labelSmall)}
                }
                val showArt=style!=MusicStyle.MINIMAL&&!immersive
                if(!compact&&panelWidth>=360.dp&&panelWidth>panelHeight*1.15f&&panelHeight<300.dp){
                    Row(Modifier.fillMaxSize().padding(8.dp).testTag("dedicated-landscape-player"),horizontalArrangement=Arrangement.spacedBy(10.dp),verticalAlignment=Alignment.CenterVertically){
                        if(style!=MusicStyle.MINIMAL){
                            Box(Modifier.weight(.40f).fillMaxHeight(),contentAlignment=Alignment.Center){
                                AlbumArtwork(media,style,false,Modifier.size(minOf(panelWidth*.36f,panelHeight-16.dp).coerceAtLeast(48.dp)))
                            }
                        }
                        Column(Modifier.weight(if(style==MusicStyle.MINIMAL)1f else .60f).fillMaxHeight(),verticalArrangement=Arrangement.Center){
                            Text(media.title.ifBlank{"Unknown track"},style=MaterialTheme.typography.titleMedium,maxLines=1,overflow=TextOverflow.Ellipsis)
                            if(panelHeight>=125.dp)Text(media.artist.ifBlank{media.appName},style=MaterialTheme.typography.labelMedium,maxLines=1,overflow=TextOverflow.Ellipsis)
                            if(panelHeight>=166.dp)MediaProgress(media,style,richMotion,showTimes=panelHeight>=210.dp){message="Seek unavailable"}
                            else if(panelHeight>=130.dp)CompactMediaProgress(media)
                            PlaybackButtons(media,style,richMotion,compactButtons=true){ok->if(!ok)message="Control unavailable"}
                            if(panelHeight>=210.dp)message?.let{Text(it,style=MaterialTheme.typography.labelSmall,maxLines=1,overflow=TextOverflow.Ellipsis)}
                        }
                    }
                }else if(compact&&panelHeight<100.dp&&panelWidth<310.dp){
                    Column(Modifier.fillMaxSize().padding(4.dp),verticalArrangement=Arrangement.Center){
                        Text(media.title.ifBlank{"Unknown track"},style=MaterialTheme.typography.labelLarge,maxLines=1,overflow=TextOverflow.Ellipsis)
                        PlaybackButtons(media,style,false,compactButtons=true){ok->if(!ok)message="Control unavailable"}
                    }
                }else if(compact&&panelHeight<100.dp){
                    Row(Modifier.fillMaxSize().padding(6.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)){
                        Column(Modifier.weight(.40f)){
                            Text(media.title.ifBlank{"Unknown track"},style=MaterialTheme.typography.labelLarge,maxLines=1,overflow=TextOverflow.Ellipsis)
                            Text(media.artist.ifBlank{media.appName},style=MaterialTheme.typography.labelSmall,maxLines=1,overflow=TextOverflow.Ellipsis)
                        }
                        Box(Modifier.weight(.60f)){PlaybackButtons(media,style,false,compactButtons=true){ok->if(!ok)message="Control unavailable"}}
                    }
                }else if(compact&&panelHeight>=150.dp&&panelWidth>=280.dp&&panelWidth>panelHeight*1.05f&&showArt){
                    Row(Modifier.fillMaxSize().padding(10.dp),horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically){
                        AlbumArtwork(media,style,false,Modifier.size(minOf(panelHeight-20.dp,panelWidth*.34f,176.dp)))
                        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)){
                            Text(media.title.ifBlank{"Unknown track"},style=MaterialTheme.typography.titleMedium,maxLines=1,overflow=TextOverflow.Ellipsis)
                            Text(media.artist.ifBlank{media.appName},style=MaterialTheme.typography.labelMedium,maxLines=1,overflow=TextOverflow.Ellipsis)
                            if(panelHeight>=174.dp)MediaProgress(media,style,richMotion,showTimes=panelHeight>=210.dp){message="Seek unavailable"}
                            else CompactMediaProgress(media)
                            PlaybackButtons(media,style,richMotion,compactButtons=true){ok->if(!ok)message="Control unavailable"}
                        }
                    }
                }else if(compact&&panelHeight<240.dp){
                    Column(Modifier.fillMaxSize().padding(8.dp),verticalArrangement=if(panelHeight>=180.dp)Arrangement.SpaceEvenly else Arrangement.Center){
                        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                            if(showArt&&panelHeight>=124.dp&&panelWidth>=150.dp)AlbumArtwork(media,style,false,Modifier.size(if(panelHeight>=145.dp)64.dp else 40.dp))
                            Column(Modifier.weight(1f)){
                                Text(media.title.ifBlank{"Unknown track"},style=MaterialTheme.typography.titleMedium,maxLines=1,overflow=TextOverflow.Ellipsis)
                                if(panelHeight>=100.dp)Text(media.artist.ifBlank{media.appName},style=MaterialTheme.typography.labelSmall,maxLines=1,overflow=TextOverflow.Ellipsis)
                            }
                        }
                        if(panelHeight>=145.dp)CompactMediaProgress(media)
                        PlaybackButtons(media,style,richMotion,compactButtons=true){ok->if(!ok)message="Control unavailable"}
                    }
                }else if(immersive&&!compact&&!showControls){
                    TextButton(onClick={showControls=true},modifier=Modifier.align(Alignment.BottomCenter).padding(16.dp)){Text("Show controls",color=Color.White)}
                }else if(!compact&&maxWidth>=440.dp&&showArt){
                    Row(Modifier.fillMaxSize().padding(18.dp),horizontalArrangement=Arrangement.spacedBy(16.dp),verticalAlignment=Alignment.CenterVertically){
                        Box(Modifier.weight(0.46f),contentAlignment=Alignment.Center){AlbumArtwork(media,style,richMotion,Modifier.size(minOf(panelWidth*.42f,panelHeight-36.dp).coerceAtLeast(48.dp)))}
                        Column(Modifier.weight(0.54f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.Center){controls()}
                    }
                }else{
                    Column(Modifier.fillMaxSize().padding(if(compact)12.dp else 20.dp).verticalScroll(rememberScrollState()),verticalArrangement=if(immersive)Arrangement.Bottom else Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally){
                        if(showArt){
                            val side=if(compact)minOf(panelWidth*0.84f,(panelHeight-140.dp).coerceAtLeast(48.dp),200.dp) else minOf(panelWidth*0.82f,panelHeight*0.48f,360.dp)
                            AlbumArtwork(media,style,richMotion,Modifier.size(side.coerceAtLeast(48.dp)))
                            Spacer(Modifier.height(8.dp))
                        }
                        controls()
                    }
                }
            }
            if(onStyleSettings!=null)FilledTonalIconButton(onClick=onStyleSettings,modifier=Modifier.align(Alignment.TopEnd).padding(4.dp).size(48.dp).semantics{contentDescription="Change music style"}){Text("⋯",style=MaterialTheme.typography.titleLarge)}
        }
    }
    }
}
@Composable private fun TrackDetails(media:MediaSnapshot,style:MusicStyle){
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(3.dp)){
        Text(media.appName.uppercase(),style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.primary,maxLines=1,overflow=TextOverflow.Ellipsis)
        if(style==MusicStyle.EXPRESSIVE&&LocalMotionBudget.current.level>=2){
            AnimatedContent(media.title.ifBlank{"Unknown track"},label="Track title"){title->Text(title,style=MaterialTheme.typography.titleLarge,maxLines=2,overflow=TextOverflow.Ellipsis)}
        }else Text(media.title.ifBlank{"Unknown track"},style=if(style==MusicStyle.MINIMAL||style==MusicStyle.IMMERSIVE)MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleLarge,maxLines=2,overflow=TextOverflow.Ellipsis)
        Text(media.artist.ifBlank{"Unknown artist"},style=MaterialTheme.typography.bodyMedium,maxLines=1,overflow=TextOverflow.Ellipsis)
    }
}
@Composable private fun AlbumArtwork(media:MediaSnapshot,style:MusicStyle,richMotion:Boolean,modifier:Modifier){
    val primary=MaterialTheme.colorScheme.primary
    val surface=MaterialTheme.colorScheme.primaryContainer
    val vinyl=style==MusicStyle.VINYL
    val spin=remember{Animatable(0f)}
    LaunchedEffect(vinyl,richMotion,media.playing){
        if(vinyl&&richMotion&&media.playing){
            while(true){
                spin.animateTo(spin.value+360f,animationSpec=tween(18000,easing=LinearEasing))
                spin.snapTo(spin.value%360f)
            }
        }
    }
    val shape=if(vinyl)CircleShape else RoundedCornerShape(if(style==MusicStyle.BENTO)16.dp else 28.dp)
    Box(modifier.clip(shape).background(surface),contentAlignment=Alignment.Center){
        val image=media.artwork
        ArtworkTransition(image,Modifier.fillMaxSize().graphicsLayer{rotationZ=if(vinyl)spin.value else 0f}.clip(shape).then(if(vinyl)Modifier else Modifier.artworkRefraction()),"Album artwork")
        if(vinyl){
            Canvas(Modifier.fillMaxSize()){
                repeat(6){i->drawCircle(primary.copy(alpha=0.28f),radius=size.minDimension*(0.48f-i*0.055f),style=Stroke(width=1.dp.toPx()))}
                drawCircle(surface,radius=size.minDimension*0.075f)
            }
        }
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
@Composable private fun rememberMediaTime(media:MediaSnapshot):Long{
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    var now by remember{mutableLongStateOf(SystemClock.elapsedRealtime())}
    LaunchedEffect(media.playing,media.clock,lifecycle){
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED){
            now=SystemClock.elapsedRealtime()
            while(media.playing&&(media.clock?.duration?:0)>0){delay(1000);now=SystemClock.elapsedRealtime()}
        }
    }
    return now
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun MediaProgress(media:MediaSnapshot,style:MusicStyle,richMotion:Boolean,showTimes:Boolean=true,onError:()->Unit){
    val now=rememberMediaTime(media)
    val clock=media.clock
    val duration=clock?.duration?:0L
    val position=clock?.positionAt(now)
    var dragging by remember(media.sessionRevision,media.packageName,media.title){mutableStateOf<Float?>(null)}
    val fraction=dragging?:if(duration>0&&position!=null)(position.toDouble()/duration).toFloat().coerceIn(0f,1f)else 0f
    if(duration>0&&position!=null){
        val interaction=remember{MutableInteractionSource()}
        val isDragged by interaction.collectIsDraggedAsState()
        val level=LocalMotionBudget.current.level
        val elastic by animateFloatAsState(if(isDragged&&level>=1)1f else 0f,animationSpec=motionSpec(),label="Seek elasticity")
        val enabled=media.supports(PlaybackState.ACTION_SEEK_TO)
        val primary=MaterialTheme.colorScheme.primary
        val muted=MaterialTheme.colorScheme.onSurface.copy(alpha=.22f)
        val wave=style==MusicStyle.PULSE||style==MusicStyle.EXPRESSIVE
        Slider(value=fraction,onValueChange={dragging=it},onValueChangeFinished={
            val target=dragging;dragging=null
            if(target!=null&&!MediaBridge.seek((target*duration).toLong(),media.sessionRevision))onError()
        },enabled=enabled,interactionSource=interaction,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),
            thumb={_->Box(Modifier.size(if(isDragged)18.dp else 14.dp).background(if(enabled)primary else muted,CircleShape))},
            track={sliderState->
                Canvas(Modifier.fillMaxWidth().height(20.dp)){
                    val f=sliderState.value.coerceIn(0f,1f)
                    val rtl=layoutDirection==LayoutDirection.Rtl
                    val path=Path()
                    fun x(t:Float)=if(rtl)size.width*(1f-t) else size.width*t
                    val amplitude=if(wave)2.dp.toPx() else 0f
                    for(i in 0..48){
                        val t=i/48f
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
@Composable private fun PlaybackButtons(media:MediaSnapshot,style:MusicStyle,richMotion:Boolean,compactButtons:Boolean=false,result:(Boolean)->Unit){
    val shape=if(style==MusicStyle.BENTO)RoundedCornerShape(18.dp)else CircleShape
    val radius by animateDpAsState(if(media.playing)16.dp else 32.dp,animationSpec=motionSpec(),label="Play pause shape")
    val canToggle=if(media.playing)media.supports(PlaybackState.ACTION_PAUSE)||media.supports(PlaybackState.ACTION_PLAY_PAUSE) else media.supports(PlaybackState.ACTION_PLAY)||media.supports(PlaybackState.ACTION_PLAY_PAUSE)
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp),verticalAlignment=Alignment.CenterVertically){
        FilledTonalButton(onClick={result(MediaBridge.previous(media.sessionRevision))},enabled=media.supports(PlaybackState.ACTION_SKIP_TO_PREVIOUS),shape=shape,contentPadding=PaddingValues(0.dp),modifier=Modifier.weight(1f).height(if(compactButtons)48.dp else 52.dp).semantics{contentDescription="Previous track"}){PlaybackGlyph(-1,false)}
        Button(onClick={result(MediaBridge.toggle(media.sessionRevision))},enabled=canToggle,shape=RoundedCornerShape(radius),contentPadding=PaddingValues(0.dp),modifier=Modifier.weight(if(compactButtons)1.10f else 1.35f).height(if(compactButtons)48.dp else 60.dp).semantics{contentDescription=if(media.playing)"Pause" else "Play"}){PlaybackGlyph(0,media.playing)}
        FilledTonalButton(onClick={result(MediaBridge.next(media.sessionRevision))},enabled=media.supports(PlaybackState.ACTION_SKIP_TO_NEXT),shape=shape,contentPadding=PaddingValues(0.dp),modifier=Modifier.weight(1f).height(if(compactButtons)48.dp else 52.dp).semantics{contentDescription="Next track"}){PlaybackGlyph(1,false)}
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
@Composable private fun PlaybackGlyph(direction:Int,playing:Boolean){
    val color=LocalContentColor.current
    Canvas(Modifier.size(24.dp)){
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
