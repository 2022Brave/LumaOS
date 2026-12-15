package com.lumaos.launcher.ui
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.lumaos.launcher.core.VisualFamily

@Composable fun VisualFamilyPicker(selected:VisualFamily,enabled:Boolean,onUnlock:()->Unit,onSelect:(VisualFamily)->Unit){
    Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text("Cockpit design",style=MaterialTheme.typography.titleLarge)
        Text("Layout and palette are independent. All designs use your live navigation and music.")
        if(!enabled)OutlinedButton(onClick=onUnlock){Text("Enable parked visual setup")}
        VisualFamily.entries.forEach{family->
            SignatureSurface(Modifier.fillMaxWidth().clickable(enabled=enabled){onSelect(family)}){
                Row(Modifier.fillMaxWidth().padding(12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    Column(Modifier.weight(1f)){Text(family.label,style=MaterialTheme.typography.titleMedium);Text(family.description,style=MaterialTheme.typography.bodySmall)}
                    RadioButton(selected==family,{onSelect(family)},enabled=enabled)
                }
            }
        }
    }
}
