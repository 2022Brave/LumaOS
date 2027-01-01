package com.lumaos.launcher.ui
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.testTag
import com.lumaos.launcher.ui.design.*

enum class SettingsSection(val title:String,val description:String,val glyph:String){
    APPEARANCE("Appearance","Theme, ambient colours and display mode","◈"),
    COCKPIT("Cockpit","Layout, speed display and dashboard","▦"),
    NAVIGATION("Navigation","Google Maps, Places and Navigation","↗"),
    MUSIC("Music","Player styles and motion","♪"),
    CONNECTIVITY("Connectivity","Phone link, Bluetooth audio and factory apps","⌁"),
    PERFORMANCE("Performance","Refresh rate, motion and startup","◴"),
    PERMISSIONS("Permissions","Location, notification and launcher access","◇"),
    UPDATE("Software update","Signed releases and downloads","↓"),
    ADVANCED("Advanced","Frame timing, energy and project information","⋯")
}
@Composable fun SettingsSectionTile(section:SettingsSection,onClick:()->Unit)=SettingsSectionTile(section,Modifier,onClick)
@Composable fun SettingsSectionTile(section:SettingsSection,modifier:Modifier,onClick:()->Unit){
    val t=lumaTokens()
    val c=t.colors.scheme
    val target=modifier.fillMaxWidth().testTag("settings-section-${section.name}").clickable(onClick=onClick)
    val content:@Composable ()->Unit={
        Row(Modifier.fillMaxWidth().heightIn(min=64.dp).padding(horizontal=if(t.materials.kind==MaterialKind.GLASS)8.dp else 12.dp,vertical=8.dp),horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically){
            val colors=MaterialTheme.colorScheme
            val tokens=lumaTokens()
            val iconShape=tokens.shapes.control
            val iconFinish=when(tokens.materials.kind){
                MaterialKind.VFD->Modifier
                MaterialKind.TONAL->Modifier.background(colors.primaryContainer)
                MaterialKind.GLASS->Modifier.background(Brush.linearGradient(listOf(colors.primary.copy(alpha=.28f),colors.surface.copy(alpha=.45f)))).border(1.dp,colors.primary.copy(alpha=.38f),iconShape)
            }
            Box(Modifier.size(if(tokens.materials.kind==MaterialKind.GLASS)40.dp else 44.dp).clip(iconShape).then(iconFinish),contentAlignment=Alignment.Center){
                when(section){
                    SettingsSection.COCKPIT->DockGlyph("Cockpit",true,filled=false)
                    SettingsSection.NAVIGATION->DockGlyph("Map",true,filled=false)
                    SettingsSection.MUSIC->DockGlyph("Music",true,filled=false)
                    SettingsSection.ADVANCED->DockGlyph("Settings",true,filled=false)
                    else->Text(section.glyph,style=MaterialTheme.typography.headlineSmall,color=colors.primary)
                }
            }
            Column(Modifier.weight(1f)){
                Text(if(LocalRetro.current)section.title.uppercase()else section.title,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold,maxLines=2,overflow=TextOverflow.Ellipsis)
                Text(section.description,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=2,overflow=TextOverflow.Ellipsis)
            }
            Text("›",style=MaterialTheme.typography.headlineMedium,color=MaterialTheme.colorScheme.primary)
        }
    }
    // Glass is an optical list over the common ambient field, not a stack of individual cards.
    if(t.materials.kind!=MaterialKind.TONAL){
        Column(target){content();HorizontalDivider(color=if(t.materials.kind==MaterialKind.VFD)c.primary.copy(alpha=.24f) else c.onSurface.copy(alpha=.12f))}
    }else SignatureSurface(target){content()}
}

/** A section directory is navigation, not a repeated collection of decorative cards. */
@Composable fun SettingsDirectoryGroup(title:String,sections:List<SettingsSection>,modifier:Modifier=Modifier,onSelect:(SettingsSection)->Unit){
    Column(modifier,verticalArrangement=Arrangement.spacedBy(2.dp)){
        Text(title,style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.primary,modifier=Modifier.padding(start=8.dp,top=8.dp,bottom=4.dp))
        sections.forEach{section->SettingsSectionTile(section){onSelect(section)}}
    }
}
