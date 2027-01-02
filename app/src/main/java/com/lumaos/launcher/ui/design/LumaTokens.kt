package com.lumaos.launcher.ui.design

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumaos.launcher.ui.ShellStyle
import com.lumaos.launcher.ui.palettes
import com.lumaos.launcher.ui.LumaSans
import com.lumaos.launcher.ui.LumaMono

/** Central visual tokens. The existing MaterialTheme is an adapter for unmigrated screens. */
@Immutable data class LumaColors(val scheme:ColorScheme)
@Immutable data class LumaShapes(val material:Shapes,val panel:Shape,val control:Shape)
@Immutable data class LumaBorders(val width:Dp)
enum class MaterialKind { VFD, TONAL, GLASS }
@Immutable data class LumaMaterials(val kind:MaterialKind,val ambientStrength:Float,val rimWidth:Float,val tintStrength:Float)
@Immutable data class LumaTypography(val material:Typography)
enum class MotionKind { LINEAR, SPRING }
@Immutable data class LumaMotion(val durationMs:Int,val damping:Float,val stiffness:Float,val kind:MotionKind)
enum class LumaIconStyle { WIREFRAME, FILLED, OPTICAL }
@Immutable data class LumaTokens(val colors:LumaColors,val shapes:LumaShapes,val borders:LumaBorders,val materials:LumaMaterials,val typography:LumaTypography,val motion:LumaMotion,val icons:LumaIconStyle,val style:ShellStyle,val dark:Boolean)
val LocalLumaTokens=staticCompositionLocalOf<LumaTokens?>{null}
@Composable internal fun lumaTokens():LumaTokens {
    val current=LocalLumaTokens.current
    if(current!=null)return current
    val c=MaterialTheme.colorScheme
    // Isolated component previews still work without the root provider.
    return remember(c){createLumaTokens(0,true,ShellStyle.EXPRESSIVE).let{it.copy(colors=LumaColors(c))}}
}

