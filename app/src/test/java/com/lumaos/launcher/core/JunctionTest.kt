package com.lumaos.launcher.core

import org.junit.Assert.*
import org.junit.Test

class JunctionTest {
    private val origin=Coordinates(30.0,78.0)
    private val corner=offsetPoint(origin,0.0,200.0)
    private val bend=offsetPoint(corner,90.0,60.0)
    private val exit=offsetPoint(bend,0.0,60.0)
    private val end=offsetPoint(exit,270.0,200.0)
    private val route=DrivingRoute(Destination("End","",end),listOf(origin,corner,bend,exit,end),
        listOf(RouteStep(0,"Depart",20.0),RouteStep(1,"Right",12.0,manoeuvre=ManoeuvreGlyph.RIGHT),
            RouteStep(3,"Left",20.0,manoeuvre=ManoeuvreGlyph.LEFT),
            RouteStep(4,"Arrive",0.0,manoeuvre=ManoeuvreGlyph.ARRIVAL)),520.0,52.0,"fixture")
    private val p=RouteTracker(route).update(Fix(origin,4f,30f,1000L,0f),1000L)

    @Test fun usesRouteLengthAroundBendAndOnlyImmediateSuccessor(){
        val cue=requireNotNull(followingTurn(route,p))
        assertEquals(120.0,cue.gapM,1.0)
        assertEquals(ManoeuvreGlyph.LEFT,cue.glyph)
        assertNull(followingTurn(route,p.copy(stepIndex=2)))
        val longer=route.copy(points=listOf(origin,corner,offsetPoint(corner,90.0,180.0),exit,end))
        assertNull(followingTurn(longer,p))
    }

    @Test fun suppressesUncertainOrDistantTurns(){
        assertNotNull(followingTurn(route,p.copy(turnDistanceM=250.0)))
        for(sample in listOf(p.copy(gpsLost=true),p.copy(offRoute=true),p.copy(matchAmbiguous=true),
            p.copy(arrived=true),p.copy(turnDistanceM=251.0),p.copy(remainingM=null),p.copy(stepIndex=null))){
            assertNull(followingTurn(route,sample))
        }
        val missing=route.copy(steps=route.steps.map{it.copy(manoeuvre=null)})
        assertNull(followingTurn(missing,p))
    }
}
