package com.lumaos.launcher.core

/** Edition identities are compile-time constants; hardware capability is always measured at runtime. */
enum class BuildEdition(val label:String,val wireId:String){
    UNIVERSAL("Universal","universal"), LITE("Lite","lite"), ULTRA("Ultra","ultra");
    companion object{fun parse(raw:String)=entries.firstOrNull{it.name.equals(raw,true)}?:UNIVERSAL}
}
fun editionDefaultMode(edition:BuildEdition)=when(edition){
    BuildEdition.LITE->PerformanceMode.ECO
    BuildEdition.ULTRA->PerformanceMode.ULTRA
    BuildEdition.UNIVERSAL->PerformanceMode.ADAPTIVE
}
fun editionPerformanceMode(edition:BuildEdition,requested:PerformanceMode)=
    if(edition==BuildEdition.LITE)PerformanceMode.ECO else requested
fun editionMotionBudget(edition:BuildEdition,mode:PerformanceMode,motion:MotionMode,device:DeviceBudget,stationary:Boolean):MotionBudget=
    PerformancePolicy.select(editionPerformanceMode(edition,mode),motion,device,stationary)
fun editionMapOpticsAllowed(edition:BuildEdition,api:Int,device:DeviceBudget,budget:MotionBudget):Boolean=
    edition!=BuildEdition.LITE&&api>=33&&device.memoryMb>4096&&!device.lowRam&&!device.memoryPressure&&
    !device.powerSave&&device.reportedThermal!=null&&device.thermal<2&&budget.level>=2
