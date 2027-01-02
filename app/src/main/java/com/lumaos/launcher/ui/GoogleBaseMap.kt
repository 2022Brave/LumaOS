package com.lumaos.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.GoogleMapOptions
import com.google.android.gms.maps.MapView
import com.google.android.gms.maps.model.*
import com.lumaos.launcher.core.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.yield
import kotlinx.coroutines.withContext

private fun Coordinates.googlePoint()=LatLng(lat,lon)
private const val NIGHT_STYLE="""[
 {"elementType":"geometry","stylers":[{"color":"#142026"}]},
 {"elementType":"labels.text.fill","stylers":[{"color":"#A7BAC2"}]},
 {"elementType":"labels.text.stroke","stylers":[{"color":"#152027"}]},
 {"featureType":"road","elementType":"geometry","stylers":[{"color":"#394D56"}]},
 {"featureType":"road.highway","elementType":"geometry","stylers":[{"color":"#5B7681"}]},
 {"featureType":"poi.park","elementType":"geometry","stylers":[{"color":"#1D3A31"}]},
 {"featureType":"water","elementType":"geometry","stylers":[{"color":"#0D313F"}]}
]"""

/** Each static block is submitted once. Only the cut block is resent and
 * completed blocks are hidden; provider geometry is never simplified. */
private class GoogleRoutePair(val halo:Polyline,val line:Polyline){
    fun visible(value:Boolean){halo.isVisible=value;line.isVisible=value}
    fun tint(color:Int){halo.color=(color and 0x00ffffff) or 0x55000000;line.color=color}
    fun points(value:List<LatLng>){halo.points=value;line.points=value}
    fun remove(){halo.remove();line.remove()}
}
private fun GoogleMap.routePair(points:List<LatLng>,color:Int,thickness:Float,visible:Boolean):GoogleRoutePair{
    val halo=addPolyline(PolylineOptions().addAll(points).width(thickness*2).color((color and 0x00ffffff) or 0x55000000)
        .zIndex(2f).jointType(JointType.ROUND).startCap(RoundCap()).endCap(RoundCap()).visible(visible))
    return try{
        val line=addPolyline(PolylineOptions().addAll(points).width(thickness).color(color)
            .zIndex(3f).jointType(JointType.ROUND).startCap(RoundCap()).endCap(RoundCap()).visible(visible))
        GoogleRoutePair(halo,line)
    }catch(e:Exception){halo.remove();throw e}
}
private class GoogleRouteOverlay(
    val plan:RouteRenderPlan,private val muted:Polyline,private val blocks:List<GoogleRoutePair>,
    private val thickness:Float,private var tint:Int
){
    private var firstComplete=blocks.size
    private var partial:GoogleRoutePair?=null
    private var lastCut:Double?=null
    fun update(map:GoogleMap,fromM:Double,color:Int){
        if(tint!=color){blocks.forEach{it.tint(color)};partial?.tint(color);tint=color}
        if(lastCut==fromM)return
        val cut=plan.cut(fromM)
        val next=cut.firstCompleteChunk
        if(next<firstComplete)for(i in next until firstComplete)blocks[i].visible(true)
        if(next>firstComplete)for(i in firstComplete until next)blocks[i].visible(false)
        firstComplete=next
        if(cut.partial.size<2){partial?.remove();partial=null}
        else{
            val points=cut.partial.map{it.googlePoint()}
            val current=partial
            if(current==null)partial=map.routePair(points,color,thickness,true)
            else current.points(points)
        }
        lastCut=fromM
    }
    fun remove(){partial?.remove();blocks.forEach{it.remove()};muted.remove()}
}

/** Google basemap only; the proven LumaOS route tracker remains authoritative.
 * The view owns lifecycle callbacks; no Google content is cached or passed to another renderer.
 * A timeout is a load failure, not a definitive diagnosis of key authorization. */
