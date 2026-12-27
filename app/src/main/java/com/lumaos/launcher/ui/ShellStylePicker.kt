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
            val shape=instrumentShape(0,retro)
            Surface(modifier.heightIn(min=112.dp).clip(shape).testTag("shell-style-${style.name}")
                .selectable(active,role=Role.RadioButton,onClick={onSelect(style)}),shape=shape,
                color=colors.surface,border=BorderStroke(if(active)2.dp else 1.dp,if(active)colors.primary else colors.outlineVariant)){
                Row(Modifier.padding(12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
                    Column(Modifier.width(88.dp).height(60.dp).clip(shape).background(colors.background).padding(5.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
                        repeat(2){row->Row(Modifier.weight(1f).fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                            repeat(3){col->
                                val index=row*3+col
                                val tone=instrumentTone(index,retro)
                                val sample=instrumentShape(index,retro)
                                Box(Modifier.weight(1f).fillMaxHeight().clip(sample).background(tone.fill).border(1.dp,tone.edge,sample))
                            }
                        }}
                    }
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)){
                        Text(style.label,style=MaterialTheme.typography.titleMedium)
                        Text(if(retro)"Instrument outlines · mono labels" else if(style==ShellStyle.GLASS)"Translucent layers · bright accents" else "Tonal colour · expressive shapes",style=MaterialTheme.typography.bodySmall,color=colors.onSurfaceVariant)
                    }
                    if(active)Text("✓",color=colors.primary,style=MaterialTheme.typography.titleLarge)
                }
            }
        }
        if(wide)Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){ShellStyle.entries.forEach{tile(it,Modifier.weight(1f))}}
        else Column(verticalArrangement=Arrangement.spacedBy(8.dp)){ShellStyle.entries.forEach{tile(it,Modifier.fillMaxWidth())}}
    }
}
