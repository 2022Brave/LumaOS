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

/** Shaded automotive chevron arrow cached once per (density, accent). Costs zero ongoing GPU work. */
internal fun navigationArrowSprite(density:Float,accent:Int,known:Boolean):Bitmap{
    val d=density.coerceIn(1f,3f)
    val side=(44*d).toInt()
    val bitmap=Bitmap.createBitmap(side,side,Bitmap.Config.ARGB_8888)
    bitmap.density=(160*d).toInt()
    val canvas=Canvas(bitmap)
    canvas.scale(side/88f,side/88f)
    val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    val outer=Path().apply{moveTo(44f,7f);lineTo(74f,74f);lineTo(44f,58f);lineTo(14f,74f);close()}
    // Subtle halo shadow and accent ground glow.
    paint.style=Paint.Style.FILL
    paint.color=0x55000000
    canvas.save();canvas.translate(0f,3f);canvas.drawPath(outer,paint);canvas.restore()
    paint.style=Paint.Style.STROKE;paint.strokeJoin=Paint.Join.ROUND;paint.strokeWidth=7f
    paint.color=Color.argb(68,Color.red(accent),Color.green(accent),Color.blue(accent))
    canvas.drawPath(outer,paint)
    // Dual-facet body for crisp depth against dark or daylight maps.
    val leftFacet=Path().apply{moveTo(44f,7f);lineTo(44f,58f);lineTo(14f,74f);close()}
    val rightFacet=Path().apply{moveTo(44f,7f);lineTo(74f,74f);lineTo(44f,58f);close()}
    paint.style=Paint.Style.FILL
    paint.shader=LinearGradient(18f,10f,44f,68f,intArrayOf(0xffffffff.toInt(),0xffdde5eb.toInt()),null,Shader.TileMode.CLAMP)
    canvas.drawPath(leftFacet,paint)
    paint.shader=LinearGradient(44f,10f,72f,68f,intArrayOf(0xffd0dae2.toInt(),0xff8e9ba6.toInt()),null,Shader.TileMode.CLAMP)
    canvas.drawPath(rightFacet,paint)
    paint.shader=null
    // Theme-accent inner core chevron.
    val core=Path().apply{moveTo(44f,19f);lineTo(62f,61f);lineTo(44f,51f);lineTo(26f,61f);close()}
    paint.color=accent;paint.style=Paint.Style.FILL;canvas.drawPath(core,paint)
    // Specular spine highlight and dark crisp outline.
    paint.style=Paint.Style.STROKE;paint.strokeWidth=2.6f;paint.strokeJoin=Paint.Join.ROUND
    paint.color=0xcc10151a.toInt();canvas.drawPath(outer,paint)
    paint.strokeWidth=1.8f;paint.color=0xccffffff.toInt();canvas.drawLine(44f,10f,44f,52f,paint)
    if(!known){
        // Central ring distinguishes an unoriented measured fix from a moving heading course.
        paint.style=Paint.Style.FILL;paint.color=0xff121920.toInt();canvas.drawCircle(44f,42f,7.5f,paint)
        paint.color=Color.WHITE;paint.style=Paint.Style.STROKE;paint.strokeWidth=2.4f;canvas.drawCircle(44f,42f,7.5f,paint)
    }
    return bitmap
}

/** Ringed arrow indicates a measured position without a measured direction. The map layer is screen-aligned. */
internal fun neutralPositionSprite(density:Float,accent:Int):Bitmap=
    navigationArrowSprite(density,accent,false)
