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
fun PremiumDock(pages:List<String>,page:String,vertical:Boolean,onSelect:(String)->Unit,modifier:Modifier=Modifier,edgeStart:Boolean=true){
    val current=if(page=="Search")"Map" else if(page=="Control")"Settings" else page
    val c=MaterialTheme.colorScheme
    val dark=LocalLumaDark.current
    val railColor=if(dark)lerp(c.surfaceContainerLowest,c.surfaceContainer,.78f) else c.surfaceContainerLow
    val dividerColor=c.outlineVariant.copy(alpha=if(dark).40f else .65f)
    Box(modifier.orientationReflow(horizontal=vertical).background(railColor)){
        if(vertical){
            BoxWithConstraints(Modifier.width(68.dp).fillMaxHeight()){
                val itemHeight=((maxHeight-16.dp)/pages.size).coerceIn(48.dp,76.dp)
                Column(Modifier.fillMaxWidth().fillMaxHeight().verticalScroll(rememberScrollState()).padding(horizontal=5.dp,vertical=6.dp).selectableGroup(),
                    horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
                    pages.forEach{p->DockItem(p,current==p,{onSelect(p)},Modifier.fillMaxWidth().height(itemHeight),itemHeight>=60.dp,vertical=true,edgeStart=edgeStart)}
                }
                Box(Modifier.align(if(edgeStart)Alignment.CenterEnd else Alignment.CenterStart).fillMaxHeight().width(0.75.dp).background(dividerColor))
            }
        }else{
            BoxWithConstraints(Modifier.fillMaxWidth()){
                val labels=maxWidth>=330.dp
                Column(Modifier.fillMaxWidth()){
                    Box(Modifier.fillMaxWidth().height(0.75.dp).background(dividerColor))
                    Row(Modifier.fillMaxWidth().padding(horizontal=6.dp,vertical=4.dp).selectableGroup(),verticalAlignment=Alignment.CenterVertically){
                        pages.forEach{p->DockItem(p,current==p,{onSelect(p)},Modifier.weight(1f).height(if(labels)50.dp else 44.dp),labels,vertical=false,edgeStart=true)}
                    }
                }
            }
        }
    }
}
@Composable private fun DockItem(page:String,selected:Boolean,onClick:()->Unit,modifier:Modifier,showLabel:Boolean,vertical:Boolean,edgeStart:Boolean=true){
    val c=MaterialTheme.colorScheme
    val dark=LocalLumaDark.current
    val source=remember{MutableInteractionSource()}
    val pressed by source.collectIsPressedAsState()
    val level=LocalMotionBudget.current.level
    val scale by animateFloatAsState(if(pressed&&level>0).93f else 1f,animationSpec=motionSpec(),label="Dock pressure")
    val color by animateColorAsState(if(selected)c.primaryContainer else c.surface.copy(alpha=0f),animationSpec=motionSpec(),label="Dock tone")
    val radius by animateDpAsState(if(selected)16.dp else 12.dp,animationSpec=motionSpec(),label="Dock shape")
    val barFraction by animateFloatAsState(if(selected)1f else 0f,animationSpec=motionSpec(),label="Dock accent bar")
    val shape=RoundedCornerShape(radius)
    val fill=remember(color,selected,c.primary,dark){
        if(selected)Brush.verticalGradient(listOf(lerp(color,c.primary,if(dark).20f else .10f),color))
        else Brush.verticalGradient(listOf(color,color))
    }
    val rim=remember(c,selected,dark){
        if(selected)Brush.verticalGradient(listOf(c.primary.copy(alpha=if(dark).68f else .48f),c.primary.copy(alpha=if(dark).20f else .16f)))
        else Brush.verticalGradient(listOf(c.primary.copy(alpha=0f),c.primary.copy(alpha=0f)))
    }
    Box(modifier.semantics{contentDescription=page}.selectable(selected=selected,interactionSource=source,indication=null,role=Role.Tab,onClick=onClick),
        contentAlignment=Alignment.Center){
        Box(Modifier.fillMaxSize().padding(2.dp).graphicsLayer{scaleX=scale;scaleY=scale}.clip(shape).background(fill).border(0.75.dp,rim,shape)){
            if(barFraction>0.01f){
                if(vertical){
                    Box(Modifier.align(if(edgeStart)Alignment.CenterStart else Alignment.CenterEnd).width(3.dp).fillMaxHeight(.48f*barFraction).background(c.primary,RoundedCornerShape(2.dp)))
                }else{
                    Box(Modifier.align(Alignment.TopCenter).height(2.5.dp).fillMaxWidth(.40f*barFraction).background(c.primary,RoundedCornerShape(2.dp)))
                }
            }
            Column(Modifier.fillMaxSize(),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
                DockGlyph(page,selected)
                if(showLabel)Text(page,style=MaterialTheme.typography.labelSmall,color=if(selected)c.onPrimaryContainer else c.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis)
                else Spacer(Modifier.height(1.dp))
            }
        }
    }
}
