package com.lumaos.launcher.ui.design

import androidx.compose.animation.core.animateFloatAsState
import com.lumaos.launcher.ui.feedbackSpec
import com.lumaos.launcher.ui.interactionMotionAllowed
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.lumaos.launcher.core.crystalPanelOpacity
import com.lumaos.launcher.ui.LocalV4Glow
import com.lumaos.launcher.ui.LocalV4Opacity
import com.lumaos.launcher.ui.waterDropFinish

/** Static material by default; Google Maps imagery is never captured or refracted. */
@Composable
fun LumaSurface(modifier:Modifier=Modifier,shape:Shape=lumaTokens().shapes.panel,useOptics:Boolean=true,modal:Boolean=false,content:@Composable BoxScope.()->Unit){
    val t=lumaTokens()
    val c=t.colors.scheme
    val m=t.materials
    val artwork=LocalOwnedArtwork.current
    val owned=LocalOwnedGlassBackdrop.current
    val alpha=if(m.kind==MaterialKind.GLASS)crystalPanelOpacity(LocalV4Opacity.current,owned,t.dark,modal)
        else LocalV4Opacity.current.coerceIn(.78f,.95f)
    val fill=remember(t,alpha){when(m.kind){
        MaterialKind.VFD->Brush.verticalGradient(listOf(c.surface,c.background))
        MaterialKind.TONAL->Brush.verticalGradient(listOf(c.surfaceContainerHigh,c.surface))
        MaterialKind.GLASS->Brush.linearGradient(listOf(
            lerp(c.surface,c.onSurface,m.tintStrength*.50f).copy(alpha=alpha),
            c.surface.copy(alpha=alpha),c.surface.copy(alpha=alpha)))
    }}
    val rim=when(m.kind){
        MaterialKind.VFD->Modifier.border(t.borders.width,c.primary.copy(alpha=.75f),shape)
        MaterialKind.TONAL->Modifier
        MaterialKind.GLASS->Modifier.waterDropFinish(c.primary,LocalV4Glow.current)
            .border(t.borders.width,Brush.linearGradient(listOf(c.onSurface.copy(alpha=.70f),c.onSurface.copy(alpha=.10f),Color.Transparent,c.onSurface.copy(alpha=.26f))),shape)
    }
    val optics=when{
        m.kind!=MaterialKind.GLASS||!useOptics||modal->Modifier
        artwork!=null->Modifier.ownedArtworkOptics(artwork,c.surface,shape)
        else->Modifier.glassFieldOptics(LocalGlassField.current,true,shape)
    }
    Box(modifier.clip(shape).background(fill).then(optics).then(rim)){
        CompositionLocalProvider(LocalContentColor provides c.onSurface){content()}
    }
}

/** Theme-native controls. Callers own capability gating and real media commands. */
@Composable
fun LumaButton(onClick:()->Unit,label:String,modifier:Modifier=Modifier,enabled:Boolean=true,primary:Boolean=false,
               shape:Shape=lumaTokens().shapes.control,content:@Composable BoxScope.()->Unit){
    val t=lumaTokens()
    val c=t.colors.scheme
    val m=t.materials
    val fill=when{
        !enabled->c.surfaceContainerLow
        primary->c.primary
        m.kind==MaterialKind.VFD->c.background
        m.kind==MaterialKind.TONAL->c.primaryContainer
        else->lerp(c.surface,c.onSurface,.07f)
    }
    val ink=when{
        !enabled->c.onSurface.copy(alpha=.46f)
        primary->c.onPrimary
        m.kind==MaterialKind.VFD->c.primary
        fill.luminance()>.179f->Color.Black
        else->Color.White
    }
    val finish=when(m.kind){
        MaterialKind.VFD->Modifier.border(t.borders.width,c.primary.copy(alpha=if(enabled).85f else .25f),shape)
        MaterialKind.GLASS->Modifier.border(t.borders.width,Brush.linearGradient(listOf(c.onSurface.copy(alpha=if(enabled).63f else .17f),c.onSurface.copy(alpha=.16f))),shape)
        MaterialKind.TONAL->Modifier
    }
    val interaction=remember{MutableInteractionSource()}
    val pressed by interaction.collectIsPressedAsState()
    // Only the material tint moves: hit targets and button layout never move.
    // Lite, active driving and reduced-motion paths keep immediate feedback.
    val target=if(pressed&&enabled)1f else 0f
    val animate=enabled&&interactionMotionAllowed()
    val press=if(animate)animateFloatAsState(target,feedbackSpec(pressed),label="Button material").value.coerceIn(0f,1f)else target
    // The artwork scope is explicit: only an owned media stage can supply a real bitmap.
    // Keep primary actions solid, never sample a map or text, and don't add a shader on Lite.
    val artwork=LocalOwnedArtwork.current
    val artworkOptics=m.kind==MaterialKind.GLASS&&enabled&&!primary&&artwork!=null&&t.dark&&glassQualityEnabled()
    val optical=if(artworkOptics&&artwork!=null)Modifier.ownedArtworkOptics(artwork,fill,shape) else Modifier
    // An opaque shader would otherwise cover the pressed tint; paint feedback above it.
    Box(modifier.clip(shape).background(if(artworkOptics)fill else lerp(fill,ink,press*.12f)).then(optical)
        .then(if(artworkOptics)Modifier.drawBehind{if(press>0f)drawRect(ink.copy(alpha=press*.12f))}else Modifier)
        .then(if(m.kind==MaterialKind.GLASS)Modifier.waterDropFinish(c.primary,LocalV4Glow.current*(.65f+.35f*press))else Modifier)
        .then(finish)
        .clickable(interactionSource=interaction,indication=null,enabled=enabled,role=Role.Button,onClick=onClick)
        .semantics{contentDescription=label},contentAlignment=Alignment.Center){
        CompositionLocalProvider(LocalContentColor provides ink){content()}
    }
}
