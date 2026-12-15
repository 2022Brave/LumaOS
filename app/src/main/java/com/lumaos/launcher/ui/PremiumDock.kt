package com.lumaos.launcher.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun PremiumDock(pages:List<String>,page:String,vertical:Boolean,onSelect:(String)->Unit,modifier:Modifier=Modifier){
    val current=if(page=="Search")"Map" else if(page=="Control")"Settings" else page
    SignatureSurface(modifier.orientationReflow(horizontal=vertical)){
        if(vertical){
            BoxWithConstraints(Modifier.width(68.dp).fillMaxHeight()){
                val itemHeight=((maxHeight-12.dp)/pages.size).coerceIn(48.dp,72.dp)
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(5.dp).selectableGroup(),
                    horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
                    pages.forEach{p->DockItem(p,current==p,{onSelect(p)},Modifier.fillMaxWidth().height(itemHeight),itemHeight>=62.dp)}
                }
            }
        }else{
            BoxWithConstraints(Modifier.fillMaxWidth()){
                val labels=maxWidth>=330.dp
                Row(Modifier.fillMaxWidth().padding(horizontal=4.dp,vertical=4.dp).selectableGroup(),verticalAlignment=Alignment.CenterVertically){
                    pages.forEach{p->DockItem(p,current==p,{onSelect(p)},Modifier.weight(1f).height(if(labels)56.dp else 48.dp),labels)}
                }
            }
        }
    }
}
@Composable private fun DockItem(page:String,selected:Boolean,onClick:()->Unit,modifier:Modifier,showLabel:Boolean){
    val c=MaterialTheme.colorScheme
    val source=remember{MutableInteractionSource()}
    val pressed by source.collectIsPressedAsState()
    val level=LocalMotionBudget.current.level
    val scale by animateFloatAsState(if(pressed&&level>0).94f else 1f,animationSpec=motionSpec(),label="Dock pressure")
    val color by animateColorAsState(if(selected)c.primaryContainer else c.surface.copy(alpha=0f),animationSpec=motionSpec(),label="Dock tone")
    val radius by animateDpAsState(if(selected)18.dp else 12.dp,animationSpec=motionSpec(),label="Dock shape")
    val shape=RoundedCornerShape(radius)
    val fill=remember(color,selected,c.primary){Brush.verticalGradient(if(selected)listOf(lerp(color,c.primary,.22f),color,lerp(color,c.primary,.08f)) else listOf(color,color))}
    val rim=remember(c,selected){Brush.verticalGradient(listOf(c.primary.copy(alpha=if(selected).72f else 0f),c.primary.copy(alpha=if(selected).18f else 0f)))}
    Box(modifier.semantics{contentDescription=page}.selectable(selected=selected,interactionSource=source,indication=null,role=Role.Tab,onClick=onClick),
        contentAlignment=Alignment.Center){
        Column(Modifier.fillMaxSize().padding(2.dp).graphicsLayer{scaleX=scale;scaleY=scale}.clip(shape).background(fill).border(1.dp,rim,shape),
            horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
            DockGlyph(page,selected)
            if(showLabel)Text(page,style=MaterialTheme.typography.labelSmall,color=if(selected)c.onPrimaryContainer else c.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis)
            else androidx.compose.foundation.layout.Spacer(Modifier.height(1.dp))
        }
    }
}
