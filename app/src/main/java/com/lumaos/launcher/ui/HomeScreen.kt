package com.lumaos.launcher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lumaos.launcher.MediaBridge
import com.lumaos.launcher.MediaSnapshot
import com.lumaos.launcher.core.Guidance
import com.lumaos.launcher.core.Fix

/** All entry points remain available; the grid scrolls only when the window cannot fit three/two rows. */
@Composable fun HomeScreen(media:MediaSnapshot,fix:Fix?,guidance:Guidance?,phoneConnected:Boolean,onSelect:(String)->Unit,modifier:Modifier=Modifier,nativeInstruction:String?=null){
    val colors=MaterialTheme.colorScheme
    val retro=LocalRetro.current
    val tiles=remember{listOf("Navigation" to "Map","Music" to "Music","Phone" to "Phone","Cockpit" to "Cockpit","Saved places" to "Saved","All apps" to "Apps")}
    val clock by produceState(initialValue=homeClock()){
        while(true){value=homeClock();kotlinx.coroutines.delay(15000)}
    }
    val playing=media.packageName!=null
    val direction=guidance?.title?.takeIf{it.isNotBlank()}?:nativeInstruction
    BoxWithConstraints(modifier.fillMaxSize().background(colors.background).padding(horizontal=12.dp,vertical=8.dp).testTag("home-screen")){
        val columns=if(maxWidth>=540.dp)3 else 2
        val rows=(tiles.size+columns-1)/columns
        val roomy=maxWidth>=520.dp
        Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Row(Modifier.fillMaxWidth().heightIn(min=34.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(9.dp)){
                Text("LumaOS",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f),maxLines=1)
                if(roomy||phoneConnected)Text(if(phoneConnected)"Phone linked" else "Phone offline",style=MaterialTheme.typography.labelMedium,color=if(phoneConnected)colors.primary else colors.onSurfaceVariant,maxLines=1)
                Text(fix?.speedKmh?.let{"${it.toInt()} km/h"}?:"GPS —",style=MaterialTheme.typography.labelLarge,fontFamily=FontFamily.Monospace,maxLines=1)
                Text(clock,style=MaterialTheme.typography.labelLarge,maxLines=1)
            }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()){
                val tileHeight=maxOf(100.dp,(maxHeight-10.dp*(rows-1))/rows)
                LazyVerticalGrid(columns=GridCells.Fixed(columns),modifier=Modifier.fillMaxSize().testTag("home-grid"),horizontalArrangement=Arrangement.spacedBy(10.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
                    itemsIndexed(tiles,key={_,t->t.second}){index,tile->
                        val detail=when(tile.second){
                            "Map"->direction?:"Find destination"
                            "Music"->if(playing)media.title.ifBlank{"Now playing"} else "Play audio"
                            "Phone"->if(phoneConnected)"Companion connected" else "Connect phone"
                            "Cockpit"->"Map & instruments"
                            "Saved"->"Your destinations"
                            else->"Installed apps"
                        }
                        val tone=instrumentTone(index,retro)
                        val shape=instrumentShape(index,retro)
                        Surface(onClick={onSelect(tile.second)},shape=shape,color=tone.fill,contentColor=tone.ink,
                            border=androidx.compose.foundation.BorderStroke(if(retro)1.5.dp else 1.dp,tone.edge),
                            modifier=Modifier.fillMaxWidth().height(tileHeight).testTag("home-${tile.second}")){
                            if(tileHeight<126.dp){
                                Row(Modifier.fillMaxSize().padding(horizontal=12.dp,vertical=8.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                                    HomeGlyph(tile.second,tone.glyph,Modifier.size(if(roomy)40.dp else 32.dp))
                                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)){
                                        Text(tile.first,style=MaterialTheme.typography.titleLarge,maxLines=2,overflow=TextOverflow.Ellipsis)
                                        Text(detail,style=MaterialTheme.typography.labelMedium,maxLines=2,overflow=TextOverflow.Ellipsis)
                                    }
                                }
                            }else{
                                Column(Modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.SpaceBetween){
                                    HomeGlyph(tile.second,tone.glyph,Modifier.size(46.dp))
                                    Column(verticalArrangement=Arrangement.spacedBy(5.dp)){
                                        Text(tile.first,style=MaterialTheme.typography.headlineSmall,maxLines=2,overflow=TextOverflow.Ellipsis)
                                        Text(detail,style=MaterialTheme.typography.labelLarge,maxLines=2,overflow=TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Surface(shape=MaterialTheme.shapes.medium,color=colors.surfaceContainerHigh,border=if(retro)androidx.compose.foundation.BorderStroke(1.dp,colors.outline) else null,modifier=Modifier.fillMaxWidth().heightIn(min=62.dp)){
                Row(Modifier.padding(start=12.dp,end=6.dp,top=4.dp,bottom=4.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
                    Column(Modifier.weight(1f)){
                        Text(if(playing)media.title.ifBlank{"Now playing"} else "No audio playing",style=MaterialTheme.typography.titleMedium,maxLines=1,overflow=TextOverflow.Ellipsis)
                        Text(if(playing)media.artist.ifBlank{media.appName} else "Music",style=MaterialTheme.typography.labelMedium,color=colors.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis)
                    }
                    if(playing){
                        if(roomy)HomeTransport("Previous track",-1,false,media.supports(android.media.session.PlaybackState.ACTION_SKIP_TO_PREVIOUS)){MediaBridge.previous(media.sessionRevision)}
                        HomeTransport(if(media.playing)"Pause" else "Play",0,media.playing,media.supports(if(media.playing)android.media.session.PlaybackState.ACTION_PAUSE else android.media.session.PlaybackState.ACTION_PLAY)||media.supports(android.media.session.PlaybackState.ACTION_PLAY_PAUSE)){MediaBridge.toggle(media.sessionRevision)}
                        if(roomy)HomeTransport("Next track",1,false,media.supports(android.media.session.PlaybackState.ACTION_SKIP_TO_NEXT)){MediaBridge.next(media.sessionRevision)}
                    }else if(roomy)FilledTonalButton(onClick={onSelect("Music")},modifier=Modifier.heightIn(min=52.dp)){Text("Music")}
                    FilledTonalButton(onClick={onSelect("Settings")},modifier=Modifier.heightIn(min=52.dp).testTag("home-Settings")){Text("Settings")}
                }
            }
        }
    }
}
private fun homeClock()=java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(java.util.Date())
@Composable private fun HomeTransport(label:String,direction:Int,playing:Boolean,enabled:Boolean,onClick:()->Unit){
    FilledTonalIconButton(onClick=onClick,enabled=enabled,modifier=Modifier.size(52.dp).semantics{contentDescription=label}){
        PlaybackGlyph(direction,playing)
    }
}

@Composable private fun HomeGlyph(page:String,color:Color,modifier:Modifier){
    Canvas(modifier){
        val w=size.width;val h=size.height;val sw=2.3.dp.toPx()
        fun line(a:Float,b:Float,c:Float,d:Float)=drawLine(color,Offset(w*a,h*b),Offset(w*c,h*d),sw)
        fun path(vararg xy:Float){val p=androidx.compose.ui.graphics.Path();p.moveTo(xy[0]*w,xy[1]*h);for(i in 2 until xy.size step 2)p.lineTo(xy[i]*w,xy[i+1]*h);drawPath(p,color,style=Stroke(sw))}
        when(page){
            "Map"->path(.5f,.08f,.86f,.88f,.5f,.68f,.14f,.88f,.5f,.08f)
            "Music"->{line(.4f,.18f,.4f,.78f);line(.4f,.18f,.83f,.1f);line(.83f,.1f,.83f,.68f);drawCircle(color,w*.13f,Offset(w*.28f,h*.78f));drawCircle(color,w*.13f,Offset(w*.71f,h*.68f))}
            "Phone"->{path(.22f,.1f,.42f,.1f,.45f,.3f,.33f,.42f,.58f,.67f,.7f,.55f,.9f,.58f,.9f,.78f,.75f,.9f,.51f,.78f,.22f,.49f,.1f,.25f,.22f,.1f)}
            "Cockpit"->{drawArc(color,140f,260f,false,Offset(w*.08f,h*.08f),androidx.compose.ui.geometry.Size(w*.84f,h*.84f),style=Stroke(sw));line(.5f,.56f,.73f,.25f)}
            "Saved"->path(.23f,.1f,.77f,.1f,.77f,.91f,.5f,.71f,.23f,.91f,.23f,.1f)
            else->for(y in 0..1)for(x in 0..1)drawRoundRect(color,Offset(w*(.1f+x*.47f),h*(.1f+y*.47f)),androidx.compose.ui.geometry.Size(w*.31f,h*.31f),androidx.compose.ui.geometry.CornerRadius(w*.06f),style=Stroke(sw))
        }
    }
}
