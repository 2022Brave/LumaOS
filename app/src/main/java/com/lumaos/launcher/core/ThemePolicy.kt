package com.lumaos.launcher.core
enum class ThemeMode(val label:String){DARK("Dark"),LIGHT("Light"),SYSTEM("System"),AUTO_NIGHT("Automatic night")}
fun darkTheme(mode:ThemeMode,systemDark:Boolean,hour:Int)=when(mode){ThemeMode.DARK->true;ThemeMode.LIGHT->false;ThemeMode.SYSTEM->systemDark;ThemeMode.AUTO_NIGHT->hour>=18||hour<6}
