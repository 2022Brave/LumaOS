package com.lumaos.launcher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import com.lumaos.launcher.core.*
import kotlin.math.roundToInt

internal data class MeshPose(val x:Float,val y:Float,val tilt:Double,val yaw:Double)

/** CPU-projected 3D geometry in a native Canvas, anchored to the measured GPS point.
 * Camera position is read in draw phase; paths are reused while the viewing angle is unchanged. */
private class MeshPaths{
    private var key:Pair<Int,Int>?=null
    private var paths:List<Pair<ProjectedFace,Path>> = emptyList()
    fun at(tilt:Double,yaw:Double):List<Pair<ProjectedFace,Path>>{
        val angles=(tilt/2).roundToInt() to (yaw/2).roundToInt()
        if(key==angles)return paths
        key=angles
        paths=VehicleGeometry.projected(angles.first*2.0,angles.second*2.0).map{face->
            face to Path().apply{
                val first=face.points.first()
                moveTo(first.x.toFloat(),first.y.toFloat())
                face.points.drop(1).forEach{lineTo(it.x.toFloat(),it.y.toFloat())}
                close()
            }
        }
        return paths
    }
}
@Composable internal fun LiveVehicleMesh(pose:State<MeshPose?>,accent:Color,modifier:Modifier=Modifier){
    val cache=remember{MeshPaths()}
    Canvas(modifier){
        val p=pose.value?:return@Canvas
        if(p.x !in -100f..(size.width+100f)||p.y !in -100f..(size.height+100f))return@Canvas
        val meshScale=24.dp.toPx()
        val faces=cache.at(p.tilt,p.yaw)
        drawOval(Color.Black.copy(alpha=.36f),Offset(p.x-meshScale*.65f,p.y-meshScale*.38f),Size(meshScale*1.3f,meshScale*.8f))
        translate(p.x,p.y){
            // Scale the original geometry, not a pre-rendered vehicle image.
            withTransform({scale(meshScale,meshScale,pivot=Offset.Zero)}){
                for((face,path) in faces){
                    val base=when(face.material){
                        VehicleMaterial.BODY->Color(0xffc5ced8)
                        VehicleMaterial.ROOF->Color(0xffeef2f6)
                        VehicleMaterial.GLASS->Color(0xff294151)
                        VehicleMaterial.TRIM->accent
                        VehicleMaterial.HEADLIGHT->Color.White
                        VehicleMaterial.TAILLIGHT->Color(0xfff05248)
                    }
                    val shade=if(face.material==VehicleMaterial.HEADLIGHT||face.material==VehicleMaterial.TAILLIGHT)1f else face.shade.toFloat()
                    drawPath(path,Color(base.red*shade,base.green*shade,base.blue*shade))
                    drawPath(path,Color(0x55303b44),style=Stroke(.018f))
                }
            }
        }
    }
}
