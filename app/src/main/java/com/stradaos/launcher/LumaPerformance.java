package com.stradaos.launcher;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.Context;
import android.os.PowerManager;
import android.view.Display;
import android.view.WindowManager;

/** Requests a sustainable refresh rate at the current resolution. Android retains final control. */
final class LumaPerformance {
    static final String[] NAMES={"Adaptive","Eco","Balanced","Performance","Ultra"};
    private final Activity activity;
    private final PowerManager power;
    private final PowerManager.OnThermalStatusChangedListener thermal;
    private boolean active;
    LumaPerformance(Activity a) {
        activity=a;
        power=(PowerManager)a.getSystemService(Context.POWER_SERVICE);
        thermal=status -> { if(active) apply(); };
    }
    void start(){
        if(active)return;
        active=true;
        if(power!=null) try{power.addThermalStatusListener(activity.getMainExecutor(),thermal);}catch(RuntimeException ignored){}
        apply();
    }
    void stop(){
        if(!active)return;
        active=false;
        if(power!=null)try{power.removeThermalStatusListener(thermal);}catch(RuntimeException ignored){}
        WindowManager.LayoutParams p=activity.getWindow().getAttributes();
        if(p.preferredDisplayModeId!=0){p.preferredDisplayModeId=0;activity.getWindow().setAttributes(p);}
    }
    void apply(){
        if(!active)return;
        try {
            int profile=activity.getSharedPreferences("launcher",0).getInt("luma_perf",0);
            ActivityManager am=(ActivityManager)activity.getSystemService(Context.ACTIVITY_SERVICE);
            ActivityManager.MemoryInfo info=new ActivityManager.MemoryInfo();
            if(am!=null)am.getMemoryInfo(info);
            int thermalStatus=power==null?0:power.getCurrentThermalStatus();
            boolean constrained=info.lowMemory || thermalStatus>=PowerManager.THERMAL_STATUS_MODERATE || (power!=null&&power.isPowerSaveMode());
            float cap=profile==1?60:profile==2?60:profile==3?120:Float.MAX_VALUE;
            if(profile==0 && (info.totalMem<5L*1024*1024*1024 || (am!=null&&am.isLowRamDevice())))cap=60;
            if(constrained)cap=Math.min(cap,60);
            Display d=activity.getWindowManager().getDefaultDisplay();
            Display.Mode current=d.getMode(),best=null;
            for(Display.Mode candidate:d.getSupportedModes()){
                if(candidate.getPhysicalWidth()!=current.getPhysicalWidth()||candidate.getPhysicalHeight()!=current.getPhysicalHeight())continue;
                if(candidate.getRefreshRate()<=cap+0.1f&&(best==null||candidate.getRefreshRate()>best.getRefreshRate()))best=candidate;
            }
            int id=best==null?0:best.getModeId();
            WindowManager.LayoutParams lp=activity.getWindow().getAttributes();
            if(lp.preferredDisplayModeId!=id){lp.preferredDisplayModeId=id;activity.getWindow().setAttributes(lp);}
        }catch(RuntimeException ignored){}
    }
}
