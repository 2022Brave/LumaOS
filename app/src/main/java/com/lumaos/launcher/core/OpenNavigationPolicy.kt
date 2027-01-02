package com.lumaos.launcher.core

/** No cached, future, imprecise or duplicate GPS fixes may advance guidance. */
internal fun openFixUsable(lat:Double,lon:Double,accuracy:Float,fixNanos:Long,nowNanos:Long):Boolean=
    lat.isFinite()&&lat in -90.0..90.0&&lon.isFinite()&&lon in -180.0..180.0&&
        accuracy.isFinite()&&accuracy in 0f..50f&&fixNanos>0&&nowNanos>=fixNanos&&nowNanos-fixNanos<=10_000_000_000L

/** Only text entered/shared explicitly by the user, or an explicitly selected open provider result. */
internal fun externalDestination(raw:String):String?=raw.trim().takeIf{it.length in 1..256&&it.none{c->c.isISOControl()}}

/** A personal field endpoint is not a production SLA. Never automatically substitute other routing hosts. */
internal const val OPEN_ROUTE_ENDPOINT="https://valhalla1.openstreetmap.de/route"
internal const val OPEN_SEARCH_ENDPOINT="https://photon.komoot.io/api/"
internal const val OPEN_MAP_STYLE="https://tiles.openfreemap.org/styles/liberty"
internal const val OPEN_MAP_DARK_STYLE="https://tiles.openfreemap.org/styles/dark"
