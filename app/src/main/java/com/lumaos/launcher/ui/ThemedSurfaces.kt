package com.lumaos.launcher.ui

import android.os.SystemClock
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumaos.launcher.MediaSnapshot
import com.lumaos.launcher.ui.design.LumaAction
import com.lumaos.launcher.ui.design.ArtworkGlassStage
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/** Cached optical finish. The focus indicator and content remain sharp; no
 * animated blur or framebuffer allocation, including on the head unit. */
internal fun Modifier.waterDropFinish(accent:Color,strength:Float)=drawWithCache{
    val amount=strength.takeIf{it.isFinite()}?.coerceIn(0f,1f)?:0f
    val width=size.width.coerceAtLeast(1f);val height=size.height.coerceAtLeast(1f)
    // Local white specular highlights rather than flooding the whole pane with haze.
    // These cached brushes are also the lightweight API 28 material.
    val light=Brush.radialGradient(listOf(Color.White.copy(alpha=.075f*amount),Color.Transparent),
        center=Offset(width*.17f,0f),radius=maxOf(width*.44f,height*.40f))
    val edge=Brush.radialGradient(listOf(Color.White.copy(alpha=.045f*amount),Color.Transparent),
        center=Offset(width,height),radius=maxOf(width*.37f,height*.42f))
    val sheen=Brush.verticalGradient(listOf(Color.White.copy(alpha=.085f*amount),Color.Transparent),
        endY=(height*.09f).coerceIn(1f,12.dp.toPx().coerceAtLeast(1f)))
    onDrawBehind{drawRect(light);drawRect(edge);drawRect(sheen)}
}

