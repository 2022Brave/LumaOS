package com.lumaos.launcher.core
import org.junit.Assert.*
import org.junit.Test
class CockpitConfigTest{
    @Test fun onlySupportedMusicStylesRemain(){
        assertEquals(listOf(MusicStyle.IMMERSIVE,MusicStyle.LUMA_GLASS),MusicStyle.entries.toList())
        assertEquals(MusicStyle.IMMERSIVE,CockpitConfig().music)
        for(value in listOf(null,"EXPRESSIVE","VINYL","BENTO","MINIMAL","PULSE","unknown")){
            assertEquals(MusicStyle.IMMERSIVE,musicStyleFromPreference(value))
        }
        assertEquals(MusicStyle.IMMERSIVE,musicStyleFromPreference("IMMERSIVE"))
        assertEquals(MusicStyle.LUMA_GLASS,musicStyleFromPreference("LUMA_GLASS"))
    }
    @Test fun presetsPreserveSelectedMusicStyle(){
        for(style in MusicStyle.entries)for(preset in CockpitPreset.entries){
            assertEquals(style,presetConfig(preset,CockpitConfig(music=style)).music)
        }
    }
    @Test fun ratiosClamped(){assertEquals(0.73f,CockpitConfig(mapFraction=2f).sanitized().mapFraction,0.001f);assertEquals(0.64f,CockpitConfig(mapFraction=Float.NaN).sanitized().mapFraction,0.001f)}
    @Test fun editRequiresFreshStationaryFix(){val f=Fix(Coordinates(30.0,78.0),5f,0f,1000);assertTrue(canEditCockpit(f,2000));assertFalse(canEditCockpit(f.copy(speedKmh=15f),2000));assertFalse(canEditCockpit(f.copy(speedKmh=null),2000));assertFalse(canEditCockpit(f,15000));assertFalse(canEditCockpit(null,2000))}
    @Test fun positionClock(){val c=MediaClock(2000,10000,1000,true,1f);assertEquals(4000L,c.positionAt(3000));assertEquals(10000L,c.positionAt(20000));assertEquals(2000L,c.copy(playing=false).positionAt(3000));assertNull(c.copy(duration=0).positionAt(3000))}
    @Test fun presetsKeepDock(){val c=CockpitConfig(dock=DockSide.RIGHT);assertEquals(DockSide.RIGHT,presetConfig(CockpitPreset.HIGHWAY,c).dock);assertEquals(CockpitLayout.INSTRUMENTS,presetConfig(CockpitPreset.HIGHWAY,c).layout)}
}
