package com.lumaos.launcher.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

data class Palette(val name:String,val background:Long,val surface:Long,val container:Long,val accent:Long,val text:Long)
val palettes=listOf(
    Palette("Škoda Signature",0xff000000,0xff14211b,0xff284c3d,0xff5ebe97,0xffd6f7e8),
    Palette("Midnight Emerald",0xff071d16,0xff0e3b2e,0xff174d38,0xff5ebe97,0xffd6f7e8),
    Palette("Blood Moon",0xff240a12,0xff4a1020,0xff7a1f3d,0xffe87991,0xfff9d5de),
    Palette("Cyber Abyss",0xff080f24,0xff102b55,0xff164b9a,0xff72b9f5,0xffd9eeff),
    Palette("Toxic Fallout",0xff0f1f17,0xff263d20,0xff4b681f,0xffc5e66b,0xfff1ffd5),
    Palette("Solar Flare",0xff241000,0xff542300,0xff914000,0xffffb13b,0xffffe7ae),
    Palette("Neon Requiem",0xff21091d,0xff50113e,0xff8d1e68,0xfff18bcb,0xfffbe0f1),
    Palette("Chrome Storm",0xff101316,0xff282d32,0xff505961,0xffc1cad2,0xfff1f4f6),
    Palette("Crimson Eclipse",0xff1c080d,0xff400d18,0xff70152b,0xffd9687d,0xfff2c5cd),
    Palette("Abyssal Teal",0xff061b20,0xff0a3540,0xff116071,0xff65c6ce,0xffd5f4f2)
)
val makes=listOf("Generic","Škoda","Volkswagen","Audi","BMW","Mercedes-Benz","Porsche","Lamborghini","Tata","Mahindra","Hyundai","Kia","Toyota","Honda","Maruti Suzuki")
val defaultPalettes=listOf(7,0,3,8,3,9,8,4,3,8,3,9,8,8,3)
object LumaMotion {
    fun <T> spatial()=spring<T>(dampingRatio=0.82f,stiffness=Spring.StiffnessMediumLow)
    fun <T> feedback()=spring<T>(dampingRatio=Spring.DampingRatioNoBouncy,stiffness=Spring.StiffnessMedium)
}
@Composable
fun LumaTheme(index: Int, dark:Boolean=true, content: @Composable () -> Unit) {
    val p=palettes[index.coerceIn(palettes.indices)]
    val colors=if(dark)darkColorScheme(primary=Color(p.accent),onPrimary=Color(0xff07100c),primaryContainer=Color(p.container),onPrimaryContainer=Color(p.text),secondary=Color(p.text),background=Color(p.background),onBackground=Color(p.text),surface=Color(p.surface),onSurface=Color(p.text),surfaceVariant=Color(p.container),onSurfaceVariant=Color(p.text)) else lightColorScheme(primary=androidx.compose.ui.graphics.lerp(Color.Black,Color(p.container),0.80f),onPrimary=Color.White,primaryContainer=androidx.compose.ui.graphics.lerp(Color.White,Color(p.accent),0.28f),onPrimaryContainer=Color(0xff101b15),background=Color(0xfff7f8f6),onBackground=Color(0xff17211b),surface=Color(0xfff0f3ef),onSurface=Color(0xff17211b),surfaceVariant=Color(0xffe2e8e2),onSurfaceVariant=Color(0xff39453e))
    MaterialTheme(colorScheme=colors,shapes=Shapes(extraSmall=RoundedCornerShape(12.dp),small=RoundedCornerShape(18.dp),medium=RoundedCornerShape(24.dp),large=RoundedCornerShape(30.dp),extraLarge=RoundedCornerShape(36.dp)),content=content)
}
