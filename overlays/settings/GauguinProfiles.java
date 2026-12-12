package com.android.server;

import android.app.*;
import android.content.*;
import android.os.*;
import android.provider.Settings;
import android.widget.*;




import java.io.*;
import java.nio.file.Files;
import java.util.*;
import org.json.*;

public final class GauguinProfiles {
    static final String KEY="gauguin_profiles", RULES="gauguin_profile_config";
    static final File KP=new File("/sys/module/kprofiles/parameters/kp_mode");
    static Engine active;
    static android.database.ContentObserver observer;
    static boolean owner(){
        try {return (Integer)ActivityManager.class.getMethod("getCurrentUser").invoke(null)==0;}
        catch(Throwable t){return false;}
    }
    public static synchronized void init(Context app) {
        if(observer!=null)return;
        Handler h=new Handler(Looper.getMainLooper());
        observer=new android.database.ContentObserver(h){
            public void onChange(boolean self){
                try {
                    ContentResolver cr=app.getContentResolver();
                    if(Settings.Secure.getInt(cr,KEY,0)!=1){
                        if(active!=null){active.close();active=null;}
                        return;
                    }
                    if(active==null)active=new Engine(app);
                    active.reload();
                }catch(Throwable t){android.util.Log.e("Gauguin","reload",t);}
            }
        };
        app.getContentResolver().registerContentObserver(Settings.Secure.getUriFor(KEY),false,observer);
        app.getContentResolver().registerContentObserver(Settings.Secure.getUriFor(RULES),false,observer);
        h.post(()->observer.onChange(false));
    }
    static void msg(Context c,String s){Toast.makeText(c,s,Toast.LENGTH_SHORT).show();}
    static String read(File f) throws IOException {
        if(f.length()>65536) throw new IOException("超过 64 KB");
        try(BufferedReader r=new BufferedReader(new FileReader(f))) {
            StringBuilder b=new StringBuilder();
            int ch;
            while((ch=r.read())!=-1) {
                if(b.length()>=65536) throw new IOException("规则过长");
                b.append((char)ch);
            }
            return b.toString().trim();
        }
    }
    static void mode(String v) throws IOException {
        if(!v.matches("[0-3]")) throw new IOException("档位无效");
        try(FileWriter w=new FileWriter(KP)){w.write(v+"\n");}
        if(!v.equals(read(KP))) throw new IOException("内核未接受档位");
    }