/** Distinct screen geometry by theme; all controls retain the same actions and accessibility. */
@OptIn(ExperimentalFoundationApi::class)
@Composable internal fun ThemedHomeTile(style:ShellStyle,page:String,label:String,detail:String,accent:Color,index:Int,height:Dp,onClick:()->Unit,onEdit:()->Unit){
    val c=MaterialTheme.colorScheme
    val retro=style==ShellStyle.RETRO
    val glass=style==ShellStyle.GLASS
    val shape=when(style){ShellStyle.RETRO->CutCornerShape(4.dp);ShellStyle.EXPRESSIVE->instrumentShape(index,false);ShellStyle.GLASS->RoundedCornerShape(28.dp)}
    // The first shortcut is the user-arranged primary action, not six equal accent tiles.
    val hero=index==0&&style==ShellStyle.EXPRESSIVE
    val bright=if(hero)c.primary else if(index%2==0)c.surfaceContainerHigh else c.surfaceContainer
    val ink=when {retro->c.primary;glass->c.onSurface;hero->c.onPrimary;else->c.onSurface}
    val fill=when(style){
        ShellStyle.RETRO->Brush.verticalGradient(listOf(c.surfaceContainerLowest,c.surfaceContainerLowest))
        ShellStyle.EXPRESSIVE->Brush.verticalGradient(listOf(bright,bright))
        ShellStyle.GLASS->Brush.verticalGradient(listOf(Color.Transparent,Color.Transparent))
    }
    val rim=Brush.verticalGradient(listOf(c.onSurface.copy(alpha=.55f),c.onSurface.copy(alpha=.18f),Color.Transparent,c.onSurface.copy(alpha=.28f)))
    val interaction=remember{MutableInteractionSource()}
    val pressed by interaction.collectIsPressedAsState()
    val target=if(pressed)1f else 0f
    val press=if(interactionMotionAllowed())animateFloatAsState(target,feedbackSpec(pressed),label="Shortcut press").value else target
    Box(Modifier.fillMaxWidth().height(height).clip(shape).background(fill)
        .drawWithCache{
            onDrawBehind{
                if(retro)drawLine(c.primary.copy(alpha=.35f),Offset(0f,size.height-1.dp.toPx()),Offset(size.width,size.height-1.dp.toPx()),1.dp.toPx())
                if(press>0f)drawRect(ink.copy(alpha=.12f*press.coerceIn(0f,1f)))
            }
        }
        .combinedClickable(interactionSource=interaction,indication=null,role=Role.Button,onClick=onClick,onLongClick=onEdit,onLongClickLabel="Customize Home")
        .testTag("home-$page").semantics{contentDescription=page}){
        if(retro){
            BoxWithConstraints(Modifier.fillMaxSize().padding(8.dp)){
                if(maxWidth<180.dp){
                    Column(Modifier.fillMaxSize(),horizontalAlignment=Alignment.CenterHorizontally,
                        verticalArrangement=Arrangement.spacedBy(6.dp,Alignment.CenterVertically)){
                        V4Glyph(page,Modifier.size(if(height>=112.dp)38.dp else 30.dp),ink)
                        Text(label.uppercase(),fontFamily=LumaMono,style=MaterialTheme.typography.labelLarge,color=ink,maxLines=1,overflow=TextOverflow.Ellipsis)
                    }
                }else Row(Modifier.fillMaxSize(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    V4Glyph(page,Modifier.size(if(height>=100.dp)44.dp else 32.dp),ink)
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)){
                        Text(label.uppercase(),fontFamily=LumaMono,style=MaterialTheme.typography.titleMedium,color=ink,maxLines=1,overflow=TextOverflow.Ellipsis)
                        if(height>=88.dp)Text(detail,style=MaterialTheme.typography.bodySmall,color=c.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis)
                    }
                }
            }
            // A VFD key bank uses functional dividers rather than individual dashboard cards.
        }else if(glass){
            BoxWithConstraints(Modifier.fillMaxSize().padding(8.dp)){
                val vertical=maxWidth>=120.dp&&height>=80.dp
                val orb=if(vertical)minOf(56.dp,height*.49f) else if(height>=104.dp)56.dp else 40.dp
                val icon:@Composable ()->Unit={
                    Box(Modifier.size(orb).clip(CircleShape)
                        .background(Brush.radialGradient(listOf(c.onSurface.copy(alpha=.16f),c.surface.copy(alpha=.38f))))
                        .waterDropFinish(accent,LocalV4Glow.current).border(1.dp,rim,CircleShape),contentAlignment=Alignment.Center){
                        V4Glyph(page,Modifier.size(if(orb>=48.dp)30.dp else 24.dp),c.primary)
                    }
                }
                if(vertical){
                    Column(Modifier.fillMaxSize(),horizontalAlignment=Alignment.CenterHorizontally,
                        verticalArrangement=Arrangement.spacedBy(4.dp,Alignment.CenterVertically)){
                        icon()
                        Text(label,style=MaterialTheme.typography.titleMedium,color=ink,maxLines=1,overflow=TextOverflow.Ellipsis)
                        if(height>=132.dp)Text(detail,style=MaterialTheme.typography.bodySmall,color=c.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis)
                    }
                }else Row(Modifier.fillMaxSize(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    icon()
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)){
                        Text(label,style=MaterialTheme.typography.titleMedium,color=ink,maxLines=1,overflow=TextOverflow.Ellipsis)
                        if(height>=88.dp)Text(detail,style=MaterialTheme.typography.bodySmall,color=c.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis)
                    }
                }
            }
        }else{
            BoxWithConstraints(Modifier.fillMaxSize().padding(8.dp)){
                // Capture BoxWithConstraintsScope before entering the nested Row/Column DSL scopes.
                val tileWidth=maxWidth
                // Solid, sculpted icon wells distinguish Expressive from the retro stencil and glass orb.
                val well=when(index%3){
                    0->RoundedCornerShape(topStart=24.dp,topEnd=10.dp,bottomStart=10.dp,bottomEnd=24.dp)
                    1->RoundedCornerShape(topStart=10.dp,topEnd=24.dp,bottomStart=24.dp,bottomEnd=10.dp)
                    else->RoundedCornerShape(18.dp)
                }
                val icon:@Composable (Dp)->Unit={dimension->
                    Box(Modifier.size(dimension).clip(well)
                         .background(if(hero)ink.copy(alpha=.15f) else c.primaryContainer),contentAlignment=Alignment.Center){
                        V4Glyph(page,Modifier.size(dimension*.62f),if(hero)ink else c.onPrimaryContainer)
                    }
                }
                if(tileWidth>=216.dp||height<112.dp){
                    Row(Modifier.fillMaxSize(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        icon(if(height>=112.dp&&tileWidth>=216.dp)64.dp else if(height>=96.dp&&tileWidth>=160.dp)48.dp else 32.dp)
                        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)){
                            Text(label,style=if(hero)MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,color=ink,maxLines=1,overflow=TextOverflow.Ellipsis)
                            if(height>=88.dp)Text(detail,style=MaterialTheme.typography.bodySmall,color=ink,maxLines=1,overflow=TextOverflow.Ellipsis)
                        }
                    }
                }else Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally){
                    icon((height*.40f).coerceIn(40.dp,60.dp).coerceAtMost(tileWidth))
                    Spacer(Modifier.height(8.dp))
                    Text(label,style=MaterialTheme.typography.titleMedium,color=ink,maxLines=1,overflow=TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable internal fun ThemedArtwork(media:MediaSnapshot,style:ShellStyle,modifier:Modifier=Modifier,refract:Boolean=true){
    val c=MaterialTheme.colorScheme
    val shape=when(style){ShellStyle.RETRO->CutCornerShape(6.dp);ShellStyle.EXPRESSIVE->RoundedCornerShape(topStart=36.dp,topEnd=12.dp,bottomStart=12.dp,bottomEnd=36.dp);ShellStyle.GLASS->RoundedCornerShape(32.dp)}
    val rim=Brush.verticalGradient(listOf(c.onSurface.copy(alpha=.6f),Color.Transparent,c.primary.copy(alpha=.5f)))
    // Animate only an owned artwork layer on track change, no crossfade bitmap pair or changing touch bounds.
    val artworkAlpha=remember{Animatable(1f)}
    val artworkMotion=decorativeMotionAllowed()&&media.artwork!=null
    LaunchedEffect(media.trackRevision,artworkMotion){
        if(artworkMotion){
            artworkAlpha.snapTo(.84f)
            artworkAlpha.animateTo(1f,tween(if(style==ShellStyle.GLASS)300 else 210,easing=LumaContinuityEasing))
        }else artworkAlpha.snapTo(1f)
    }
    Box(modifier.clip(shape).background(Brush.linearGradient(if(style==ShellStyle.GLASS)listOf(c.surfaceContainerHigh,c.background)else listOf(c.primaryContainer,c.surface))).then(if(style==ShellStyle.GLASS)Modifier.waterDropFinish(c.primary,LocalV4Glow.current).border(1.dp,rim,shape)else Modifier),contentAlignment=Alignment.Center){
        if(media.artwork!=null){
            Image(media.artwork.asImageBitmap(),"Album artwork",Modifier.fillMaxSize().graphicsLayer{alpha=artworkAlpha.value}.then(if(style==ShellStyle.GLASS&&refract)Modifier.artworkRefraction(glassMusic=true)else Modifier),contentScale=ContentScale.Crop)
        }else V4Glyph("Music",Modifier.size(56.dp),c.primary)
    }
}

/** VFD's media strip is a single receiver readout, not another launcher card. */
@Composable internal fun RetroHomeMedia(media:MediaSnapshot,onMusic:()->Unit,modifier:Modifier=Modifier,wide:Boolean){
    val c=MaterialTheme.colorScheme
    val clock=media.clock
    val position by produceState(initialValue=clock?.positionAt(SystemClock.elapsedRealtime()),key1=clock,key2=media.playing){
        if(clock!=null){value=clock.positionAt(SystemClock.elapsedRealtime());if(media.playing)while(true){delay(1000);value=clock.positionAt(SystemClock.elapsedRealtime())}}
    }
    val readout:@Composable (Modifier)->Unit={m->
        Column(m.heightIn(min=48.dp).clickable(onClick=onMusic),verticalArrangement=Arrangement.spacedBy(2.dp)){
            Text(media.title.ifBlank{"NO AUDIO"},fontFamily=LumaMono,color=c.primary,style=MaterialTheme.typography.titleMedium,maxLines=1,overflow=TextOverflow.Ellipsis)
            Text(media.artist.ifBlank{"Open music"},fontFamily=LumaMono,color=c.onSurfaceVariant,style=MaterialTheme.typography.labelSmall,maxLines=1,overflow=TextOverflow.Ellipsis)
            if(clock!=null&&clock.duration>0&&position!=null)ThemedMediaProgress(position!!.toFloat()/clock.duration,ShellStyle.RETRO,c.primary)
        }
    }
    val transport:@Composable (Modifier)->Unit={m->
        if(media.packageName!=null)V4Playback(media,m,large=true)
        else LumaAction("Open music",onMusic,m,primary=true)
    }
    Column(modifier.background(c.surfaceContainerLowest).padding(8.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
        HorizontalDivider(color=c.primary.copy(alpha=.5f))
        if(wide)Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
            readout(Modifier.weight(1f));transport(Modifier.width(244.dp))
        }else{
            readout(Modifier.fillMaxWidth())
            transport(Modifier.fillMaxWidth())
        }
    }
}

@Composable internal fun GlassHomeMedia(media:MediaSnapshot,onMusic:()->Unit,modifier:Modifier=Modifier){
    val c=MaterialTheme.colorScheme
    ArtworkGlassStage(media.artwork,modifier.testTag("glass-home-media").clip(RoundedCornerShape(32.dp)).background(c.surface)){
        // Actual album art is the hero; controls are a single optical console laid over it.
        ThemedArtwork(media,ShellStyle.GLASS,Modifier.matchParentSize().clickable(onClick=onMusic),refract=false)
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color.Transparent,Color.Black.copy(alpha=.75f)))))
        V4Glass(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(8.dp)){
            Column(Modifier.fillMaxWidth().padding(8.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
                Column(Modifier.fillMaxWidth().clickable(onClick=onMusic)){
                    Text(media.title.ifBlank{"No audio playing"},style=MaterialTheme.typography.titleLarge,maxLines=1,overflow=TextOverflow.Ellipsis)
                    Text(media.artist.ifBlank{if(media.fromPhone)"Phone audio" else media.appName.ifBlank{"Open music"}},style=MaterialTheme.typography.bodySmall,color=c.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis)
                }
                val clock=media.clock
                val position by produceState(initialValue=clock?.positionAt(SystemClock.elapsedRealtime()),key1=clock,key2=media.playing){
                    if(clock!=null){value=clock.positionAt(SystemClock.elapsedRealtime());if(media.playing)while(true){delay(1000);value=clock.positionAt(SystemClock.elapsedRealtime())}}
                }
                if(clock!=null&&clock.duration>0&&position!=null)key(media.trackRevision){ThemedMediaProgress(position!!.toFloat()/clock.duration,ShellStyle.GLASS,c.primary,animateProgress=true)}
                if(media.packageName!=null)V4Playback(media,Modifier.fillMaxWidth(),large=true)
                else LumaAction("Open music",onMusic,Modifier.fillMaxWidth(),primary=true)
            }
        }
    }
}

