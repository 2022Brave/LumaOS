package com.lumaos.launcher.ui
import androidx.compose.foundation.layout.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.ensureActive
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.foundation.background
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lumaos.launcher.data.OfflineAssets
import android.net.Uri
import java.io.File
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
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.PropertyFactory.*
import org.json.JSONArray
import org.json.JSONObject
private fun markerJson(point:Coordinates?,bearing:Double?):String{
    val features=JSONArray()
    if(point!=null){
        val properties=JSONObject().put("bearing",bearing?:0.0).put("sprite",if(bearing==null)"luma-neutral-arrow" else "luma-vehicle")
        features.put(JSONObject().put("type","Feature").put("properties",properties).put("geometry",JSONObject().put("type","Point").put("coordinates",JSONArray().put(point.lon).put(point.lat))))
    }
    return JSONObject().put("type","FeatureCollection").put("features",features).toString()
}
private class InstalledRoute(val generation:Int,val plan:RouteRenderPlan){
    var firstCompleteChunk=Int.MAX_VALUE
}
private val completeRouteLayers=listOf("luma-complete-casing","luma-complete-halo","luma-complete-line")
private fun chunkFilter(first:Int)=Expression.gte(Expression.get("chunk"),Expression.literal(first))
/** Only the three intact-chunk layers share this filter; the partial source is separate. */
private fun setUpcomingFilter(style:Style,first:Int){
    completeRouteLayers.forEach{id->style.getLayerAs<LineLayer>(id)?.setFilter(chunkFilter(first))}
}
val LiveMapIdentity=SemanticsPropertyKey<Int>("LiveMapIdentity")
val LocalMapViewport=staticCompositionLocalOf<MapViewportMemory?>{null}
val LocalImmersiveMap=compositionLocalOf{false}
val LocalExperimentalMapEffects=compositionLocalOf{false}
val LocalMapTextureSurface=compositionLocalOf{false}
val LocalMapCameraMotionLevel=compositionLocalOf<Int?>{null}
val LocalMapNightDim=compositionLocalOf{0}

