package com.lumaos.launcher

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.lumaos.launcher.core.Provider
import com.lumaos.launcher.core.externalDestination

/** Explicit app launch; success is not evidence of a route or a synchronized session. */
internal fun openExternalDestination(context:Context,provider:Provider,raw:String):Boolean {
    val destination=externalDestination(raw)?:return false
    val uri=when(provider){
        Provider.GOOGLE->Uri.parse("google.navigation:q="+Uri.encode(destination)+"&mode=d")
        Provider.WAZE->Uri.parse("https://waze.com/ul").buildUpon().appendQueryParameter("q",destination)
            .appendQueryParameter("navigate","yes").appendQueryParameter("utm_source","lumaos").build()
        else->return false
    }
    return runCatching{context.startActivity(Intent(Intent.ACTION_VIEW,uri).setPackage(provider.packageName));true}.getOrDefault(false)
}