@Composable fun GoogleBaseMap(fix:Fix?,route:DrivingRoute?,progress:Progress?,modifier:Modifier,onPin:(Coordinates)->Unit,onLoaded:()->Unit,onFailure:(String)->Unit,destinationReview:Destination?=null){
    val context=LocalContext.current
    val owner=LocalLifecycleOwner.current
    val viewport=LocalMapViewport.current
    val latestPin by rememberUpdatedState(onPin)
    val latestFailure by rememberUpdatedState(onFailure)
    val latestLoaded by rememberUpdatedState(onLoaded)
    val latestFix by rememberUpdatedState(fix)
    val latestRoute by rememberUpdatedState(route)
    val latestReview by rememberUpdatedState(destinationReview)
    val creation=remember(context){runCatching{MapView(context,GoogleMapOptions()).apply{onCreate(null)}}}
    val view=creation.getOrNull()
    if(view==null){
        LaunchedEffect(Unit){latestFailure("Google renderer could not start")}
        Box(modifier)
        return
    }
    var map by remember(view){mutableStateOf<GoogleMap?>(null)}
    var loaded by remember(view){mutableStateOf(false)}
    var follow by rememberSaveable{mutableStateOf(true)}
    var headingUp by rememberSaveable{mutableStateOf(true)}
    var perspective by rememberSaveable{mutableStateOf(false)}
    var autoZoom by rememberSaveable{mutableStateOf(true)}
    var heightPx by remember{mutableIntStateOf(0)}
    var closed by remember(view){mutableStateOf(false)}
    val tracking=remember(view){MapTracking()}
    val markerTracking=remember(view){MarkerTracking()}
    val headingTracking=remember(view){HeadingTracking()}
    val dark=LocalLumaDark.current
    val color=MaterialTheme.colorScheme.primary.toArgb()
    val density=LocalDensity.current
    val motion=LocalMotionBudget.current
    val arrow=remember(color,density.density){navigationArrowSprite(density.density,color,true)}
    val neutral=remember(color,density.density){neutralPositionSprite(density.density,color)}
    val immersive=LocalImmersiveMap.current
    DisposableEffect(view,owner){
        var started=false;var resumed=false
        fun start(){if(!closed&&!started){view.onStart();started=true}}
        fun resume(){if(!closed&&!resumed){start();view.onResume();resumed=true}}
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
        runCatching{
            view.getMapAsync{g->
                if(!closed){
                    map=g
                    g.uiSettings.isCompassEnabled=false
                    g.uiSettings.isMapToolbarEnabled=false
                    g.uiSettings.isMyLocationButtonEnabled=false
                    g.uiSettings.isZoomControlsEnabled=false
                    val v=latestReview?.let{MapViewport(it.point,15.0)}?:viewport?.initial(latestFix,latestRoute)?:latestFix?.let{MapViewport(it.point,15.5)}?:latestRoute?.points?.firstOrNull()?.let{MapViewport(it,13.0)}
                    if(v!=null)g.moveCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.Builder().target(v.point.googlePoint()).zoom(v.zoom.toFloat()).bearing(v.bearing.toFloat()).tilt(v.tilt.toFloat().coerceIn(0f,45f)).build()))
                    g.setOnMapLongClickListener{if(!closed)latestPin(Coordinates(it.latitude,it.longitude))}
                    g.setOnCameraMoveStartedListener{reason->if(!closed&&reason==GoogleMap.OnCameraMoveStartedListener.REASON_GESTURE){follow=false;autoZoom=false;tracking.reset()}}
                    g.setOnCameraIdleListener{if(!closed){val p=g.cameraPosition;viewport?.remember(Coordinates(p.target.latitude,p.target.longitude),p.zoom.toDouble(),p.bearing.toDouble(),p.tilt.toDouble())}}
                    g.setOnMapLoadedCallback{if(!closed){loaded=true;latestLoaded()}}
                }
            }
        }.onFailure{latestFailure("Google renderer could not initialize")}
        onDispose{
            closed=true
            owner.lifecycle.removeObserver(observer)
            map?.let{g->g.setOnMapLongClickListener(null);g.setOnCameraMoveStartedListener(null);g.setOnCameraIdleListener(null);g.setOnMapLoadedCallback(null)}
            runCatching{stop();view.onDestroy()}
        }
    }
    // Count only foreground time, and hold the initial viewport until tiles load.
    // Repeated GPS camera animations would otherwise starve this callback.
    LaunchedEffect(view,loaded,owner){
        if(!loaded)owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED){
            delay(18000)
            if(!closed&&!loaded)latestFailure("Google map did not load · check internet, API authorization or billing")
        }
    }
    LaunchedEffect(map,dark){map?.setMapStyle(if(dark)MapStyleOptions(NIGHT_STYLE) else null)}
    val padding=with(density){(if(immersive)24.dp else 64.dp).roundToPx()}.coerceAtMost((heightPx/4).coerceAtLeast(0))
    val chrome=LocalDriveChromeInset.current
    val cutout=WindowInsets.displayCutout
    val direction=androidx.compose.ui.platform.LocalLayoutDirection.current
    val left=cutout.getLeft(density,direction)
    val right=cutout.getRight(density,direction)
    val top=(cutout.getTop(density)+with(density){chrome.roundToPx()}).coerceAtMost((heightPx/4).coerceAtLeast(0))
    // Preserve the actual map underneath cutouts and overlay chrome; only provider attribution/controls use safe padding.
    val bottom=(padding+cutout.getBottom(density)).coerceAtMost((heightPx/3).coerceAtLeast(0))
    LaunchedEffect(map,bottom,top,left,right){map?.setPadding(left,top,right,bottom)}
    LaunchedEffect(follow,headingUp,perspective){tracking.reset()}
    LaunchedEffect(map,loaded,fix,route,follow,headingUp,perspective,heightPx,destinationReview){
        val g=map?:return@LaunchedEffect
        if(!loaded||!follow||heightPx<=0||destinationReview!=null)return@LaunchedEffect
        val target=tracking.update(fix,headingUp,force=g.cameraPosition.zoom<8f)?:return@LaunchedEffect
        val base=g.cameraPosition.zoom.toDouble().takeIf{it>=8.0}?:15.5
        val zoom=if(autoZoom&&route!=null)speedAwareZoom(15.8,fix?.speedKmh)else base
        val p=forwardCameraPoint(target,fix,headingUp,zoom,heightPx)
        val update=CameraUpdateFactory.newCameraPosition(CameraPosition.Builder().target(p.googlePoint()).zoom(zoom.toFloat()).bearing(target.bearing.toFloat()).tilt(preferredMapTilt(perspective).toFloat()).build())
        if(motion.level==0)g.moveCamera(update)else g.animateCamera(update,220,null)
    }
    var reviewMarker by remember(view){mutableStateOf<Marker?>(null)}
    var reviewing by remember(view){mutableStateOf(false)}
    LaunchedEffect(map,loaded,destinationReview){
        val g=map?:return@LaunchedEffect
        if(!loaded||closed)return@LaunchedEffect
        reviewMarker?.remove();reviewMarker=null
        if(destinationReview!=null){
            reviewing=true;follow=false;tracking.reset()
            reviewMarker=g.addMarker(MarkerOptions().position(destinationReview.point.googlePoint()).title(destinationReview.name))
            g.moveCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.Builder().target(destinationReview.point.googlePoint()).zoom(15f).bearing(0f).tilt(0f).build()))
        }else if(reviewing){reviewing=false;follow=true;autoZoom=true;tracking.reset()}
    }
    var marker by remember(view){mutableStateOf<Marker?>(null)}
    var lastIconKnown by remember(view){mutableStateOf<Boolean?>(null)}
    var lastIconColor by remember(view){mutableIntStateOf(0)}
    LaunchedEffect(map,fix,color){
        val g=map?:return@LaunchedEffect
        val p=markerTracking.update(fix)
        val heading=headingTracking.update(fix)
        if(p==null){marker?.remove();marker=null;return@LaunchedEffect}
        val known=heading!=null
        if(marker==null){
            marker=g.addMarker(MarkerOptions().position(p.googlePoint()).anchor(.5f,.5f).flat(known).rotation(heading?.toFloat()?:0f).icon(BitmapDescriptorFactory.fromBitmap(if(known)arrow else neutral)).zIndex(4f))
            lastIconKnown=known;lastIconColor=color
        }else{
            marker?.position=p.googlePoint()
            marker?.isFlat=known
            marker?.rotation=heading?.toFloat()?:0f
            if(lastIconKnown!=known||lastIconColor!=color){marker?.setIcon(BitmapDescriptorFactory.fromBitmap(if(known)arrow else neutral));lastIconKnown=known;lastIconColor=color}
        }
    }
    var installedRoute by remember(view){mutableStateOf<GoogleRouteOverlay?>(null)}
    val cut=routeRenderDistance(route,progress)
    // Google uses fewer, larger blocks than the free renderer to limit native
    // overlay handles. Construction is independent of GPS ticks and cooperatively
    // yields between batches; a replaced route can never publish its old geometry.
    LaunchedEffect(map,route,density.density){
        if(closed)return@LaunchedEffect
        installedRoute?.remove();installedRoute=null
        val g=map?:return@LaunchedEffect
        val r=route?:return@LaunchedEffect
        val (plan,points)=withContext(Dispatchers.Default){
            val p=RouteRenderPlan(r,maxEdges=2048,targetChunkCount=48){ensureActive()}
            p to r.points.mapIndexed{i,point->if(i%512==0)ensureActive();point.googlePoint()}
        }
        if(closed||latestRoute!==r)return@LaunchedEffect
        val muted=g.addPolyline(PolylineOptions().addAll(points).width(5f*density.density).color(0xff67717a.toInt()).zIndex(1f).jointType(JointType.ROUND))
        val blocks=mutableListOf<GoogleRoutePair>()
        val thickness=7f*density.density
        var published=false
        try{
            for((i,chunk) in plan.chunks.withIndex()){
                ensureActive()
                if(closed||latestRoute!==r)return@LaunchedEffect
                blocks.add(g.routePair(points.subList(chunk.first,chunk.last+1),color,thickness,false))
                if(i%4==3)yield()
            }
            if(closed||latestRoute!==r)return@LaunchedEffect
            installedRoute=GoogleRouteOverlay(plan,muted,blocks,thickness,color)
            published=true
        }finally{
            if(!published&&!closed){blocks.forEach{it.remove()};muted.remove()}
        }
    }
    LaunchedEffect(map,installedRoute,cut,color){
        val g=map?:return@LaunchedEffect
        val overlay=installedRoute?:return@LaunchedEffect
        if(!closed&&overlay.plan.route===latestRoute)overlay.update(g,cut,color)
    }
    BoxWithConstraints(modifier.testTag("live-map").semantics{this[LiveMapIdentity]=System.identityHashCode(view)}){
        val zoomButtons=maxHeight>=400.dp
        AndroidView(factory={view},modifier=Modifier.fillMaxSize().onSizeChanged{heightPx=it.height})
        if(!immersive)Column(Modifier.align(Alignment.TopEnd).windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.End+WindowInsetsSides.Top)).padding(top=8.dp+chrome,end=8.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
            FilledTonalIconButton(onClick={follow=!follow;if(follow)autoZoom=true},enabled=destinationReview==null,modifier=Modifier.size(48.dp).semantics{contentDescription=if(follow)"Stop following GPS" else "Follow GPS"}){Text(if(follow)"◎" else "⊙",style=MaterialTheme.typography.titleLarge)}
            FilledTonalIconButton(onClick={headingUp=!headingUp},modifier=Modifier.size(48.dp).semantics{contentDescription=if(headingUp)"Switch north up" else "Switch heading up"}){Text(if(headingUp)"↑" else "N")}
            FilledTonalIconButton(onClick={perspective=!perspective;if(!follow)map?.let{g->g.moveCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.Builder(g.cameraPosition).tilt(preferredMapTilt(perspective).toFloat()).build()))}},modifier=Modifier.size(48.dp).semantics{contentDescription="Toggle map perspective"}){Text(if(perspective)"2D" else "3D")}
            if(zoomButtons){
                FilledTonalIconButton(onClick={autoZoom=false;map?.moveCamera(CameraUpdateFactory.zoomIn())},modifier=Modifier.size(48.dp).semantics{contentDescription="Zoom in"}){Text("+")}
                FilledTonalIconButton(onClick={autoZoom=false;map?.moveCamera(CameraUpdateFactory.zoomOut())},modifier=Modifier.size(48.dp).semantics{contentDescription="Zoom out"}){Text("−")}
            }
        }
        if(!loaded)Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
        if(!loaded)Column(Modifier.align(Alignment.Center).background(MaterialTheme.colorScheme.surface,MaterialTheme.shapes.large).padding(16.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text("Loading Google Maps",style=MaterialTheme.typography.titleMedium)
            LinearProgressIndicator(Modifier.width(144.dp))
        }
    }
}