    static final class Engine extends BroadcastReceiver implements Runnable {
        final Context app;
        final HandlerThread worker=new HandlerThread("GauguinProfiles");
        final Handler main;
        volatile boolean running=true;
        String front="";
        boolean charging;
        List<String> rules=Collections.emptyList();
        final TaskStackListener listener=new TaskStackListener(){
            public void onTaskStackChanged(){queue();}
            public void onTaskMovedToFront(ActivityManager.RunningTaskInfo task){queue();}
        };
        void queue(){if(running&&!main.hasCallbacks(this))main.post(this);}
        Engine(Context c){
            app=c;
            worker.start();
            main=new Handler(worker.getLooper());
            try{
                IntentFilter f=new IntentFilter();
                f.addAction(Intent.ACTION_SCREEN_ON);f.addAction(Intent.ACTION_SCREEN_OFF);
                f.addAction(Intent.ACTION_POWER_CONNECTED);f.addAction(Intent.ACTION_POWER_DISCONNECTED);
                charging=c.getSystemService(BatteryManager.class).isCharging();
                c.registerReceiver(this,f,null,main,Context.RECEIVER_NOT_EXPORTED);
                ActivityTaskManager.getInstance().registerTaskStackListener(listener);
            }catch(Throwable t){close();throw t;}
        }
        void reload(){main.post(()->{
            rules=Collections.emptyList();
            try{
                String raw=Settings.Secure.getString(app.getContentResolver(),RULES);
                if(raw==null||raw.length()>60000)return;
                JSONArray a=new JSONArray(raw);
                ArrayList<String> list=new ArrayList<>();
                for(int i=0;i<Math.min(64,a.length());i++)list.add(a.getString(i));
                rules=list;queue();
            }catch(Throwable t){android.util.Log.e("Gauguin","rules",t);}
        });}
        void close(){
            running=false;
            try{app.unregisterReceiver(this);}catch(Throwable ignored){}
            try{ActivityTaskManager.getInstance().unregisterTaskStackListener(listener);}catch(Throwable ignored){}
            main.removeCallbacksAndMessages(null);worker.quitSafely();
        }
        public void onReceive(Context c,Intent i){
            try{
                switch(i.getAction()){
                    case Intent.ACTION_SCREEN_ON:fire("screenOn");queue();break;
                    case Intent.ACTION_SCREEN_OFF:fire("screenOff");break;
                    default:charging=Intent.ACTION_POWER_CONNECTED.equals(i.getAction());fire("batteryCharging");
                }
            }catch(Throwable t){android.util.Log.e("Gauguin","broadcast",t);}
        }
        public void run(){
            try {
                List<ActivityManager.RunningTaskInfo> tasks=app.getSystemService(ActivityManager.class).getRunningTasks(1);
                if(!tasks.isEmpty()&&tasks.get(0).topActivity!=null){
                    String pkg=tasks.get(0).topActivity.getPackageName();
                    if(!pkg.equals(front)){front=pkg;fire("frontPkgChanged");}
                }
            }catch(Throwable t){android.util.Log.e("Gauguin","tasks",t);}
        }
        void fire(String event) {
            if(!running || !owner()) return;
            for(Object value:rules) try {
                JSONObject r=new JSONObject(value.toString());
                if(!r.getBoolean("enabled")||!event.equals(r.getString("trigger")))continue;
                JSONObject cond=r.optJSONObject("condition");
                if(cond!=null){
                    boolean match=true;
                    for(Iterator<String> keys=cond.keys();keys.hasNext();){
                        String k=keys.next();
                        match &= "pkg".equals(k)?front.equals(cond.getString(k)):
                            "charging".equals(k)&&charging==cond.getBoolean(k);
                    }
                    if(!match)continue;
                }
                JSONArray a=r.getJSONArray("actions");
                for(int i=0;i<Math.min(16,a.length());i++) act(a.getJSONObject(i));
            }catch(Throwable e){android.util.Log.e("Gauguin","规则执行失败",e);}
        }
        void act(JSONObject a)throws Exception{
            if(a.has("toast"))msg(app,a.getString("toast"));
            else if(a.has("setKprofiles"))mode(a.getString("setKprofiles"));
            else if(a.has("forceStop")){
                String pkg=a.getString("forceStop");
                if(!pkg.equals(app.getPackageName()) && (app.getPackageManager().getApplicationInfo(pkg,0).flags&1)==0)
                    ActivityManager.class.getMethod("forceStopPackage",String.class).invoke(app.getSystemService(ActivityManager.class),pkg);
            }else if(a.has("putSetting")){
                JSONArray v=a.getJSONArray("putSetting");
                String ns=v.getString(0),k=v.getString(1),s=v.getString(2);
                if("secure".equals(ns)&&k.matches("gauguin_(ban_preload|allow_third_party_theme|douyin_lowend_spoof)")&&s.matches("[01]"))
                    Settings.Secure.putString(app.getContentResolver(),k,s);
                else if("system".equals(ns)&&k.matches("screen_brightness|screen_off_timeout|accelerometer_rotation"))
                    Settings.System.putString(app.getContentResolver(),k,s);
                else throw new IllegalArgumentException(k);
            }else if(a.has("setProp")){
                JSONArray v=a.getJSONArray("setProp");
                if(!v.getString(0).startsWith("persist.gauguin."))throw new IllegalArgumentException();
                Class.forName("android.os.SystemProperties").getMethod("set",String.class,String.class)
                    .invoke(null,v.getString(0),v.getString(1));
            }else if(a.has("shell")){
                String cmd=a.getString("shell");
                if(!cmd.matches("uptime|date|uname -r")) throw new IllegalArgumentException("只允许只读诊断命令");
                new Thread(()->{
                    try(BufferedReader in=new BufferedReader(new InputStreamReader(Runtime.getRuntime().exec(cmd).getInputStream()))){
                        String line=in.readLine();main.post(()->msg(app,line));
                    }catch(Throwable e){android.util.Log.e("Gauguin","诊断失败",e);}
                }).start();
            }
        }
    }
}
