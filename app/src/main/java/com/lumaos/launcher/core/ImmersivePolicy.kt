package com.lumaos.launcher.core
const val IMMERSIVE_IDLE_MS=10000L
/** Do not hide settings, app lists, saved places, search or other task screens. */
fun immersivePage(page:String)=page=="Cockpit"||page=="Map"||page=="Music"

/** Visibility and layout are separate: map content can stay expanded while controls overlay it. */
fun immersiveOverlayPage(page:String)=page=="Map"||page=="Cockpit"
fun revealAfterGesture(eligible:Boolean,touching:Boolean)=eligible&&!touching
