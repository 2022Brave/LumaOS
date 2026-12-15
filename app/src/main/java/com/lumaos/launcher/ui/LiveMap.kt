package com.lumaos.launcher.ui
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.lumaos.launcher.core.*
import org.maplibre.android.MapLibre
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.PropertyFactory.*
import org.json.JSONArray
import org.json.JSONObject
private fun routeJson(route:DrivingRoute?):String{
    val features=JSONArray()
    if(route!=null){
        val coordinates=JSONArray()
        route.points.forEach{coordinates.put(JSONArray().put(it.lon).put(it.lat))}
        features.put(JSONObject().put("type","Feature").put("properties",JSONObject()).put("geometry",JSONObject().put("type","LineString").put("coordinates",coordinates)))
    }
    return JSONObject().put("type","FeatureCollection").put("features",features).toString()
}
private fun pointJson(point:Coordinates?):String{
    val features=JSONArray()
    if(point!=null)features.put(JSONObject().put("type","Feature").put("properties",JSONObject()).put("geometry",JSONObject().put("type","Point").put("coordinates",JSONArray().put(point.lon).put(point.lat))))
    return JSONObject().put("type","FeatureCollection").put("features",features).toString()
}
@Composable fun LiveMap(fix:Fix?,route:DrivingRoute?,modifier:Modifier=Modifier,onPin:(Coordinates)->Unit){
    val context=LocalContext.current;val owner=LocalLifecycleOwner.current
    val latestPin by rememberUpdatedState(onPin)
    val view=remember(context){MapLibre.getInstance(context);MapView(context).apply{onCreate(null)}}
    var map by remember{mutableStateOf<MapLibreMap?>(null)}
    var ready by remember{mutableStateOf(false)}
    var follow by remember{mutableStateOf(true)}
    var headingUp by remember{mutableStateOf(false)}
    var closed by remember{mutableStateOf(false)}
    val line=remember(route){routeJson(route)}
    DisposableEffect(view,owner){
        var started=false;var resumed=false
        fun start(){if(!started){view.onStart();started=true}}
        fun resume(){start();if(!resumed){view.onResume();resumed=true}}
        fun pause(){if(resumed){view.onPause();resumed=false}}
        fun stop(){pause();if(started){view.onStop();started=false}}
        val observer=LifecycleEventObserver{_,event->when(event){
            Lifecycle.Event.ON_START->start()
            Lifecycle.Event.ON_RESUME->resume()
            Lifecycle.Event.ON_PAUSE->pause()
            Lifecycle.Event.ON_STOP->stop()
            else->Unit
        }}
        owner.lifecycle.addObserver(observer)
        if(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))start()
        if(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))resume()
        view.getMapAsync{m->
            if(!closed){
                map=m
                m.uiSettings.isCompassEnabled=true
                m.addOnMapLongClickListener{position->latestPin(Coordinates(position.latitude,position.longitude));true}
                m.setStyle(Style.Builder().fromUri("https://tiles.openfreemap.org/styles/liberty")){style->
                    if(!closed){
                        style.addSource(GeoJsonSource("luma-route",routeJson(null)))
                        style.addLayer(LineLayer("luma-route-line","luma-route").withProperties(lineColor("#2EAD86"),lineWidth(6f)))
                        style.addSource(GeoJsonSource("luma-gps",pointJson(null)))
                        style.addLayer(CircleLayer("luma-gps-dot","luma-gps").withProperties(circleColor("#5EBE97"),circleRadius(8f),circleStrokeColor("#FFFFFF"),circleStrokeWidth(2f)))
                        ready=true
                    }
                }
            }
        }
        onDispose{closed=true;owner.lifecycle.removeObserver(observer);stop();view.onDestroy()}
    }
    LaunchedEffect(ready,line){if(ready)map?.style?.getSourceAs<GeoJsonSource>("luma-route")?.setGeoJson(line)}
    LaunchedEffect(ready,fix,follow,headingUp){
        if(ready){
            map?.style?.getSourceAs<GeoJsonSource>("luma-gps")?.setGeoJson(pointJson(fix?.point))
            if(follow&&fix!=null){
                val target=LatLng(fix.point.lat,fix.point.lon)
                val zoom=map?.cameraPosition?.zoom?:0.0
                val bearing=if(headingUp)fix.bearing?.takeIf{(fix.speedKmh?:0f)>=15f}?.toDouble()?:map?.cameraPosition?.bearing?:0.0 else 0.0
                map?.animateCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.Builder().target(target).zoom(if(zoom<8)15.5 else zoom).bearing(bearing).build()),500)
            }
        }
    }
    Column(modifier){
        AndroidView(factory={view},modifier=Modifier.fillMaxWidth().weight(1f))
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
            FilterChip(selected=follow,onClick={follow=!follow},label={Text(if(follow)"Following GPS" else "Free map")})
            FilterChip(selected=headingUp,onClick={headingUp=!headingUp},label={Text(if(headingUp)"Heading up" else "North up")})
        }
        Text("© OpenStreetMap · OpenFreeMap",style=MaterialTheme.typography.labelSmall)
        if(!ready)Text("Loading map style…",style=MaterialTheme.typography.labelSmall)
        Text("Long press map to save a pin. Turn off follow before exploring.",style=MaterialTheme.typography.labelSmall)
    }
}
