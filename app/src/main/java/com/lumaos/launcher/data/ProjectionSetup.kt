package com.lumaos.launcher.data

import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build

enum class HomeStatus { LUMAOS, OTHER, UNKNOWN }
data class ProjectionSetup(val home:HomeStatus,val packageName:String?,val label:String?,val factoryComponent:String?)

/** Inspection only. This cannot disable a privileged OEM receiver or veto Android Auto.
 * Never launch another activity except in direct response to the user's button. */
fun inspectProjectionSetup(context:Context):ProjectionSetup{
    val pm=context.packageManager
    val home=runCatching{
        if(Build.VERSION.SDK_INT>=29){
            val roles=context.getSystemService(RoleManager::class.java)
            if(roles?.isRoleAvailable(RoleManager.ROLE_HOME)==true){
                if(roles.isRoleHeld(RoleManager.ROLE_HOME))HomeStatus.LUMAOS else HomeStatus.OTHER
            }else HomeStatus.UNKNOWN
        }else{
            val homeIntent=Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val resolved=pm.resolveActivity(homeIntent,PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
            when(resolved){context.packageName->HomeStatus.LUMAOS;null,"android"->HomeStatus.UNKNOWN;else->HomeStatus.OTHER}
        }
    }.getOrDefault(HomeStatus.UNKNOWN)
    val assigned=FactoryApps(context).get(FactoryRole.PROJECTION)
    val factoryPackage=assigned?.let{ComponentName.unflattenFromString(it)?.packageName}
    val pkg=factoryPackage?:"com.google.android.projection.gearhead"
    val label=runCatching{pm.getApplicationLabel(pm.getApplicationInfo(pkg,0)).toString()}.getOrNull()
    return ProjectionSetup(home,pkg.takeIf{label!=null},label,assigned)
}
