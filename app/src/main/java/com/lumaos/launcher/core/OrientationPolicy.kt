package com.lumaos.launcher.core

/** Duration of the small noncritical chrome settle after Android rotation. */
fun orientationTransitionMillis(level:Int)=when{
    level<=0->0
    level==1->140
    level==2->260
    else->420
}

/** Coarse configuration class: keyboard/inset changes must not restart a transition. */
data class ContinuityClass(val orientation:Int,val widthClass:Int)
fun continuityClass(orientation:Int,widthDp:Int)=ContinuityClass(orientation,when{
    widthDp>=850->3
    widthDp>=600->2
    widthDp>=480->1
    else->0
})
fun continuityChanged(previous:ContinuityClass,current:ContinuityClass):Boolean=
    previous.orientation!=0&&current.orientation!=0&&previous!=current
fun continuityOffsetDp(level:Int)=when{
    level<=0->0f
    level==1->4f
    level==2->8f
    else->12f
}

/** Keep rotation polish independent from the native map's zero-motion layout.
 * Only lightweight chrome may settle; constrained devices and reduced-motion settings snap. */
fun continuityChromeLevel(page:String,budget:MotionBudget,device:DeviceBudget):Int{
    if(page !in setOf("Cockpit","Map","Music"))return 0
    if(!device.systemAnimations||device.lowRam||device.memoryMb in 1L..4096L||device.powerSave||device.thermal>=2)return 0
    return budget.level.coerceIn(0,2)
}