/** A media progress visualization, never a fake audio spectrum. Actual seeking remains separate. */
@Composable internal fun ThemedMediaProgress(progress:Float,style:ShellStyle,accent:Color,animateProgress:Boolean=false){
    val c=MaterialTheme.colorScheme
    val fraction=progress.takeIf{it.isFinite()}?.coerceIn(0f,1f)?:0f
    val color=if(style==ShellStyle.RETRO)c.primary else accent
    // Draw-only interpolation, accessibility and seeking always use the actual clock.
    val displayed=if(animateProgress&&style!=ShellStyle.RETRO&&interactionMotionAllowed())animateFloatAsState(fraction,tween(if(style==ShellStyle.GLASS)300 else 190,easing=LumaContinuityEasing),label="Playback progress").value.coerceIn(0f,1f)else fraction
    Canvas(Modifier.fillMaxWidth().height(if(style==ShellStyle.EXPRESSIVE)18.dp else 12.dp).semantics{progressBarRangeInfo=ProgressBarRangeInfo(fraction,0f..1f)}){
        val y=size.height/2
        when(style){
            ShellStyle.RETRO->{
                val gap=2.dp.toPx();val count=36;val w=(size.width-gap*(count-1))/count
                if(w>0)repeat(count){i->drawRect(if((i+1f)/count<=fraction)color else c.outlineVariant,Offset(i*(w+gap),0f),Size(w,size.height))}
            }
            ShellStyle.EXPRESSIVE->{
                drawLine(c.outlineVariant,Offset(0f,y),Offset(size.width,y),4.dp.toPx(),StrokeCap.Round)
                val p=Path().apply{moveTo(0f,y)}
                val end=size.width*displayed
                val steps=(end/3.dp.toPx()).roundToInt().coerceAtLeast(1)
                repeat(steps){i->val x=end*(i+1)/steps;p.lineTo(x,y+kotlin.math.sin(x/10.dp.toPx())*size.height*.24f)}
                if(end>0)drawPath(p,color,style=Stroke(4.dp.toPx(),cap=StrokeCap.Round))
                drawCircle(color,4.dp.toPx(),Offset(end.coerceIn(4.dp.toPx(),maxOf(4.dp.toPx(),size.width-4.dp.toPx())),y))
            }
            ShellStyle.GLASS->{
                drawLine(c.outlineVariant,Offset(0f,y),Offset(size.width,y),4.dp.toPx(),StrokeCap.Round)
                drawLine(color.copy(alpha=.25f),Offset(0f,y),Offset(size.width*displayed,y),8.dp.toPx(),StrokeCap.Round)
                drawLine(color,Offset(0f,y),Offset(size.width*displayed,y),4.dp.toPx(),StrokeCap.Round)
                drawCircle(Brush.radialGradient(listOf(Color.White,color),Offset(size.width*displayed,y),6.dp.toPx()),6.dp.toPx(),Offset(size.width*displayed,y))
            }
        }
    }
}

@Composable internal fun RetroSpeedReadout(value:Float?,maximum:Float,label:String,modifier:Modifier=Modifier){
    val c=MaterialTheme.colorScheme
    BoxWithConstraints(modifier,contentAlignment=Alignment.Center){
        val fontSize=minOf(maxWidth.value*.27f,maxHeight.value*.46f).coerceIn(24f,76f).sp
        val showBar=maxHeight>=100.dp
        Column(Modifier.fillMaxWidth().padding(8.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(4.dp)){
            Text(value?.roundToInt()?.toString()?.padStart(3,'0')?:"—",fontFamily=LumaMono,fontSize=fontSize,lineHeight=fontSize,color=c.primary,fontWeight=FontWeight.Bold,maxLines=1)
            Text(label.uppercase(),fontFamily=LumaMono,style=MaterialTheme.typography.labelMedium,maxLines=1)
            if(showBar&&value!=null&&maximum>0)ThemedMediaProgress(value/maximum,ShellStyle.RETRO,c.primary)
        }
    }
}
