package com.lumaos.launcher.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/** Tap a preview to switch the whole native shell; palette and style remain independent. */
@Composable internal fun ShellStylePicker(selected:ShellStyle,onSelect:(ShellStyle)->Unit){
    val colors=MaterialTheme.colorScheme
    BoxWithConstraints(Modifier.fillMaxWidth().selectableGroup()){
        val wide=maxWidth>=840.dp
        val tile:@Composable (ShellStyle,Modifier)->Unit={style,modifier->
            val retro=style==ShellStyle.RETRO
            val active=selected==style
            val shape=when(style){ShellStyle.RETRO->CutCornerShape(8.dp);ShellStyle.EXPRESSIVE->instrumentShape(0,false);ShellStyle.GLASS->RoundedCornerShape(20.dp)}
            Surface(modifier.heightIn(min=112.dp).clip(shape).testTag("shell-style-${style.name}")
                .selectable(active,role=Role.RadioButton,onClick={onSelect(style)}),shape=shape,
                color=colors.surface,border=BorderStroke(if(active)2.dp else 1.dp,if(active)colors.primary else colors.outlineVariant)){
                Row(Modifier.padding(12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
                    Column(Modifier.width(88.dp).height(60.dp).clip(shape).background(colors.background).padding(5.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
                        repeat(2){row->Row(Modifier.weight(1f).fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                            repeat(3){col->
                                val index=row*3+col
                                val accent=listOf(colors.primary,Color(0xff39a9ff),Color(0xffce7aff),Color(0xff00d9ec),Color(0xffffbc4b),Color(0xffff8050))[index]
                                val sample=if(style==ShellStyle.GLASS)RoundedCornerShape(5.dp)else instrumentShape(index,retro)
                                val fill=when(style){ShellStyle.RETRO->Brush.verticalGradient(listOf(colors.surface,colors.background));ShellStyle.EXPRESSIVE->Brush.verticalGradient(listOf(accent,accent));ShellStyle.GLASS->Brush.verticalGradient(listOf(lerp(Color(0xff101923),accent,.55f),Color(0xff071019)))}
                                Box(Modifier.weight(1f).fillMaxHeight().clip(sample).background(fill).then(if(style==ShellStyle.EXPRESSIVE)Modifier else Modifier.border(1.dp,if(retro)colors.primary else accent,sample)))
                            }
                        }}
                    }
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)){
                        Text(style.label,style=MaterialTheme.typography.titleMedium)
                        Text(if(retro)"Digital instruments · segmented progress" else if(style==ShellStyle.GLASS)"Floating glass · split media console" else "Asymmetric hero tiles · saturated colour",style=MaterialTheme.typography.bodySmall,color=colors.onSurfaceVariant)
                    }
                    if(active)Text("✓",color=colors.primary,style=MaterialTheme.typography.titleLarge)
                }
            }
        }
        if(wide)Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){ShellStyle.entries.forEach{tile(it,Modifier.weight(1f))}}
        else Column(verticalArrangement=Arrangement.spacedBy(8.dp)){ShellStyle.entries.forEach{tile(it,Modifier.fillMaxWidth())}}
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun AmbientColorPicker(selected:Int,enabled:Boolean,onSelect:(Int)->Unit){
    FlowRow(Modifier.fillMaxWidth().selectableGroup(),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
        // Keep a previously selected legacy accent visible without offering brand-specific options.
        (ambientPaletteIndices+selected).distinct().forEach{index->
            val p=palettes[index]
            val active=index==selected
            Surface(modifier=Modifier.heightIn(min=52.dp).clip(RoundedCornerShape(24.dp))
                .testTag("palette-$index").selectable(active,enabled=enabled,role=Role.RadioButton,onClick={onSelect(index)}),
                color=MaterialTheme.colorScheme.surfaceContainerHigh,border=if(active)BorderStroke(2.dp,MaterialTheme.colorScheme.primary)else null,shape=RoundedCornerShape(24.dp)){
                Row(Modifier.padding(horizontal=12.dp,vertical=8.dp),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically){
                    Box(Modifier.size(24.dp).background(Color(p.accent),CircleShape))
                    Text(ambientPaletteName(index),style=MaterialTheme.typography.labelLarge)
                    if(active)Text("✓",color=MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}