@Composable fun LiveMap(fix:Fix?,route:DrivingRoute?,modifier:Modifier=Modifier,onPin:(Coordinates)->Unit){
    LiveMap(fix,route,modifier,progress=null,onPin=onPin)
}
@Composable fun LiveMap(fix:Fix?,route:DrivingRoute?,modifier:Modifier=Modifier,progress:Progress?,destinationReview:Destination?=null,onPin:(Coordinates)->Unit){
    val context=LocalContext.current
    val offline by remember{OfflineAssets.get(context)}.state.collectAsStateWithLifecycle()
    val localPath=offline.mapPath.takeIf{offline.mapEnabled}
    // Preserve the tested v2.1.2 renderer lifetime when basemap sources change.
    LiveMapInstance(fix,route,modifier,onPin,localPath,progress,destinationReview)
}
@Composable private fun LiveMapInstance(fix:Fix?,route:DrivingRoute?,modifier:Modifier,onPin:(Coordinates)->Unit,localPath:String?,progress:Progress?,destinationReview:Destination?){
    val context=LocalContext.current;val owner=LocalLifecycleOwner.current
    val latestPin by rememberUpdatedState(onPin)
    val latestFix by rememberUpdatedState(fix)
    val latestRoute by rememberUpdatedState(route)
    val latestReview by rememberUpdatedState(destinationReview)
    val localViewport=remember{MapViewportMemory()}
    val viewport=LocalMapViewport.current?:localViewport
    val motion=LocalMotionBudget.current
    val currentMotion by rememberUpdatedState(LocalMapCameraMotionLevel.current?:motion.level)
    val routeColor=MaterialTheme.colorScheme.primary.toArgb()
    val latestRouteColor by rememberUpdatedState(routeColor)
    val dark=LocalLumaDark.current
    val texture=LocalMapTextureSurface.current
    val modern=LocalLumaV4.current
    // Choose once per native view. TextureView integrates with Compose overlays on capable phones;
    // retain the less expensive SurfaceView on the Android 11 / 4GB head unit.
    val view=remember(context){MapLibre.getInstance(context);MapView(context,org.maplibre.android.maps.MapLibreMapOptions.createFromAttributes(context).textureMode(texture)).apply{onCreate(null)}}
    var map by remember{mutableStateOf<MapLibreMap?>(null)}
    var ready by remember{mutableStateOf(false)}
    var styleTimedOut by remember{mutableStateOf(false)}
    var styleRetry by remember{mutableIntStateOf(0)}
    var follow by rememberSaveable{mutableStateOf(true)}
    var autoZoom by rememberSaveable{mutableStateOf(true)}
    var headingUp by rememberSaveable{mutableStateOf(true)}
    var perspective by rememberSaveable{mutableStateOf(false)}
    var savedZoom by rememberSaveable{mutableStateOf(15.5)}
    var savedLat by rememberSaveable{mutableStateOf<Double?>(null)}
    var savedLon by rememberSaveable{mutableStateOf<Double?>(null)}
    var savedBearing by rememberSaveable{mutableStateOf(0.0)}
    var savedTilt by rememberSaveable{mutableStateOf(0.0)}
    var closed by remember{mutableStateOf(false)}
    val retirement=remember(view){MapRetirement(view)}
    val cameraTracking=remember{MapTracking()}
    var firstCamera by remember{mutableStateOf(true)}
    var viewportHeight by remember{mutableIntStateOf(0)}
    var viewportWidth by remember{mutableIntStateOf(0)}
    var displayBearing by remember{mutableStateOf<Double?>(null)}
    val markerHeadingTracking=remember{HeadingTracking()}
    // Deduplicate native-source writes even when Location timestamps advance once per second.
    val sourceUpdates=remember{MapSourceUpdates()}
    var installedRoute by remember{mutableStateOf<InstalledRoute?>(null)}
    val meshPose=remember{mutableStateOf<MeshPose?>(null)}
    val markerTracking=remember{MarkerTracking()}
    val hardware=LocalView.current.isHardwareAccelerated
    val experimental=LocalExperimentalMapEffects.current
    val liveMesh=experimental&&perspective&&Build.VERSION.SDK_INT>=33&&hardware&&motion.level>=2
    val latestLiveMesh by rememberUpdatedState(liveMesh)
    var cameraMoving by remember{mutableStateOf(false)}
    var idleRevision by remember{mutableIntStateOf(0)}
    val localBackdrop=remember{MapBackdropState()}
    val backdrop=LocalMapBackdropState.current?:localBackdrop
    val backdropOwner=remember(view){Any()}
    DisposableEffect(backdrop,backdropOwner){
        backdrop.claim(backdropOwner)
        onDispose{backdrop.release(backdropOwner)}
    }
    var mapBounds by remember{mutableStateOf<BackdropBounds?>(null)}
    var resumedForGlass by remember{mutableStateOf(false)}
    var capturePending by remember{mutableStateOf(false)}
    var lastCaptureAt by remember{mutableLongStateOf(-5000L)}
    val immersive=LocalImmersiveMap.current
    val opticalLevel=LocalOpticalLevel.current
    val pixelBudget=LocalMapOpticalPixels.current
    val nightDimAlpha=mapNightDimAlpha(LocalMapNightDim.current,dark)
    val opticsRequested=LocalWaterDropMapOptics.current&&route==null&&destinationReview==null&&!immersive&&resumedForGlass
    val latestOpticsRequested by rememberUpdatedState(opticsRequested)
    val glassAllowed=opticsRequested&&mapBounds!=null&&
        mapGlassCaptureAllowed(Build.VERSION.SDK_INT,opticalLevel,viewportWidth,viewportHeight,hardware,cameraMoving,pixelBudget)
    val latestGlassAllowed by rememberUpdatedState(glassAllowed)
    val renderDistance=routeRenderDistance(route,progress)
    val density=context.resources.displayMetrics.density
    val marker=remember(density,routeColor){navigationArrowSprite(density,routeColor,true)}
    val neutralMarker=remember(density,routeColor){neutralPositionSprite(density,routeColor)}
    val latestNeutralMarker by rememberUpdatedState(neutralMarker)
    val latestMarker by rememberUpdatedState(marker)
    fun applyViewport(m:MapLibreMap,v:MapViewport){
        m.moveCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.Builder().target(LatLng(v.point.lat,v.point.lon)).zoom(v.zoom).bearing(v.bearing).tilt(v.tilt).build()))
    }
    fun captureViewport(m:MapLibreMap){
        val camera=m.cameraPosition
        val point=camera.target?:return
        if(camera.zoom<3.0)return
        viewport.remember(Coordinates(point.latitude,point.longitude),camera.zoom,camera.bearing,camera.tilt)
        savedLat=point.latitude;savedLon=point.longitude;savedZoom=camera.zoom;savedBearing=camera.bearing;savedTilt=camera.tilt
    }
    fun updateMeshPose(m:MapLibreMap){
        val current=latestFix
        val heading=vehicleMarkerHeading(current)
        if(!latestLiveMesh||current==null||heading==null){meshPose.value=null;return}
        val p=m.projection.toScreenLocation(LatLng(current.point.lat,current.point.lon))
        val camera=m.cameraPosition
        if(!p.x.isFinite()||!p.y.isFinite()){meshPose.value=null;return}
        meshPose.value=MeshPose(p.x,p.y,camera.tilt,blendHeading(camera.bearing,displayBearing?:heading,1.0)-camera.bearing)
    }
    DisposableEffect(view,owner){
        var started=false;var resumed=false
        fun start(){if(!closed&&!started){view.onStart();started=true}}
        fun resume(){if(!closed){start();if(!resumed){view.onResume();resumed=true;resumedForGlass=true}}}
        fun pause(){if(resumed){resumedForGlass=false;backdrop.invalidate(backdropOwner);view.onPause();resumed=false}}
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
        var moveListener:MapLibreMap.OnCameraMoveListener?=null
        var idleListener:MapLibreMap.OnCameraIdleListener?=null
        var startedListener:MapLibreMap.OnCameraMoveStartedListener?=null
        var pinListener:MapLibreMap.OnMapLongClickListener?=null
        view.getMapAsync{m->
            if(!closed){
                map=m
                m.uiSettings.isCompassEnabled=!modern
                // Keep the SDK attribution dialog, but separate its button from the copyright label.
                m.uiSettings.setAttributionGravity(android.view.Gravity.BOTTOM or android.view.Gravity.RIGHT)
                m.uiSettings.setLogoEnabled(false)
                val lat=savedLat;val lon=savedLon
                val restored=viewport.last?:if(lat!=null&&lon!=null&&savedZoom>=3.0)MapViewport(Coordinates(lat,lon),savedZoom,savedBearing,savedTilt) else viewport.initial(latestFix,latestRoute)
                if(restored!=null){applyViewport(m,restored);firstCamera=false}
                moveListener=MapLibreMap.OnCameraMoveListener{if(!closed&&latestLiveMesh)updateMeshPose(m)}.also{m.addOnCameraMoveListener(it)}
                idleListener=MapLibreMap.OnCameraIdleListener{if(!closed){captureViewport(m);cameraMoving=false;if(latestOpticsRequested)idleRevision++;updateMeshPose(m)}}.also{m.addOnCameraIdleListener(it)}
                startedListener=MapLibreMap.OnCameraMoveStartedListener{reason->if(!closed){
                    cameraMoving=true;backdrop.invalidate(backdropOwner)
                    if(reason==MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE){follow=false;autoZoom=false;cameraTracking.reset()}
                }}.also{m.addOnCameraMoveStartedListener(it)}
                pinListener=MapLibreMap.OnMapLongClickListener{position->if(closed)false else {latestPin(Coordinates(position.latitude,position.longitude));true}}.also{m.addOnMapLongClickListener(it)}
            }
        }
        onDispose{
            // Invalidate callbacks first; never query a camera while its surface is being removed.
            closed=true
            owner.lifecycle.removeObserver(observer)
            map?.let{m->
                moveListener?.let(m::removeOnCameraMoveListener)
                idleListener?.let(m::removeOnCameraIdleListener)
                startedListener?.let(m::removeOnCameraMoveStartedListener)
                pinListener?.let(m::removeOnMapLongClickListener)
            }
            stop()
            retirement.retire()
        }
    }
    // Reload the basemap in place, not the camera or view. Ignore callbacks from superseded styles.
    var styleGeneration by remember{mutableIntStateOf(0)}
    LaunchedEffect(map,dark,localPath,styleRetry){
        if(closed)return@LaunchedEffect
        val m=map?:return@LaunchedEffect
        val generation=++styleGeneration
        ready=false
        styleTimedOut=false
        sourceUpdates.clear()
        installedRoute=null
        backdrop.invalidate(backdropOwner)
        val builder=if(localPath==null)Style.Builder().fromUri(onlineMapStyle(dark)) else Style.Builder().fromJson(localStyle(localPath,dark))
        m.setStyle(builder){style->
            if(!closed&&generation==styleGeneration){
                        if(dark&&localPath==null){
                            // Retain provider geometry, labels and all non-road layers.
                            style.layers.filterIsInstance<LineLayer>().forEach{layer->
                                readableRoadColor(layer.id)?.let{color->layer.setProperties(lineColor(color))}
                            }
                            style.layers.filterIsInstance<SymbolLayer>().forEach{layer->
                                readableLabelColor(layer.id)?.let{color->layer.setProperties(textColor(color),textHaloColor("#10171C"),textHaloWidth(1.2f))}
                            }
                        }
                        // Preserve provider labels and road shields above the route when possible.
                        val anchor=style.layers.filterIsInstance<SymbolLayer>().firstOrNull{readableLabelColor(it.id)!=null||it.id.contains("shield",ignoreCase=true)}?.id
                        fun addRouteLayer(layer:LineLayer){if(anchor!=null)style.addLayerBelow(layer,anchor)else style.addLayer(layer)}
                        style.addSource(GeoJsonSource("luma-route-history",EMPTY_ROUTE_GEOJSON))
                        style.addSource(GeoJsonSource("luma-route",EMPTY_ROUTE_GEOJSON))
                        addRouteLayer(LineLayer("luma-route-history-line","luma-route-history").withProperties(lineColor(if(dark)"#6C7978" else "#74807E"),lineOpacity(.42f),lineWidth(3f),lineCap("round"),lineJoin("round")))
                        // Intact upcoming chunks require only a filter change at a
                        // chunk boundary. The partial head has its own small source.
                        val casing=if(dark)"#071014" else "#FFFFFF"
                        val haloAlpha=if(dark).40f else .28f
                        addRouteLayer(LineLayer("luma-complete-casing","luma-route-history").withFilter(chunkFilter(Int.MAX_VALUE)).withProperties(lineColor(casing),lineWidth(16f),lineCap("round"),lineJoin("round")))
                        addRouteLayer(LineLayer("luma-route-casing","luma-route").withProperties(lineColor(casing),lineWidth(16f),lineCap("round"),lineJoin("round")))
                        addRouteLayer(LineLayer("luma-complete-halo","luma-route-history").withFilter(chunkFilter(Int.MAX_VALUE)).withProperties(lineColor(latestRouteColor),lineOpacity(haloAlpha),lineWidth(14.5f),lineCap("round"),lineJoin("round")))
                        addRouteLayer(LineLayer("luma-route-halo","luma-route").withProperties(lineColor(latestRouteColor),lineOpacity(haloAlpha),lineWidth(14.5f),lineCap("round"),lineJoin("round")))
                        addRouteLayer(LineLayer("luma-complete-line","luma-route-history").withFilter(chunkFilter(Int.MAX_VALUE)).withProperties(lineColor(latestRouteColor),lineWidth(8f),lineCap("round"),lineJoin("round")))
                        addRouteLayer(LineLayer("luma-route-line","luma-route").withProperties(lineColor(latestRouteColor),lineWidth(8f),lineCap("round"),lineJoin("round")))
                        // A separate fixed destination pin cannot be mistaken for the measured GPS arrow.
                        style.addSource(GeoJsonSource("luma-destination-review",EMPTY_ROUTE_GEOJSON))
                        style.addLayer(CircleLayer("luma-destination-review-dot","luma-destination-review").withProperties(
                            circleColor("#E64A83"),circleRadius(10f),circleStrokeColor("#FFFFFF"),circleStrokeWidth(3f)))
                        // One feature/source: switching course quality cannot leave the previous marker behind.
                        style.addSource(GeoJsonSource("luma-position",markerJson(null,null)))
                        style.addImage("luma-neutral-arrow",latestNeutralMarker)
                        style.addImage("luma-vehicle",latestMarker)
                        style.addLayer(SymbolLayer("luma-position-marker","luma-position")
                            .withFilter(Expression.eq(Expression.get("sprite"),Expression.literal("luma-vehicle")))
                            .withProperties(iconImage("luma-vehicle"),iconRotate(Expression.get("bearing")),iconRotationAlignment("map"),iconPitchAlignment("viewport"),iconAllowOverlap(true),iconIgnorePlacement(true)))
                        // The ringed arrow is deliberately screen-aligned while course is unknown.
                        // It never points toward a guessed north/course on a rotated map.
                        style.addLayer(SymbolLayer("luma-position-unknown-course","luma-position")
                            .withFilter(Expression.eq(Expression.get("sprite"),Expression.literal("luma-neutral-arrow")))
                            .withProperties(iconImage("luma-neutral-arrow"),iconRotationAlignment("viewport"),iconPitchAlignment("viewport"),iconAllowOverlap(true),iconIgnorePlacement(true)))
                // Some styles initialize the camera at world scale; restore presentation only.
                if(m.cameraPosition.zoom<3.0)(latestReview?.let{MapViewport(it.point,15.0)}?:viewport.initial(latestFix,latestRoute))?.let{applyViewport(m,it)}
                ready=true
                styleTimedOut=false
            }
        }
        delay(15000)
        if(!closed&&!ready&&generation==styleGeneration)styleTimedOut=true
    }
    LaunchedEffect(ready,styleGeneration,routeColor,marker){
        if(!closed&&ready){
            val style=map?.style?:return@LaunchedEffect
            listOf("luma-route-line","luma-route-halo","luma-complete-line","luma-complete-halo").forEach{id->
                style.getLayerAs<LineLayer>(id)?.setProperties(lineColor(routeColor))
            }
            style.addImage("luma-neutral-arrow",neutralMarker)
            style.addImage("luma-vehicle",marker)
        }
    }
    // One static geometry transaction per route/style lifetime. GPS progress
    // cannot cancel a long-route build. A replacement immediately clears old
    // geometry, and a superseded background job can never repopulate it.
    LaunchedEffect(ready,styleGeneration,route){
        if(closed||!ready)return@LaunchedEffect
        val generation=styleGeneration
        val style=map?.style?:return@LaunchedEffect
        installedRoute=null
        setUpcomingFilter(style,Int.MAX_VALUE)
        style.getSourceAs<GeoJsonSource>("luma-route-history")?.setGeoJson(EMPTY_ROUTE_GEOJSON)
        if(sourceUpdates.changed("route",EMPTY_ROUTE_GEOJSON))
            style.getSourceAs<GeoJsonSource>("luma-route")?.setGeoJson(EMPTY_ROUTE_GEOJSON)
        val current=route?:return@LaunchedEffect
        val (plan,json)=withContext(Dispatchers.Default){
            val plan=RouteRenderPlan(current){ensureActive()}
            plan to plan.staticGeoJson{ensureActive()}
        }
        if(closed||!ready||generation!=styleGeneration||latestRoute!==current)return@LaunchedEffect
        // No persistent second copy of a potentially large static GeoJSON.
        map?.style?.getSourceAs<GeoJsonSource>("luma-route-history")?.setGeoJson(json)
        installedRoute=InstalledRoute(generation,plan)
    }
    LaunchedEffect(ready,styleGeneration,installedRoute,renderDistance){
        val active=installedRoute?:return@LaunchedEffect
        if(closed||!ready||active.generation!=styleGeneration||active.plan.route!==latestRoute)return@LaunchedEffect
        val style=map?.style?:return@LaunchedEffect
        val cut=active.plan.cut(renderDistance)
        if(active.firstCompleteChunk!=cut.firstCompleteChunk){
            setUpcomingFilter(style,cut.firstCompleteChunk)
            active.firstCompleteChunk=cut.firstCompleteChunk
        }
        val json=partialRouteGeoJson(cut.partial)
        if(sourceUpdates.changed("route",json))
            style.getSourceAs<GeoJsonSource>("luma-route")?.setGeoJson(json)
    }
    var reviewing by remember{mutableStateOf(false)}
    LaunchedEffect(ready,styleGeneration,destinationReview){
        if(closed||!ready)return@LaunchedEffect
        val review=destinationReview
        map?.style?.getSourceAs<GeoJsonSource>("luma-destination-review")?.setGeoJson(markerJson(review?.point,null))
        if(review!=null){
            reviewing=true;follow=false;cameraTracking.reset()
            map?.let{applyViewport(it,MapViewport(review.point,15.0))}
        }else if(reviewing){reviewing=false;follow=true;autoZoom=true;cameraTracking.reset()}
    }
    LaunchedEffect(ready,styleGeneration,fix,liveMesh){
        if(!closed&&ready){
            val shown=markerTracking.update(fix)
            displayBearing=markerHeadingTracking.update(fix)
            map?.let(::updateMeshPose)
            val position=if(liveMesh&&meshPose.value!=null)null else shown
            val json=markerJson(position,displayBearing)
            if(sourceUpdates.changed("position",json)){
                map?.style?.getSourceAs<GeoJsonSource>("luma-position")?.setGeoJson(json)
                // Never keep an old captured marker through an actual position update.
                if(latestGlassAllowed&&(backdrop.frame!=null||capturePending)){
                    backdrop.invalidate(backdropOwner);idleRevision++
                }
            }
        }
    }
    LaunchedEffect(ready,glassAllowed,idleRevision,mapBounds,viewportWidth,viewportHeight,nightDimAlpha,styleGeneration){
        backdrop.invalidate(backdropOwner)
        if(!ready||!glassAllowed)return@LaunchedEffect
        // One debounced, transient snapshot; no readback during guidance or motion.
        delay(maxOf(1000L,5000L-(android.os.SystemClock.elapsedRealtime()-lastCaptureAt)))
        val m=map?:return@LaunchedEffect
        if(capturePending||closed||!latestGlassAllowed)return@LaunchedEffect
        val bounds=mapBounds?:return@LaunchedEffect
        val ticket=backdrop.ticket(backdropOwner)?:return@LaunchedEffect
        lastCaptureAt=android.os.SystemClock.elapsedRealtime()
        val revision=idleRevision
        val generation=styleGeneration
        capturePending=true
        runCatching{
            m.snapshot{bitmap->
                capturePending=false
                val current=!closed&&ready&&latestGlassAllowed&&resumedForGlass&&
                    revision==idleRevision&&generation==styleGeneration&&!cameraMoving&&bounds==mapBounds
                if(current&&bitmap!=null&&!bitmap.isRecycled&&
                    mapGlassCaptureAllowed(Build.VERSION.SDK_INT,opticalLevel,bitmap.width,bitmap.height,hardware,false,pixelBudget)){
                    val accepted=backdrop.publish(backdropOwner,ticket,MapBackdropFrame(bitmap,bounds,nightDimAlpha))
                    if(!accepted&&latestGlassAllowed&&!closed)idleRevision++
                }else if(!closed&&ready&&latestGlassAllowed&&!cameraMoving&&!current){
                    // An obsolete in-flight callback must not leave an eligible
                    // settled renderer permanently without a fresh capture.
                    idleRevision++
                }
            }
        }.onFailure{capturePending=false}
    }
    LaunchedEffect(follow,headingUp,perspective){cameraTracking.reset()}
    var lastFramingHeight by remember{mutableIntStateOf(-1)}
    var lastFramingWidth by remember{mutableIntStateOf(-1)}
    LaunchedEffect(ready,styleGeneration,fix,follow,autoZoom,headingUp,perspective,viewportHeight,viewportWidth,destinationReview){
        if(closed||!ready||!follow||destinationReview!=null){cameraTracking.reset();return@LaunchedEffect}
        if(viewportHeight<=0||viewportWidth<=0)return@LaunchedEffect
        val resized=lastFramingHeight!=viewportHeight||lastFramingWidth!=viewportWidth
        lastFramingHeight=viewportHeight
        lastFramingWidth=viewportWidth
        val target=cameraTracking.update(fix,headingUp,force=resized)?:return@LaunchedEffect
        val zoom=map?.cameraPosition?.zoom?:savedZoom
        val baseZoom=if(zoom<8)15.5 else zoom
        val effectiveZoom=if(autoZoom&&route!=null)speedAwareZoom(15.8,fix?.speedKmh) else baseZoom
        val point=forwardCameraPoint(target,fix,headingUp,effectiveZoom,viewportHeight)
        val update=CameraUpdateFactory.newCameraPosition(CameraPosition.Builder().target(LatLng(point.lat,point.lon)).zoom(effectiveZoom).bearing(target.bearing).tilt(preferredMapTilt(perspective)).build())
        if(firstCamera||currentMotion==0||resized){map?.moveCamera(update);firstCamera=false}
        else map?.animateCamera(update,if(currentMotion==1)220 else 400)
    }
    fun togglePerspective(){
        if(closed||!ready)return
        perspective=!perspective
        if(!follow||fix==null){
            val m=map?:return
            val update=CameraUpdateFactory.newCameraPosition(CameraPosition.Builder(m.cameraPosition).tilt(preferredMapTilt(perspective)).build())
            if(currentMotion==0)m.moveCamera(update)else m.animateCamera(update,220)
        }
    }
    val identity=remember(view){System.identityHashCode(view)}
    BoxWithConstraints(modifier.testTag("live-map").semantics{this[LiveMapIdentity]=identity}){
        val showZoom=maxHeight>=if(modern)400.dp else 340.dp
        val controlAnimMs=if(motion.level<=0)0 else 180
        AndroidView(factory={view},modifier=Modifier.fillMaxSize().onSizeChanged{
            if(viewportHeight!=it.height||viewportWidth!=it.width){
                backdrop.invalidate(backdropOwner)
                viewportHeight=it.height;viewportWidth=it.width
            }
        }.onGloballyPositioned{coordinates->
            val origin=coordinates.positionInRoot()
            val bounds=BackdropBounds(origin.x,origin.y,coordinates.size.width,coordinates.size.height)
            if(bounds!=mapBounds){backdrop.invalidate(backdropOwner);mapBounds=bounds}
        },onReset=null,onRelease={retirement.release()})
        // Pure visual dimming scrim; no pointer input modifier so pan/zoom/pin pass through intact.
        if(ready&&nightDimAlpha>0f)Box(Modifier.matchParentSize().background(Color.Black.copy(alpha=nightDimAlpha)))
        if(ready&&liveMesh&&vehicleMarkerHeading(fix)!=null)LiveVehicleMesh(meshPose,Color(routeColor),Modifier.matchParentSize())
        AnimatedVisibility(!immersive,modifier=Modifier.align(Alignment.TopEnd).windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.End)),
            enter=fadeIn(tween(controlAnimMs)),exit=fadeOut(tween(controlAnimMs))){
        Box(Modifier.padding(top=6.dp,end=6.dp).clip(RoundedCornerShape(22.dp))){
        val frame=backdrop.frame.takeIf{glassAllowed}
        MapBackdropLens(frame,MaterialTheme.colorScheme.surface.copy(alpha=.36f),Modifier.matchParentSize())
        val buttonColors=IconButtonDefaults.filledTonalIconButtonColors(
            containerColor=MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha=if(frame!=null).78f else if(dark).88f else .94f),
            contentColor=MaterialTheme.colorScheme.onSurface
        )
        Column(Modifier.padding(4.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
            FilledTonalIconButton(colors=buttonColors,onClick={follow=!follow;if(follow)autoZoom=true},enabled=destinationReview==null,modifier=Modifier.size(48.dp)){Text(if(follow)"◎" else "⊙",style=MaterialTheme.typography.titleLarge,modifier=Modifier.semantics{contentDescription=if(follow)"Stop following GPS" else "Follow GPS"})}
            FilledTonalIconButton(colors=buttonColors,onClick={headingUp=!headingUp},modifier=Modifier.size(48.dp)){Text(if(headingUp)"↑" else "N",modifier=Modifier.semantics{contentDescription=if(headingUp)"Switch north up" else "Switch heading up"})}
            FilledTonalIconButton(colors=buttonColors,onClick={togglePerspective()},enabled=ready,modifier=Modifier.size(48.dp)){Text(if(perspective)"2D" else "3D",modifier=Modifier.semantics{contentDescription=if(perspective)"Switch to flat map" else "Switch to perspective map"})}
            if(showZoom){
                FilledTonalIconButton(colors=buttonColors,onClick={autoZoom=false;map?.moveCamera(CameraUpdateFactory.zoomIn())},enabled=ready,modifier=Modifier.size(48.dp)){Text("+",style=MaterialTheme.typography.headlineSmall,modifier=Modifier.semantics{contentDescription="Zoom in"})}
                FilledTonalIconButton(colors=buttonColors,onClick={autoZoom=false;map?.moveCamera(CameraUpdateFactory.zoomOut())},enabled=ready,modifier=Modifier.size(48.dp)){Text("−",style=MaterialTheme.typography.headlineSmall,modifier=Modifier.semantics{contentDescription="Zoom out"})}
            }
        }
        }
        }
        Surface(Modifier.align(Alignment.BottomStart).windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Start)).padding(4.dp),shape=RoundedCornerShape(6.dp),color=MaterialTheme.colorScheme.surface.copy(alpha=.94f)){
            Text(if(localPath==null)"© OpenStreetMap · OpenFreeMap" else "© OpenStreetMap contributors",modifier=Modifier.padding(horizontal=5.dp,vertical=2.dp),style=MaterialTheme.typography.labelSmall)
        }
        if(ready&&(fix==null||(!immersive&&vehicleMarkerHeading(fix)==null)))Surface(Modifier.align(Alignment.TopStart).windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Start)).padding(5.dp),shape=RoundedCornerShape(10.dp)){
            Text(if(fix==null)"Waiting for reliable GPS" else "Course unavailable",Modifier.padding(6.dp),style=MaterialTheme.typography.labelSmall)
        }
        if(!ready)Box(Modifier.matchParentSize().background(MaterialTheme.colorScheme.background),contentAlignment=Alignment.Center){
            Surface(shape=RoundedCornerShape(12.dp)){
                Column(Modifier.padding(12.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(6.dp)){
                    Text(if(styleTimedOut)"Map taking longer than expected" else "Loading map…")
                    if(styleTimedOut)OutlinedButton(onClick={styleRetry++}){Text("Retry map")}
                    else LinearProgressIndicator(Modifier.width(120.dp))
                }
            }
        }
    }
}

