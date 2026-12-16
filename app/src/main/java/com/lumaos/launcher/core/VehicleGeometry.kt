package com.lumaos.launcher.core

import kotlin.math.*

data class MeshVertex(val x:Double,val y:Double,val z:Double)
enum class VehicleMaterial{BODY,ROOF,GLASS,TRIM,HEADLIGHT,TAILLIGHT}
data class MeshFace(val vertices:List<MeshVertex>,val material:VehicleMaterial)
data class ScreenVertex(val x:Double,val y:Double,val depth:Double)
data class ProjectedFace(val points:List<ScreenVertex>,val material:VehicleMaterial,val shade:Double)

/** Original low-poly SUV geometry. No asset downloads or frame loop. */
object VehicleGeometry {
    private fun v(x:Double,y:Double,z:Double)=MeshVertex(x,y,z)
    private fun ring(w:Double,front:Double,rear:Double,z:Double)=listOf(
        v(-w*.76,front,z),v(w*.76,front,z),v(w,front+.20,z),v(w,rear-.20,z),
        v(w*.76,rear,z),v(-w*.76,rear,z),v(-w,rear-.20,z),v(-w,front+.20,z))
    private fun bridge(a:List<MeshVertex>,b:List<MeshVertex>,materials:List<VehicleMaterial>)=
        a.indices.map{i->val j=(i+1)%a.size;MeshFace(listOf(a[i],a[j],b[j],b[i]),materials[i])}
    private val body=List(8){VehicleMaterial.BODY}
    private val glass=listOf(VehicleMaterial.GLASS,VehicleMaterial.TRIM,VehicleMaterial.GLASS,VehicleMaterial.TRIM,VehicleMaterial.GLASS,VehicleMaterial.TRIM,VehicleMaterial.GLASS,VehicleMaterial.TRIM)
    val faces:List<MeshFace> = buildList{
        val bottom=ring(.47,-1.0,1.0,.07)
        val belt=ring(.51,-1.02,1.02,.32)
        val shoulder=ring(.43,-.95,.94,.44)
        val cabin=ring(.35,-.44,.65,.76)
        val base=ring(.39,-.68,.82,.44)
        addAll(bridge(bottom,belt,body))
        addAll(bridge(belt,shoulder,body))
        // Hood, trunk and side ledges around the raised cabin.
        addAll(bridge(shoulder,base,body))
        addAll(bridge(base,cabin,glass))
        add(MeshFace(cabin,VehicleMaterial.ROOF))
        for(sign in listOf(-1.0,1.0)){
            val x=sign*.28
            add(MeshFace(listOf(v(x-.09,-1.023,.25),v(x+.09,-1.023,.25),v(x+.09,-1.024,.36),v(x-.09,-1.024,.36)),VehicleMaterial.HEADLIGHT))
            add(MeshFace(listOf(v(x-.09,1.023,.25),v(x+.09,1.023,.25),v(x+.09,1.024,.35),v(x-.09,1.024,.35)),VehicleMaterial.TAILLIGHT))
        }
    }
    /** Orthographic projection from above/rear. Positive y points toward the rear. */
    fun project(p:MeshVertex,tilt:Double):ScreenVertex{
        val a=Math.toRadians(tilt.takeIf{it.isFinite()}?.coerceIn(0.0,55.0)?:0.0)
        return ScreenVertex(p.x,p.y*cos(a)-p.z*sin(a),p.y*sin(a)+p.z*cos(a))
    }
    fun projected(tilt:Double,yaw:Double=0.0):List<ProjectedFace> = faces.map{face->
        val angle=Math.toRadians(yaw.takeIf{it.isFinite()}?:0.0)
        val points=face.vertices.map{p->project(MeshVertex(p.x*cos(angle)-p.y*sin(angle),p.x*sin(angle)+p.y*cos(angle),p.z),tilt)}
        val a=face.vertices[0];val b=face.vertices[1];val c=face.vertices[2]
        val ux=b.x-a.x;val uy=b.y-a.y;val uz=b.z-a.z
        val vx=c.x-a.x;val vy=c.y-a.y;val vz=c.z-a.z
        val nx=uy*vz-uz*vy;val ny=uz*vx-ux*vz;val nz=ux*vy-uy*vx
        val norm=sqrt(nx*nx+ny*ny+nz*nz).coerceAtLeast(1e-8)
        val light=(abs(nz)*.8+abs(nx)*.35+abs(ny)*.18)/norm
        ProjectedFace(points,face.material,(.48+light*.52).coerceIn(.48,1.0))
    }.sortedBy{f->f.points.map{it.depth}.average()}
}
