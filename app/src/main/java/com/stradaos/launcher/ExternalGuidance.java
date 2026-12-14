package com.stradaos.launcher;
import android.app.Notification;
import android.os.Bundle;
import android.service.notification.StatusBarNotification;
import java.util.Locale;

/** Read only supported ongoing navigation notifications; no storage, network or route fabrication. */
final class ExternalGuidance {
    static final class Info {
        final String pkg,source,title,detail;
        final long posted;
        Info(String p,String s,String t,String d,long at){pkg=p;source=s;title=t;detail=d;posted=at;}
    }
    private static volatile Info active;
    static Info current(){return active;}
    static void clear(){active=null;}
    static boolean supported(String p){return "com.google.android.apps.maps".equals(p)||"com.waze".equals(p)||"com.mapmyindia.maps".equals(p)||"com.mappls.mappls".equals(p);}
    static void scan(StatusBarNotification[] all){
        Info best=null;
        if(all!=null) for(StatusBarNotification n:all){
            try {
                Info candidate=parse(n);
                if(candidate!=null&&(best==null||candidate.posted>best.posted))best=candidate;
            } catch(RuntimeException ignored){}
        }
        active=best;
    }
    private static Info parse(StatusBarNotification sbn){
        if(sbn==null||!supported(sbn.getPackageName()))return null;
        Notification n=sbn.getNotification();
        if(n==null||(n.flags&Notification.FLAG_GROUP_SUMMARY)!=0)return null;
        Bundle e=n.extras;
        if(e==null)return null;
        String channel=n.getChannelId()==null?"":n.getChannelId().toLowerCase(Locale.ROOT);
        String title=clean(e.getCharSequence(Notification.EXTRA_TITLE));
        String text=clean(e.getCharSequence(Notification.EXTRA_BIG_TEXT));
        if(text.isEmpty())text=clean(e.getCharSequence(Notification.EXTRA_TEXT));
        String both=(title+" "+text).toLowerCase(Locale.ROOT);
        boolean maneuver=both.matches("(?s).*\\b(turn|head|continue|merge|exit|roundabout|keep|destination|take the)\\b.*");
        boolean distance=both.matches("(?s).*\\b[0-9]+(?:[.,][0-9]+)?\\s*(km|m|mi|ft)\\b.*");
        boolean navigation="navigation".equals(n.category)||channel.contains("navigation")||channel.contains("directions")
            ||(sbn.isOngoing()&&maneuver&&distance);
        if(!navigation||!sbn.isOngoing()||(title.isEmpty()&&text.isEmpty()))return null;
        if(title.isEmpty()){title=text;text="";}
        if(text.equals(title))text="";
        String p=sbn.getPackageName();
        return new Info(p,p.equals("com.waze")?"Waze":p.equals("com.google.android.apps.maps")?"Google Maps":"Mappls",title,text,sbn.getPostTime());
    }
    private static String clean(CharSequence s){
        if(s==null)return "";
        String v=s.toString().replaceAll("[\\r\\n\\t]+"," ").trim();
        return v.length()>180?v.substring(0,180):v;
    }
    private ExternalGuidance(){}
}
