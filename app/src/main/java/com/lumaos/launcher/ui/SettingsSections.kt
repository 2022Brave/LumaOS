package com.lumaos.launcher.ui
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

enum class SettingsSection(val title:String,val description:String,val glyph:String){
    APPEARANCE("Appearance","Manufacturer, palettes and day/night theme","◈"),
    COCKPIT("Cockpit","Layout, speed display and dashboard","▦"),
    NAVIGATION("Navigation","Routes, offline maps and voice","↗"),
    MUSIC("Music","Player styles and motion","♪"),
    CONNECTIVITY("Connectivity","Bluetooth, USB and factory applications","⌁"),
    PERFORMANCE("Performance","Refresh rate, motion and startup","◴"),
    PERMISSIONS("Permissions","Location, notification and launcher access","◇"),
    UPDATE("Software update","Signed releases and downloads","↓"),
    ADVANCED("Advanced","Frame timing, energy and project information","⋯")
}
@Composable fun SettingsSectionTile(section:SettingsSection,onClick:()->Unit){
    SignatureSurface(Modifier.fillMaxWidth().clickable(onClick=onClick)){
        Row(Modifier.fillMaxWidth().padding(14.dp),horizontalArrangement=Arrangement.spacedBy(14.dp),verticalAlignment=Alignment.CenterVertically){
            Surface(shape=MaterialTheme.shapes.medium,color=MaterialTheme.colorScheme.primaryContainer,modifier=Modifier.size(46.dp)){
                Box(contentAlignment=Alignment.Center){Text(section.glyph,style=MaterialTheme.typography.headlineSmall,color=MaterialTheme.colorScheme.primary)}
            }
            Column(Modifier.weight(1f)){
                Text(section.title,style=MaterialTheme.typography.titleMedium)
                Text(section.description,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("›",style=MaterialTheme.typography.headlineMedium,color=MaterialTheme.colorScheme.primary)
        }
    }
}
