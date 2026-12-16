package com.lumaos.launcher.core
const val IMMERSIVE_IDLE_MS=5000L
/** Do not hide settings, app lists, saved places, search or other task screens. */
fun immersivePage(page:String)=page=="Cockpit"||page=="Map"||page=="Music"
