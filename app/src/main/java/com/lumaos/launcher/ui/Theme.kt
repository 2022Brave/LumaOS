package com.lumaos.launcher.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.Font
import com.lumaos.launcher.R

data class Palette(val name:String,val background:Long,val surface:Long,val container:Long,val accent:Long,val text:Long)
enum class ShellStyle(val label:String){RETRO("Retro VFD"),EXPRESSIVE("Material 3 Expressive"),GLASS("Water Drop Glass")}
val LocalRetro=staticCompositionLocalOf{true}
val LocalShellStyle=staticCompositionLocalOf{ShellStyle.GLASS}
internal val LumaSans=FontFamily(Font(R.font.luma_regular,FontWeight.Normal),Font(R.font.luma_bold,FontWeight.Bold))
internal val LumaMono=FontFamily(Font(R.font.luma_mono,FontWeight.Normal))
val LocalMonochrome=staticCompositionLocalOf{false}
val palettes=listOf(
    Palette("Emerald",0xff000000,0xff0c1c16,0xff174333,0xff00e887,0xffeffbf6),
    Palette("Midnight Emerald",0xff030a07,0xff0b241b,0xff124532,0xff00e887,0xffeffbf6),
    Palette("Blood Moon",0xff090305,0xff211014,0xff5a1827,0xffff3157,0xfffff0f2),
    Palette("Cyber Abyss",0xff080f24,0xff102b55,0xff164b9a,0xff00d5ff,0xffd9eeff),
    Palette("Toxic Fallout",0xff0f1f17,0xff263d20,0xff4b681f,0xffc5e66b,0xfff1ffd5),
    Palette("Solar Flare",0xff241000,0xff542300,0xff914000,0xffffb13b,0xffffe7ae),
    Palette("Neon Requiem",0xff21091d,0xff50113e,0xff8d1e68,0xfff18bcb,0xfffbe0f1),
    Palette("Chrome Storm",0xff101316,0xff282d32,0xff505961,0xffc1cad2,0xfff1f4f6),
    Palette("Crimson Eclipse",0xff1c080d,0xff400d18,0xff70152b,0xffd9687d,0xfff2c5cd),
    Palette("Abyssal Teal",0xff01090c,0xff0b2229,0xff0b4651,0xff00e5c3,0xffecfcff),
    Palette("Glacier Blue",0xff0a1f44,0xff0d3e7c,0xff1579e6,0xffb9deff,0xffeaf6ff),
    Palette("Indigo Night",0xff0b0f2b,0xff1a1f5a,0xff3a43d6,0xff8b8eff,0xfff2f4ff),
    Palette("Mint Chocolate",0xff3b1f14,0xff6b3a24,0xffa67b5b,0xffb3e6c7,0xfff4fff8),
    Palette("Tropical Aqua",0xff004d4d,0xff007e7a,0xff00b3a6,0xffa6f4ea,0xffe8fffb),
    Palette("Cherry Cola",0xff2b010b,0xff540012,0xff8f001a,0xffff6b7a,0xffffe7ea),
    Palette("Teal Ocean",0xff062c30,0xff0b6b6e,0xff0fa3a8,0xff82ece4,0xffd9faf6),
    Palette("Champagne Gold",0xff2e1a05,0xff5c3311,0xffa66b2e,0xfff2d7a4,0xfffff5e1),
    Palette("Retro Amber",0xff140e05,0xff241b0d,0xff47331a,0xffffb52c,0xffffedce),
    Palette("Phosphor Green",0xff04100a,0xff0e2016,0xff234a32,0xffa1ff49,0xffe7f5db),
    Palette("Monochrome",0xff000000,0xff171717,0xff363636,0xffd9d9d9,0xfff5f5f5),
    Palette("Electric Midnight",0xff08091c,0xff141843,0xff25244b,0xff00dfff,0xfff4f6ff)
)
val makes=listOf("Generic","Škoda","Volkswagen","Audi","BMW","Mercedes-Benz","Porsche","Lamborghini","Tata","Mahindra","Hyundai","Kia","Toyota","Honda","Maruti Suzuki")
internal val ambientPaletteIndices=listOf(1,2,3,5,6,7,9,11,17,18,19,20)
internal fun ambientPaletteName(index:Int)=palettes[index.coerceIn(palettes.indices)].name
val defaultPalettes=listOf(7,0,3,8,3,9,8,4,3,8,3,9,8,8,3)
object LumaMotion {
    fun <T> spatial()=spring<T>(dampingRatio=0.82f,stiffness=Spring.StiffnessMediumLow)
    fun <T> feedback()=spring<T>(dampingRatio=Spring.DampingRatioNoBouncy,stiffness=Spring.StiffnessMedium)
}
val LocalLumaDark=staticCompositionLocalOf{true}
private fun contrastInk(color:Color)=if(color.luminance()>.179f)Color.Black else Color.White
private fun darkenForLight(color:Color):Color{var c=color;repeat(20){if(c.luminance()>.16f)c=lerp(c,Color.Black,.12f)};return c}
@Composable
fun LumaTheme(index: Int, dark:Boolean=true, style:ShellStyle=ShellStyle.EXPRESSIVE, content: @Composable () -> Unit) {
    val p=palettes[index.coerceIn(palettes.indices)]
    val accent=Color(p.accent)
    // Dark mode is near-black for every palette; retain colour in accents and restrained surfaces.
    val bg=lerp(Color.Black,Color(p.background),if(style==ShellStyle.GLASS).42f else .18f)
    val fg=lerp(Color.White,Color(p.text),.35f)
    val surface=lerp(if(style==ShellStyle.RETRO)Color(0xff090B09) else Color(0xff101316),Color(p.surface),if(style==ShellStyle.GLASS).56f else .38f)
    val container=lerp(surface,Color(p.container),.30f)
    val low=androidx.compose.ui.graphics.lerp(bg,surface,.55f)
    val high=androidx.compose.ui.graphics.lerp(surface,accent,.10f)
    val outline=androidx.compose.ui.graphics.lerp(surface,fg,.40f)
    val lightAccent=darkenForLight(accent)
    val pale=androidx.compose.ui.graphics.lerp(Color.White,accent,.17f)
    val colors=remember(index,dark,style){if(dark)darkColorScheme(
        primary=accent,onPrimary=contrastInk(accent),primaryContainer=container,onPrimaryContainer=fg,
        secondary=fg,onSecondary=bg,secondaryContainer=high,onSecondaryContainer=fg,
        tertiary=accent,onTertiary=bg,tertiaryContainer=container,onTertiaryContainer=fg,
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
    }}
    val shapes=remember(style){when(style){
        ShellStyle.RETRO->Shapes(extraSmall=CutCornerShape(3.dp),small=CutCornerShape(5.dp),medium=CutCornerShape(8.dp),large=CutCornerShape(12.dp),extraLarge=CutCornerShape(16.dp))
        ShellStyle.EXPRESSIVE->Shapes(extraSmall=RoundedCornerShape(8.dp),small=RoundedCornerShape(16.dp),medium=RoundedCornerShape(24.dp),
            large=RoundedCornerShape(topStart=32.dp,topEnd=16.dp,bottomStart=16.dp,bottomEnd=32.dp),
            extraLarge=RoundedCornerShape(topStart=40.dp,topEnd=24.dp,bottomStart=24.dp,bottomEnd=40.dp))
        ShellStyle.GLASS->Shapes(extraSmall=RoundedCornerShape(12.dp),small=RoundedCornerShape(18.dp),medium=RoundedCornerShape(24.dp),large=RoundedCornerShape(30.dp),extraLarge=RoundedCornerShape(36.dp))
    }}
    val typography=remember(style){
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
    CompositionLocalProvider(LocalLumaDark provides dark,LocalShellStyle provides style,LocalRetro provides (style==ShellStyle.RETRO),LocalMonochrome provides (p.name=="Monochrome")){MaterialTheme(colorScheme=colors,shapes=shapes,typography=typography){CompositionLocalProvider(LocalContentColor provides colors.onBackground,content=content)}}
}
