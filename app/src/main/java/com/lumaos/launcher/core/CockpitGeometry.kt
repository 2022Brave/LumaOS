package com.lumaos.launcher.core
enum class CockpitGeometry{PORTRAIT,WIDE,COMPACT_WIDE}
fun cockpitGeometry(width:Float,height:Float):CockpitGeometry=when{
    width>=480f&&width>height*1.18f&&height>=360f&&width>=850f->CockpitGeometry.WIDE
    width>=420f&&width>height*1.12f->CockpitGeometry.COMPACT_WIDE
    else->CockpitGeometry.PORTRAIT
}
