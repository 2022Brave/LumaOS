package com.lumaos.launcher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumaos.launcher.MediaBridge
import com.lumaos.launcher.MediaSnapshot
import com.lumaos.launcher.core.Guidance
import com.lumaos.launcher.core.Fix

/** Native controls; instrument details are drawn once, never animated CRT effects. */
@Composable fun HomeScreen(media:MediaSnapshot,fix:Fix?,guidance:Guidance?,phoneConnected:Boolean,onSelect:(String)->Unit,modifier:Modifier=Modifier){
    val colors=MaterialTheme.colorScheme
    val retro=LocalRetro.current
    val tiles=remember{listOf(
        Triple("Navigation","Search & directions","Map"),
        Triple("Music","Now playing","Music"),
        Triple("Phone","Bluetooth & companion","Phone"),
        Triple("Cockpit","Map & instruments","Cockpit"),
        Triple("Saved places","Your destinations","Saved"),
        Triple("All apps","On this device","Apps")
    )}
    BoxWithConstraints(modifier.fillMaxSize().background(colors.background).padding(horizontal=12.dp,vertical=8.dp).testTag("home-screen")){
        val columns=if(maxWidth>=560.dp)3 else 2
        val tileHeight=maxOf(104.dp,((maxHeight-118.dp)/if(columns==3)2 else 3).coerceAtMost(170.dp))
        Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Row(Modifier.fillMaxWidth().heightIn(min=32.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                Text("LUMA / OS",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Black,modifier=Modifier.weight(1f))
                Text(if(phoneConnected)"PHONE LINKED" else "HOME",style=MaterialTheme.typography.labelMedium,color=colors.primary)
                Text(fix?.speedKmh?.let{"${it.toInt()} km/h"}?:"GPS —",style=MaterialTheme.typography.labelLarge,fontFamily=FontFamily.Monospace)
            }
            LazyVerticalGrid(columns=GridCells.Fixed(columns),modifier=Modifier.weight(1f),horizontalArrangement=Arrangement.spacedBy(10.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
                itemsIndexed(tiles,key={_,t->t.third}){index,tile->
                    val accent=when(index){0->colors.primary;1->if(LocalLumaDark.current)Color(0xffffc780) else Color(0xff744500);else->colors.secondary}
                    val fill=if(retro)colors.surfaceContainerLow else when(index){0->colors.primaryContainer;1->colors.tertiaryContainer;else->colors.surfaceContainerHigh}
                    val shape=if(retro)RoundedCornerShape(topStart=8.dp,topEnd=24.dp,bottomEnd=8.dp,bottomStart=24.dp)
                        else RoundedCornerShape(topStart=32.dp,topEnd=18.dp,bottomEnd=32.dp,bottomStart=18.dp)
                    Surface(onClick={onSelect(tile.third)},shape=shape,color=fill,contentColor=colors.onSurface,
                        modifier=Modifier.fillMaxWidth().height(tileHeight).testTag("home-${tile.third}").border(if(retro)1.dp else 0.dp,if(retro)colors.primary.copy(alpha=.55f) else Color.Transparent,shape)){
                        Column(Modifier.padding(horizontal=16.dp,vertical=10.dp),verticalArrangement=Arrangement.SpaceBetween){
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
                                HomeGlyph(tile.third,accent,Modifier.size(34.dp))
                                Text("0${index+1}",fontFamily=FontFamily.Monospace,style=MaterialTheme.typography.labelMedium,color=accent)
                            }
                            Column{
                                Text(tile.first,style=MaterialTheme.typography.titleLarge,maxLines=1,overflow=TextOverflow.Ellipsis)
                                if(tileHeight>=120.dp)Text(tile.second,style=MaterialTheme.typography.bodySmall,color=colors.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
            Surface(shape=RoundedCornerShape(20.dp),color=colors.surfaceContainerHigh,modifier=Modifier.fillMaxWidth().heightIn(min=62.dp)){
                Row(Modifier.padding(start=14.dp,end=6.dp,top=4.dp,bottom=4.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
                    Column(Modifier.weight(1f)){
                        Text(if(media.packageName!=null)media.title.ifBlank{"Now playing"} else guidance?.title?:"Ready when you are",style=MaterialTheme.typography.titleMedium,maxLines=1,overflow=TextOverflow.Ellipsis)
                        Text(if(media.packageName!=null)media.artist.ifBlank{media.appName} else "Choose navigation or connect your phone",style=MaterialTheme.typography.labelMedium,maxLines=1,overflow=TextOverflow.Ellipsis)
                    }
                    if(media.packageName!=null){
                        FilledTonalButton(onClick={MediaBridge.toggle(media.sessionRevision)},enabled=media.supports(if(media.playing)android.media.session.PlaybackState.ACTION_PAUSE else android.media.session.PlaybackState.ACTION_PLAY),modifier=Modifier.heightIn(min=52.dp)){Text(if(media.playing)"Pause" else "Play")}
                    }
                    FilledTonalButton(onClick={onSelect("Settings")},modifier=Modifier.heightIn(min=52.dp)){Text("Settings")}
                }
            }
        }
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
