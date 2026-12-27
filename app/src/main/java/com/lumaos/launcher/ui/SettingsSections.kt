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

enum class SettingsSection(val title:String,val description:String,val glyph:String){
    APPEARANCE("Appearance","Manufacturer, palettes and day/night theme","◈"),
    COCKPIT("Cockpit","Layout, speed display and dashboard","▦"),
    NAVIGATION("Navigation","Routes, offline maps and voice","↗"),
    MUSIC("Music","Player styles and motion","♪"),
    CONNECTIVITY("Connectivity","Phone link, Bluetooth audio and factory apps","⌁"),
    PERFORMANCE("Performance","Refresh rate, motion and startup","◴"),
    PERMISSIONS("Permissions","Location, notification and launcher access","◇"),
    UPDATE("Software update","Signed releases and downloads","↓"),
    ADVANCED("Advanced","Frame timing, energy and project information","⋯")
}
@Composable fun SettingsSectionTile(section:SettingsSection,onClick:()->Unit){
    SignatureSurface(Modifier.fillMaxWidth().testTag("settings-section-${section.name}").clickable(onClick=onClick)){
        Row(Modifier.fillMaxWidth().padding(14.dp),horizontalArrangement=Arrangement.spacedBy(14.dp),verticalAlignment=Alignment.CenterVertically){
            val colors=MaterialTheme.colorScheme
            val iconShape=MaterialTheme.shapes.small
            Box(Modifier.size(48.dp).clip(iconShape).background(Brush.verticalGradient(listOf(lerp(colors.primaryContainer,colors.primary,.20f),colors.surface))).then(if(LocalLumaV4.current)Modifier else Modifier.border(1.dp,colors.primary.copy(alpha=.30f),iconShape)),contentAlignment=Alignment.Center){
                when(section){
                    SettingsSection.COCKPIT->DockGlyph("Cockpit",true,filled=false)
                    SettingsSection.NAVIGATION->DockGlyph("Map",true,filled=false)
                    SettingsSection.MUSIC->DockGlyph("Music",true,filled=false)
                    SettingsSection.ADVANCED->DockGlyph("Settings",true,filled=false)
                    else->Text(section.glyph,style=MaterialTheme.typography.headlineSmall,color=colors.primary)
                }
            }
            Column(Modifier.weight(1f)){
                Text(section.title,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis)
                Text(section.description,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=2,overflow=TextOverflow.Ellipsis)
            }
            Text("›",style=MaterialTheme.typography.headlineMedium,color=MaterialTheme.colorScheme.primary)
        }
    }
}
