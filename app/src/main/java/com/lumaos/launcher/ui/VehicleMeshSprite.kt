package com.lumaos.launcher.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import com.lumaos.launcher.core.*

/** Rasterize real 3D geometry only when visual mode/density/theme changes.
 * MapLibre still positions and rotates this cached image as a symbol, not a live mesh. */
internal fun vehicleMeshSprite(density:Float,accent:Int,perspective:Boolean):Bitmap{
    val d=density.coerceIn(1f,3f)
    val side=(56*d).toInt()
    val bitmap=Bitmap.createBitmap(side,side,Bitmap.Config.ARGB_8888)
    bitmap.density=(160*d).toInt()
    val canvas=Canvas(bitmap)
    canvas.scale(side/100f,side/100f)
    val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    val tilt=preferredMapTilt(perspective)
    val faces=VehicleGeometry.projected(tilt)
    val all=faces.flatMap{it.points}
    val minX=all.minOf{it.x};val maxX=all.maxOf{it.x}
    val minY=all.minOf{it.y};val maxY=all.maxOf{it.y}
    val scale=minOf(66/(maxX-minX),85/(maxY-minY)).toFloat()
    val cx=(minX+maxX)/2;val cy=(minY+maxY)/2
    fun x(p:ScreenVertex)=50f+((p.x-cx)*scale).toFloat()
    fun y(p:ScreenVertex)=50f+((p.y-cy)*scale).toFloat()
    paint.color=0x26000000;canvas.drawOval(22f,25f,78f,94f,paint)
    paint.color=0x66000000;canvas.drawOval(29f,31f,71f,88f,paint)
    // Dark wheel silhouettes under the body. Keep cached sprite cheap on the head unit.
    paint.color=0xff101418.toInt()
    for(sign in listOf(-1,1)){
        val left=50f+sign*20f-5f
        canvas.drawRoundRect(left,26f,left+10f,45f,3f,3f,paint)
        canvas.drawRoundRect(left,61f,left+10f,80f,3f,3f,paint)
    }
    for(face in faces){
        val path=Path().apply{moveTo(x(face.points.first()),y(face.points.first()));face.points.drop(1).forEach{lineTo(x(it),y(it))};close()}
        val color=when(face.material){
            VehicleMaterial.BODY->0xffc5ced8.toInt()
            VehicleMaterial.ROOF->0xffeef2f6.toInt()
            VehicleMaterial.GLASS->0xff294151.toInt()
            VehicleMaterial.TRIM->accent
            VehicleMaterial.HEADLIGHT->Color.WHITE
            VehicleMaterial.TAILLIGHT->0xfff05248.toInt()
        }
        val shade=if(face.material==VehicleMaterial.HEADLIGHT||face.material==VehicleMaterial.TAILLIGHT)1.0 else face.shade
        paint.color=Color.rgb((Color.red(color)*shade).toInt(),(Color.green(color)*shade).toInt(),(Color.blue(color)*shade).toInt())
        paint.style=Paint.Style.FILL;canvas.drawPath(path,paint)
        paint.color=if(face.material==VehicleMaterial.GLASS)0x88445d70.toInt() else 0x55203038
        paint.style=Paint.Style.STROKE;paint.strokeWidth=.55f;canvas.drawPath(path,paint)
        paint.style=Paint.Style.FILL
    }
    return bitmap
}
