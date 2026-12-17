package com.lumaos.launcher.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader

/** Original shaded vehicle sprite, generated once per style/accent, not a 3D mesh. */
internal fun vehicleSprite(density:Float,accent:Int):Bitmap{
    val d=density.coerceIn(1f,3f)
    val side=(48*d).toInt()
    val bitmap=Bitmap.createBitmap(side,side,Bitmap.Config.ARGB_8888)
    bitmap.density=(160*d).toInt()
    val canvas=Canvas(bitmap)
    canvas.scale(side/96f,side/96f)
    val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    fun fill(color:Int){paint.shader=null;paint.style=Paint.Style.FILL;paint.color=color}
    fun round(l:Float,t:Float,r:Float,b:Float,radius:Float,color:Int){fill(color);canvas.drawRoundRect(l,t,r,b,radius,radius,paint)}
    fill(0x55000000);canvas.drawOval(18f,11f,78f,88f,paint)
    for(x in listOf(22f,65f))for(y in listOf(24f,60f))round(x,y,x+9f,y+15f,3f,0xff101318.toInt())
    val body=Path().apply{moveTo(35f,9f);quadTo(48f,4f,61f,9f);quadTo(72f,16f,73f,35f);lineTo(73f,69f);quadTo(72f,84f,61f,87f);lineTo(35f,87f);quadTo(23f,84f,23f,69f);lineTo(23f,35f);quadTo(24f,16f,35f,9f);close()}
    fill(Color.WHITE);paint.shader=LinearGradient(23f,12f,73f,80f,intArrayOf(0xfff7faff.toInt(),0xffb0bac5.toInt(),0xff56616e.toInt()),floatArrayOf(0f,.48f,1f),Shader.TileMode.CLAMP);canvas.drawPath(body,paint)
    fill(0xff111b26.toInt());paint.style=Paint.Style.STROKE;paint.strokeWidth=2f;canvas.drawPath(body,paint)
    round(30f,28f,66f,45f,6f,0xff213847.toInt())
    round(32f,48f,64f,66f,5f,0xffd3dbe4.toInt())
    round(32f,69f,64f,77f,4f,0xff26343e.toInt())
    round(28f,15f,40f,20f,2f,Color.WHITE);round(56f,15f,68f,20f,2f,Color.WHITE)
    round(29f,80f,39f,84f,2f,0xffe44c48.toInt());round(57f,80f,67f,84f,2f,0xffe44c48.toInt())
    round(45f,10f,51f,23f,3f,accent)
    return bitmap
}

/** Native arrow glyph, independent of whether GPS has a valid course. */
internal fun navigationArrowSprite(density:Float,accent:Int,known:Boolean):Bitmap{
    val d=density.coerceIn(1f,3f)
    val side=(38*d).toInt()
    val bitmap=Bitmap.createBitmap(side,side,Bitmap.Config.ARGB_8888)
    bitmap.density=(160*d).toInt()
    val canvas=Canvas(bitmap)
    canvas.scale(side/76f,side/76f)
    val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    val path=Path().apply{moveTo(38f,6f);lineTo(65f,65f);lineTo(38f,51f);lineTo(11f,65f);close()}
    paint.color=0x99000000.toInt();paint.style=Paint.Style.STROKE;paint.strokeWidth=8f;paint.strokeJoin=Paint.Join.ROUND;canvas.drawPath(path,paint)
    paint.color=accent;paint.style=Paint.Style.FILL;canvas.drawPath(path,paint)
    paint.color=Color.WHITE;paint.style=Paint.Style.STROKE;paint.strokeWidth=3f;canvas.drawPath(path,paint)
    if(!known){
        // A small central ring differentiates an unoriented position glyph from a measured course.
        paint.style=Paint.Style.FILL;paint.color=0xff17212c.toInt();canvas.drawCircle(38f,36f,6f,paint)
        paint.color=Color.WHITE;paint.style=Paint.Style.STROKE;paint.strokeWidth=2f;canvas.drawCircle(38f,36f,6f,paint)
    }
    return bitmap
}

/** Symmetric measured-position glyph: no implied direction at a stop or uncertain course. */
internal fun neutralPositionSprite(density:Float,accent:Int):Bitmap{
    val d=density.coerceIn(1f,3f)
    val side=(30*d).toInt()
    val bitmap=Bitmap.createBitmap(side,side,Bitmap.Config.ARGB_8888)
    bitmap.density=(160*d).toInt()
    val canvas=Canvas(bitmap)
    val p=Paint(Paint.ANTI_ALIAS_FLAG)
    val c=side/2f
    p.color=0x55000000;canvas.drawCircle(c,c,c*.91f,p)
    p.color=Color.WHITE;canvas.drawCircle(c,c,c*.61f,p)
    p.color=accent;canvas.drawCircle(c,c,c*.45f,p)
    return bitmap
}
