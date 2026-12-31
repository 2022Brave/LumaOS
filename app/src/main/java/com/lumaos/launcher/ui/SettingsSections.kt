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
@Composable fun SettingsSectionTile(section:SettingsSection,onClick:()->Unit){
    SignatureSurface(Modifier.fillMaxWidth().testTag("settings-section-${section.name}").clickable(onClick=onClick)){
        Row(Modifier.fillMaxWidth().padding(14.dp),horizontalArrangement=Arrangement.spacedBy(14.dp),verticalAlignment=Alignment.CenterVertically){
            val colors=MaterialTheme.colorScheme
            val tokens=lumaTokens()
            val iconShape=tokens.shapes.control
            val iconFinish=when(tokens.materials.kind){
                MaterialKind.VFD->Modifier.background(colors.background).border(1.dp,colors.primary,iconShape)
                MaterialKind.TONAL->Modifier.background(colors.primaryContainer)
                MaterialKind.GLASS->Modifier.background(Brush.linearGradient(listOf(colors.primary.copy(alpha=.28f),colors.surface.copy(alpha=.45f)))).border(1.dp,colors.primary.copy(alpha=.38f),iconShape)
            }
            Box(Modifier.size(48.dp).clip(iconShape).then(iconFinish),contentAlignment=Alignment.Center){
                when(section){
                    SettingsSection.COCKPIT->DockGlyph("Cockpit",true,filled=false)
                    SettingsSection.NAVIGATION->DockGlyph("Map",true,filled=false)
                    SettingsSection.MUSIC->DockGlyph("Music",true,filled=false)
                    SettingsSection.ADVANCED->DockGlyph("Settings",true,filled=false)
                    else->Text(section.glyph,style=MaterialTheme.typography.headlineSmall,color=colors.primary)
                }
            }
            Column(Modifier.weight(1f)){
                Text(if(LocalRetro.current)section.title.uppercase()else section.title,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis)
                Text(section.description,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=2,overflow=TextOverflow.Ellipsis)
            }
            Text("›",style=MaterialTheme.typography.headlineMedium,color=MaterialTheme.colorScheme.primary)
        }
    }
}