private fun contrastInk(color:Color)=if(color.luminance()>.179f)Color.Black else Color.White
private fun darkenForLight(color:Color):Color{var c=color;repeat(20){if(c.luminance()>.16f)c=lerp(c,Color.Black,.12f)};return c}
internal fun createLumaTokens(index: Int, dark:Boolean, style:ShellStyle):LumaTokens {
    val p=palettes[index.coerceIn(palettes.indices)]
    val accent=if(style==ShellStyle.RETRO)when(p.name){"Phosphor Green"->Color(0xFF39FF14);"Monochrome","Silk Phosphor"->Color(p.accent);else->Color(0xFFFFB000)} else Color(p.accent)
    // Dark mode is near-black for every palette; retain colour in accents and restrained surfaces.
    val bg=when(style){ShellStyle.RETRO->if(p.name=="Phosphor Green"||p.name=="Silk Phosphor")Color(0xff050706)else Color(0xff080705);ShellStyle.EXPRESSIVE->Color(0xff101112);ShellStyle.GLASS->lerp(Color.Black,Color(p.background),.04f)}
    val fg=if(style==ShellStyle.RETRO)lerp(Color.White,accent,.16f)else if(style==ShellStyle.GLASS)Color(0xfff2f4f5) else lerp(Color.White,Color(p.text),.18f)
    val surface=when(style){ShellStyle.RETRO->lerp(bg,accent,.055f);ShellStyle.EXPRESSIVE->lerp(Color(0xff242628),accent,.08f);ShellStyle.GLASS->lerp(Color(0xff181b1e),accent,.015f)}
    val container=lerp(surface,accent,if(style==ShellStyle.EXPRESSIVE).24f else if(style==ShellStyle.GLASS).025f else .08f)
    val low=lerp(bg,surface,.55f)
    val high=lerp(surface,accent,if(style==ShellStyle.EXPRESSIVE).18f else if(style==ShellStyle.GLASS).025f else .08f)
    val outline=androidx.compose.ui.graphics.lerp(surface,fg,.40f)
    val lightAccent=darkenForLight(accent)
    val pale=androidx.compose.ui.graphics.lerp(Color.White,accent,.17f)
    val colors=if(dark)darkColorScheme(
        primary=accent,onPrimary=contrastInk(accent),primaryContainer=container,onPrimaryContainer=contrastInk(container),
        secondary=fg,onSecondary=bg,secondaryContainer=high,onSecondaryContainer=contrastInk(high),
        tertiary=accent,onTertiary=bg,tertiaryContainer=container,onTertiaryContainer=contrastInk(container),
        background=bg,onBackground=fg,surface=surface,onSurface=fg,surfaceVariant=container,onSurfaceVariant=lerp(fg,surface,.14f),
        surfaceTint=accent,inverseSurface=fg,inverseOnSurface=bg,inversePrimary=lightAccent,
        outline=outline,outlineVariant=lerp(surface,fg,.18f),
        surfaceBright=high,surfaceDim=low,surfaceContainerLowest=bg,surfaceContainerLow=low,surfaceContainer=surface,surfaceContainerHigh=high,surfaceContainerHighest=container
    ) else {
        // Derive daylight ink and neutral surfaces from the selected palette rather than
        // hardcoding green tones across non-green OEM themes.
        val lightInk=lerp(Color(0xff14171a),Color(p.background),.22f)
        val lightMuted=lerp(Color(0xff42494f),lightAccent,.20f)
        val lightBg=lerp(Color(0xfff7f9fa),accent,.035f)
        val lightSurface=lerp(Color(0xffffffff),accent,.04f)
        val lightContainerLowest=Color.White
        val lightContainerLow=lerp(Color(0xfff3f5f7),accent,.03f)
        val lightContainer=lerp(Color(0xffeceff2),accent,.045f)
        val lightContainerHigh=lerp(Color(0xffe4e8ec),accent,.065f)
        val lightContainerHighest=lerp(Color(0xffdbe1e6),accent,.09f)
        val lightOutline=lerp(Color(0xff6b737a),lightAccent,.18f)
        val lightOutlineVariant=lerp(Color(0xffc9d0d6),lightAccent,.12f)
        lightColorScheme(
            primary=lightAccent,onPrimary=Color.White,primaryContainer=pale,onPrimaryContainer=lightInk,
            secondary=lightAccent,onSecondary=Color.White,secondaryContainer=pale,onSecondaryContainer=lightInk,
            tertiary=lightAccent,onTertiary=Color.White,tertiaryContainer=pale,onTertiaryContainer=lightInk,
            background=lightBg,onBackground=lightInk,surface=lightSurface,onSurface=lightInk,
            surfaceVariant=pale,onSurfaceVariant=lightMuted,surfaceTint=lightAccent,
            outline=lightOutline,outlineVariant=lightOutlineVariant,
            inverseSurface=lightInk,inverseOnSurface=Color.White,inversePrimary=accent,
            surfaceBright=Color(0xfffcfdfd),surfaceDim=lightContainerHighest,
            surfaceContainerLowest=lightContainerLowest,surfaceContainerLow=lightContainerLow,
            surfaceContainer=lightContainer,surfaceContainerHigh=lightContainerHigh,
            surfaceContainerHighest=lightContainerHighest
        )
    }
    val shapes=when(style){
        ShellStyle.RETRO->Shapes(extraSmall=CutCornerShape(0.dp),small=CutCornerShape(2.dp),medium=CutCornerShape(3.dp),large=CutCornerShape(4.dp),extraLarge=CutCornerShape(4.dp))
        ShellStyle.EXPRESSIVE->Shapes(extraSmall=RoundedCornerShape(8.dp),small=RoundedCornerShape(16.dp),medium=RoundedCornerShape(24.dp),
            large=RoundedCornerShape(topStart=32.dp,topEnd=16.dp,bottomStart=16.dp,bottomEnd=32.dp),
            extraLarge=RoundedCornerShape(topStart=40.dp,topEnd=24.dp,bottomStart=24.dp,bottomEnd=40.dp))
        ShellStyle.GLASS->Shapes(extraSmall=RoundedCornerShape(12.dp),small=RoundedCornerShape(18.dp),medium=RoundedCornerShape(24.dp),large=RoundedCornerShape(30.dp),extraLarge=RoundedCornerShape(28.dp))
    }
    val typography=run{
        val t=Typography()
        t.copy(
            displayLarge=t.displayLarge.copy(fontFamily=if(style==ShellStyle.RETRO)LumaMono else LumaSans,fontWeight=FontWeight.Bold,fontFeatureSettings="tnum",letterSpacing=(-1.2).sp),
            displaySmall=t.displaySmall.copy(fontFamily=if(style==ShellStyle.RETRO)LumaMono else LumaSans,fontWeight=FontWeight.Bold,fontFeatureSettings="tnum"),
            displayMedium=t.displayMedium.copy(fontFamily=if(style==ShellStyle.RETRO)LumaMono else LumaSans,fontWeight=FontWeight.Bold,fontFeatureSettings="tnum"),
            headlineMedium=t.headlineMedium.copy(fontFamily=if(style==ShellStyle.RETRO)LumaMono else LumaSans,fontWeight=FontWeight.Bold,fontFeatureSettings="tnum"),
            headlineSmall=t.headlineSmall.copy(fontFamily=LumaSans,fontWeight=FontWeight.Bold),
            titleLarge=t.titleLarge.copy(fontFamily=if(style==ShellStyle.RETRO)LumaMono else LumaSans,fontWeight=FontWeight.Bold),
            titleMedium=t.titleMedium.copy(fontFamily=if(style==ShellStyle.RETRO)LumaMono else LumaSans,fontWeight=FontWeight.Bold),
            bodyLarge=t.bodyLarge.copy(fontFamily=LumaSans,fontWeight=FontWeight.Medium),
            bodyMedium=t.bodyMedium.copy(fontFamily=LumaSans,fontWeight=FontWeight.Medium),
            bodySmall=t.bodySmall.copy(fontFamily=LumaSans,fontWeight=FontWeight.Medium,fontSize=13.sp,lineHeight=18.sp),
            titleSmall=t.titleSmall.copy(fontFamily=LumaSans,fontWeight=FontWeight.Bold,fontFeatureSettings="tnum"),
            labelLarge=t.labelLarge.copy(fontFamily=if(style==ShellStyle.RETRO)LumaMono else LumaSans,fontWeight=FontWeight.Bold,fontFeatureSettings="tnum"),
            labelMedium=t.labelMedium.copy(fontFamily=if(style==ShellStyle.RETRO)LumaMono else LumaSans,fontWeight=FontWeight.Medium),
            labelSmall=t.labelSmall.copy(fontFamily=if(style==ShellStyle.RETRO)LumaMono else LumaSans,fontWeight=FontWeight.Medium,fontSize=12.sp,lineHeight=15.sp)
        )
    }
    val spec=when(style){
        ShellStyle.RETRO->LumaMaterials(MaterialKind.VFD,0f,1f,0f)
        ShellStyle.EXPRESSIVE->LumaMaterials(MaterialKind.TONAL,0f,0f,0f)
        ShellStyle.GLASS->LumaMaterials(MaterialKind.GLASS,.12f,1f,.045f)
    }
    return LumaTokens(LumaColors(colors),LumaShapes(shapes,
        when(style){ShellStyle.RETRO->CutCornerShape(4.dp);ShellStyle.EXPRESSIVE->RoundedCornerShape(topStart=28.dp,topEnd=16.dp,bottomEnd=28.dp,bottomStart=16.dp);ShellStyle.GLASS->RoundedCornerShape(24.dp)},
        when(style){ShellStyle.RETRO->CutCornerShape(4.dp);ShellStyle.EXPRESSIVE->RoundedCornerShape(20.dp);ShellStyle.GLASS->CircleShape}),
        LumaBorders(spec.rimWidth.dp),spec,LumaTypography(typography),
        when(style){ShellStyle.RETRO->LumaMotion(100,1f,1100f,MotionKind.LINEAR);ShellStyle.EXPRESSIVE->LumaMotion(140,.82f,450f,MotionKind.SPRING);ShellStyle.GLASS->LumaMotion(140,1f,230f,MotionKind.SPRING)},
        when(style){ShellStyle.RETRO->LumaIconStyle.WIREFRAME;ShellStyle.EXPRESSIVE->LumaIconStyle.FILLED;ShellStyle.GLASS->LumaIconStyle.OPTICAL},style,dark)
}
