package com.lumaos.launcher.core
import org.junit.Assert.*
import org.junit.Test
class VehicleGeometryTest{
    @Test fun meshHasVolumeAndMaterials(){
        val all=VehicleGeometry.faces.flatMap{it.vertices}
        assertTrue(all.maxOf{it.z}-all.minOf{it.z}>.5)
        assertTrue(VehicleGeometry.faces.any{it.material==VehicleMaterial.GLASS})
        assertTrue(VehicleGeometry.faces.all{it.vertices.size>=3})
    }
    @Test fun projectionRespondsToTilt(){
        val a=MeshVertex(.2,.5,.7)
        assertEquals(.5,VehicleGeometry.project(a,0.0).y,1e-9)
        assertNotEquals(VehicleGeometry.project(a,0.0).y,VehicleGeometry.project(a,45.0).y)
    }
    @Test fun boundedFiniteDepthSortedFaces(){
        val faces=VehicleGeometry.projected(45.0)
        assertTrue(faces.all{it.shade in .48..1.0&&it.points.all{p->p.x.isFinite()&&p.y.isFinite()&&p.depth.isFinite()}})
        val depth=faces.map{f->f.points.map{it.depth}.average()}
        assertTrue(depth.zipWithNext().all{(a,b)->a<=b})
    }
}
