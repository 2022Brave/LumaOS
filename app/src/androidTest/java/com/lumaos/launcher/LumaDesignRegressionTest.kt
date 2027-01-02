package com.lumaos.launcher

import androidx.compose.ui.graphics.luminance
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.lumaos.launcher.ui.ShellStyle
import com.lumaos.launcher.ui.palettes
import com.lumaos.launcher.ui.ambientPaletteIndices
import com.lumaos.launcher.ui.design.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LumaDesignRegressionTest {
    @Test fun themeTokensHaveDistinctMaterialsAndMotion(){
        val retro=createLumaTokens(17,true,ShellStyle.RETRO)
        val expressive=createLumaTokens(2,true,ShellStyle.EXPRESSIVE)
        val glass=createLumaTokens(20,true,ShellStyle.GLASS)
        assertEquals(MaterialKind.VFD,retro.materials.kind)
        assertEquals(MaterialKind.TONAL,expressive.materials.kind)
        assertEquals(MaterialKind.GLASS,glass.materials.kind)
        assertEquals(MotionKind.LINEAR,retro.motion.kind)
        assertEquals(1f,glass.motion.damping,0.001f)
        assertNotEquals(retro.shapes.panel,expressive.shapes.panel)
        assertNotEquals(expressive.shapes.control,glass.shapes.control)
        assertEquals(3,listOf(retro.colors.scheme.background,expressive.colors.scheme.background,glass.colors.scheme.background).distinct().size)
    }
    @Test fun primaryActionInkRemainsReadableAcrossPalettes(){
        for(style in ShellStyle.entries)for(index in palettes.indices){
            val c=createLumaTokens(index,true,style).colors.scheme
            val a=c.primary.luminance()
            val b=c.onPrimary.luminance()
            val contrast=(maxOf(a,b)+.05f)/(minOf(a,b)+.05f)
            assertTrue("$style palette $index: $contrast",contrast>=4.5f)
        }
    }
    @Test fun materialPalettesPreserveExistingPreferenceIndices(){
        assertEquals("Electric Midnight",palettes[20].name)
        assertEquals(listOf("Liquid Chrome","Silk Phosphor","Acid Cream","Clay"),palettes.drop(21).map{it.name})
        assertTrue(ambientPaletteIndices.containsAll((21..24).toList()))
        for(style in ShellStyle.entries)for(index in 21..24){
            val c=createLumaTokens(index,false,style).colors.scheme
            val a=c.primary.luminance();val b=c.onPrimary.luminance()
            assertTrue("$style palette $index daylight",(maxOf(a,b)+.05f)/(minOf(a,b)+.05f)>=4.5f)
        }
    }
}
