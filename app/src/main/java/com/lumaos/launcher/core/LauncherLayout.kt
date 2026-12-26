package com.lumaos.launcher.core

/** Balance dock rows instead of deleting destinations on narrow or cutout displays. */
fun launcherDockRows(widthDp:Float,itemCount:Int):List<Int>{
    if(itemCount<=0)return emptyList()
    val capacity=((widthDp-12f)/48f).toInt().coerceIn(1,itemCount)
    val rowCount=(itemCount+capacity-1)/capacity
    return List(rowCount){i->itemCount/rowCount+if(i<itemCount%rowCount)1 else 0}
}
