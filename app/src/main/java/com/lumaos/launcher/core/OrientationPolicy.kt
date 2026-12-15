package com.lumaos.launcher.core

/** Duration of the small noncritical chrome settle after Android rotation. */
fun orientationTransitionMillis(level:Int)=when{
    level<=0->0
    level==1->140
    level==2->260
    else->420
}
