package com.lumaos.launcher.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.lumaos.launcher.core.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RoutingManoeuvreTest{
    private val destination=Destination("End","",Coordinates(.002,0.0))
    @Test fun osrmMissingExitDoesNotBecomeExitOne(){
        val json=JSONObject("""{
          "distance":222.0,"duration":30.0,"legs":[{"steps":[
          {"duration":10.0,"name":"Main Road","maneuver":{"type":"depart"},
           "geometry":{"coordinates":[[0.0,0.0],[0.0,0.001]]}},
          {"duration":20.0,"name":"Ring Road","maneuver":{"type":"roundabout","modifier":"right"},
           "geometry":{"coordinates":[[0.0,0.001],[0.0,0.002]]}},
          {"duration":0.0,"maneuver":{"type":"arrive"},"geometry":{"coordinates":[[0.0,0.002]]}}
          ]}]}""")
        val route=Routing().parseOsrm(json,destination)
        assertEquals(3,route.points.size)
        assertEquals(1,route.steps[1].pointIndex)
        assertEquals("Enter the roundabout",route.steps[1].instruction)
        assertEquals(ManoeuvreGlyph.ROUNDABOUT,route.steps[1].manoeuvre)
        assertEquals(ManoeuvreGlyph.ARRIVAL,route.steps.last().manoeuvre)
    }
    @Test fun valhallaRampDirectionSurvivesNarrativeWithoutDirection(){
        val json=JSONObject("""{
          "status":0,"summary":{"length":0.222,"time":30.0},
          "legs":[{"shape":"??o}@?o}@?","maneuvers":[
            {"type":1,"begin_shape_index":0,"instruction":"Start","time":10.0},
            {"type":19,"begin_shape_index":1,"instruction":"Take the ramp toward Delhi","time":20.0,"street_names":["NH 24"]},
            {"type":4,"begin_shape_index":2,"instruction":"Arrive","time":0.0}
          ]}]}""")
        val route=Routing().parseTrip(json,destination)
        assertEquals(3,route.points.size)
        assertEquals("Take the ramp toward Delhi",route.steps[1].instruction)
        assertEquals("NH 24",route.steps[1].roadName)
        assertEquals(ManoeuvreGlyph.SLIGHT_LEFT,route.steps[1].manoeuvre)
        assertEquals(ManoeuvreGlyph.ARRIVAL,route.steps.last().manoeuvre)
    }
}
