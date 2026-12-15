package com.lumaos.launcher.ui
import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import kotlin.math.*
/** Sample only a bounded grid; no network lookup or allocation of a second full bitmap. */
fun artworkAccent(bitmap:Bitmap?):Color?{
    if(bitmap==null||bitmap.isRecycled)return null
    return runCatching{
        var r=0.0;var g=0.0;var b=0.0;var total=0.0
        for(y in 0 until 12)for(x in 0 until 12){
            val pixel=bitmap.getPixel((x*(bitmap.width-1))/11,(y*(bitmap.height-1))/11)
            val red=android.graphics.Color.red(pixel)/255.0
            val green=android.graphics.Color.green(pixel)/255.0
            val blue=android.graphics.Color.blue(pixel)/255.0
            val hi=maxOf(red,green,blue);val lo=minOf(red,green,blue)
            val weight=(hi-lo)*hi*(android.graphics.Color.alpha(pixel)/255.0)
            if(weight>0.03){r+=red*weight;g+=green*weight;b+=blue*weight;total+=weight}
        }
        if(total<0.1)null else{
            val red=r/total;val green=g/total;val blue=b/total
            // Lighten for dark UI; use black on the accent for legibility.
            Color((red*.55+.45).toFloat(),(green*.55+.45).toFloat(),(blue*.55+.45).toFloat())
        }
    }.getOrNull()
}
