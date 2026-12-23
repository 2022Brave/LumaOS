package com.lumaos.launcher.ui
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.lumaos.launcher.core.VisualFamily

@Composable fun VisualFamilyPicker(selected:VisualFamily,enabled:Boolean,onUnlock:()->Unit,onSelect:(VisualFamily)->Unit){
    Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text("Cockpit design",style=MaterialTheme.typography.titleLarge)
        Text("Choose a layout. Palette and music style are independent.",style=MaterialTheme.typography.bodyMedium)
        VisualFamily.entries.forEach{family->VisualFamilyTile(family,selected==family,enabled){onSelect(family)}}
    }
}


@Composable fun VisualFamilyTile(family:VisualFamily,selected:Boolean,enabled:Boolean,onSelect:()->Unit){
    val shape=androidx.compose.foundation.shape.RoundedCornerShape(20.dp)
    val selectedMod=if(selected)Modifier.border(1.25.dp,MaterialTheme.colorScheme.primary.copy(alpha=.75f),shape) else Modifier
    SignatureSurface(Modifier.fillMaxWidth().testTag("cockpit-family-${family.name}").then(selectedMod).selectable(selected=selected,enabled=enabled,role=Role.RadioButton,onClick=onSelect)){
        Row(Modifier.fillMaxWidth().padding(12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
            FamilyPreview(family,Modifier.size(width=96.dp,height=64.dp))
            Column(Modifier.weight(1f)){
                Text(family.label,style=MaterialTheme.typography.titleMedium,color=if(selected)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,maxLines=1,overflow=TextOverflow.Ellipsis)
                Text(family.description,style=MaterialTheme.typography.bodySmall,maxLines=2,overflow=TextOverflow.Ellipsis)
            }
            RadioButton(selected,onClick=null,enabled=enabled)
        }
    }
}

/** Schematic layout previews, not simulated live maps, speeds or screenshots. */
@Composable private fun FamilyPreview(family:VisualFamily,modifier:Modifier){
    val c=MaterialTheme.colorScheme
    Canvas(modifier){
        val w=size.width;val h=size.height
        val corner=CornerRadius(5.dp.toPx())
        fun tile(x:Float,y:Float,width:Float,height:Float,color:Color){
            drawRoundRect(color,Offset(x*w,y*h),Size(width*w,height*h),corner)
        }
        fun map(x:Float,y:Float,width:Float,height:Float){
            tile(x,y,width,height,c.surfaceVariant)
            drawLine(c.primary,Offset((x+width*.2f)*w,(y+height*.78f)*h),Offset((x+width*.55f)*w,(y+height*.42f)*h),2.dp.toPx())
            drawLine(c.primary,Offset((x+width*.55f)*w,(y+height*.42f)*h),Offset((x+width*.8f)*w,(y+height*.16f)*h),2.dp.toPx())
        }
        fun gauge(x:Float,y:Float,width:Float,height:Float){
            tile(x,y,width,height,c.surface)
            val r=minOf(width*w,height*h)*.30f
            drawCircle(c.primary,r,Offset((x+width*.5f)*w,(y+height*.5f)*h),style=Stroke(2.dp.toPx()))
        }
        fun media(x:Float,y:Float,width:Float,height:Float){
            tile(x,y,width,height,c.primaryContainer)
            tile(x+width*.10f,y+height*.18f,width*.24f,height*.64f,c.primary.copy(alpha=.7f))
            drawLine(c.onPrimaryContainer,Offset((x+width*.44f)*w,(y+height*.43f)*h),Offset((x+width*.86f)*w,(y+height*.43f)*h),1.dp.toPx())
        }
        tile(0f,0f,1f,1f,c.background)
        when(family){
            VisualFamily.SIGNATURE->{gauge(.04f,.06f,.24f,.88f);map(.31f,.06f,.40f,.88f);media(.74f,.06f,.22f,.88f)}
            VisualFamily.CRIMSON->{gauge(.04f,.06f,.39f,.88f);map(.46f,.06f,.50f,.55f);media(.46f,.64f,.50f,.30f)}
            VisualFamily.HORIZON->{map(.04f,.06f,.92f,.88f);gauge(.08f,.11f,.22f,.36f);media(.60f,.61f,.32f,.29f)}
            VisualFamily.ORBITAL->{gauge(.04f,.06f,.44f,.56f);media(.04f,.65f,.44f,.29f);map(.51f,.06f,.45f,.88f)}
            VisualFamily.TRACKLINE->{gauge(.04f,.06f,.23f,.32f);tile(.30f,.06f,.31f,.32f,c.surface);media(.64f,.06f,.32f,.32f);map(.04f,.41f,.92f,.53f)}
            VisualFamily.AQUA->{map(.04f,.06f,.53f,.88f);gauge(.60f,.06f,.36f,.33f);media(.60f,.42f,.36f,.52f)}
            VisualFamily.MONOLITH->{map(0f,0f,.64f,1f);tile(.65f,0f,.35f,.26f,c.surface);gauge(.65f,.27f,.35f,.32f);media(.65f,.60f,.35f,.40f)}
            VisualFamily.CONTINUUM->{map(0f,0f,1f,.63f);gauge(0f,.64f,.17f,.36f);tile(.18f,.64f,.40f,.36f,c.surface);media(.59f,.64f,.41f,.36f)}
            VisualFamily.MERIDIAN->{gauge(0f,0f,.24f,1f);map(.25f,0f,.48f,1f);media(.74f,0f,.26f,1f)}
            VisualFamily.ATLAS->{gauge(0f,0f,.17f,.27f);tile(.18f,0f,.53f,.27f,c.surface);tile(.72f,0f,.28f,.27f,c.surface);map(0f,.28f,.66f,.72f);media(.67f,.28f,.33f,.72f)}
            VisualFamily.APEX->{media(0f,0f,.40f,1f);tile(.41f,0f,.59f,.22f,c.surface);map(.41f,.23f,.59f,.52f);gauge(.41f,.76f,.18f,.24f);tile(.60f,.76f,.40f,.24f,c.surface)}
        }
    }
}