internal fun onlineMapStyle(dark:Boolean)=if(dark)"https://tiles.openfreemap.org/styles/dark" else "https://tiles.openfreemap.org/styles/liberty"
private fun localStyle(path:String,dark:Boolean):String{
    val source=JSONObject().put("type","vector").put("url","pmtiles://"+Uri.fromFile(File(path)).toString()).put("attribution","© OpenStreetMap contributors")
    fun layer(id:String,type:String,sourceLayer:String,color:String,width:Double=1.0):JSONObject{
        val paint=JSONObject().put(if(type=="fill")"fill-color" else "line-color",color)
        if(type=="line")paint.put("line-width",width)
        return JSONObject().put("id",id).put("type",type).put("source","region").put("source-layer",sourceLayer).put("paint",paint)
    }
    val layers=JSONArray().put(JSONObject().put("id","background").put("type","background").put("paint",JSONObject().put("background-color",if(dark)"#17221c" else "#edf1eb")))
        .put(layer("landuse","fill","landuse",if(dark)"#24372d" else "#d5e6cc"))
        .put(layer("water","fill","water",if(dark)"#1c4b60" else "#add6ea"))
        .put(layer("buildings","fill","building",if(dark)"#36463e" else "#c9c4bc"))
        .put(layer("roads","line","transportation",if(dark)"#b5c6bd" else "#696a64",2.0))
    // No remote glyphs, sprites or tiles in local style. Text labels omitted.
    return JSONObject().put("version",8).put("sources",JSONObject().put("region",source)).put("layers",layers).toString()
}
