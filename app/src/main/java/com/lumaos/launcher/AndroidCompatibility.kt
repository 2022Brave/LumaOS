package com.lumaos.launcher

import android.app.Activity
import android.app.role.RoleManager
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.view.Display

/** Use the SDK contract, not the vendor's marketing version or model string. */
@Suppress("DEPRECATION")
internal fun displayFor(activity:Activity):Display? =
    if(Build.VERSION.SDK_INT>=30) activity.display?:activity.windowManager.defaultDisplay else activity.windowManager.defaultDisplay

/** Null means the OS does not expose a usable thermal status; it is not "cool". */
internal fun thermalStatus(power:PowerManager?):Int? =
    if(Build.VERSION.SDK_INT>=29) runCatching{power?.currentThermalStatus?.takeIf{it in 0..6}}.getOrNull() else null

/** The role API was introduced in API 29. API 28 uses Android's Home settings. */
internal fun homeSelectionIntent(activity:Activity):Intent {
    if(Build.VERSION.SDK_INT>=29){
        val role=activity.getSystemService(RoleManager::class.java)
        if(role!=null&&role.isRoleAvailable(RoleManager.ROLE_HOME)&&!role.isRoleHeld(RoleManager.ROLE_HOME)){
            return role.createRequestRoleIntent(RoleManager.ROLE_HOME)
        }
    }
    return Intent(Settings.ACTION_HOME_SETTINGS)
}
