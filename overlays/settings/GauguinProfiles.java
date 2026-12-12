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
        ContentResolver cr=app.getContentResolver();
        observer=new android.database.ContentObserver(h){
            public void onChange(boolean self){
                try {
                    if(active!=null){active.close();active=null;}
                    String state="已关闭";
                    if(Settings.Secure.getInt(cr,KEY,0)==1){
                        JSONArray config=new JSONArray(Settings.Secure.getString(cr,RULES)==null?"[]":Settings.Secure.getString(cr,RULES));
                        List<JSONObject> list=new ArrayList<>();
                        for(int i=0;i<Math.min(64,config.length());i++){
                            JSONObject rule=new JSONObject(config.getString(i));
                            if(rule.getBoolean("enabled"))list.add(rule);
                        }
                        state="待机 · 暂无已启用规则";
                        if(!list.isEmpty()){
                            active=new Engine(app,list);
                            StringBuilder names=new StringBuilder("运行中 · "+list.size()+" 条");
                            for(JSONObject r:list)names.append("\n• ").append(r.optString("name"));
                            state=names.toString();
                        }
                    }
                    Settings.Secure.putString(cr,"gauguin_status",state);
                }catch(Throwable t){android.util.Log.e("Gauguin","reload",t);
                    try{Settings.Secure.putString(cr,"gauguin_status","启动失败，请检查配置");}catch(Throwable ignored){}
                }
            }
        };
        app.getContentResolver().registerContentObserver(Settings.Secure.getUriFor(KEY),false,observer);
        app.getContentResolver().registerContentObserver(Settings.Secure.getUriFor(RULES),false,observer);
        android.database.ContentObserver kp=new android.database.ContentObserver(h){
            public void onChange(boolean self){
                try{
                    String req=Settings.Secure.getString(cr,"gauguin_kp_request");
                    if(req!=null && req.matches("[0-3]:[0-9]+"))mode(req.substring(0,1));
                    publishMode(app);
                }catch(Throwable t){
                    android.util.Log.e("Gauguin","kp",t);
                    try{Settings.Secure.putString(cr,"gauguin_kp_actual","error");}catch(Throwable ignored){}
                }
            }
        };
        cr.registerContentObserver(Settings.Secure.getUriFor("gauguin_kp_request"),false,kp);
        h.post(()->{observer.onChange(false);try{publishMode(app);}catch(Throwable ignored){}});
    }
    static void publishMode(Context c)throws IOException{
        Settings.Secure.putString(c.getContentResolver(),"gauguin_kp_actual",read(KP));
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
        String front="", previous="";
        boolean charging;
        final List<JSONObject> rules;
        final boolean watch;
        final TaskStackListener listener=new TaskStackListener(){
            public void onTaskStackChanged(){queue();}
            public void onTaskMovedToFront(ActivityManager.RunningTaskInfo task){queue();}
        };
        void queue(){if(running&&!main.hasCallbacks(this))main.postDelayed(this,100);}
        Engine(Context c,List<JSONObject> list){
            rules=list;
            boolean need=false;
            for(JSONObject r:list){
                JSONObject cond=r.optJSONObject("condition");
                need|="frontPkgChanged".equals(r.optString("trigger")) || (cond!=null&&cond.has("pkg"));
            }
            watch=need;
            app=c;
            worker.start();
            main=new Handler(worker.getLooper());
            try{
                IntentFilter f=new IntentFilter();
                Set<String> events=new HashSet<>();
                for(JSONObject rule:list)events.add(rule.optString("trigger"));
                if(events.contains("screenOn"))f.addAction(Intent.ACTION_SCREEN_ON);
                if(events.contains("screenOff"))f.addAction(Intent.ACTION_SCREEN_OFF);
                if(events.contains("batteryCharging") || list.stream().anyMatch(r ->
                        r.optJSONObject("condition")!=null && r.optJSONObject("condition").has("charging"))){
                f.addAction(Intent.ACTION_POWER_CONNECTED);f.addAction(Intent.ACTION_POWER_DISCONNECTED);
                charging=c.getSystemService(BatteryManager.class).isCharging();
                }
                if(f.countActions()>0)c.registerReceiver(this,f,null,main,Context.RECEIVER_NOT_EXPORTED);
                if(watch){ActivityTaskManager.getInstance().registerTaskStackListener(listener);queue();}
            }catch(Throwable t){close();throw t;}
        }
        void close(){
            running=false;
            try{app.unregisterReceiver(this);}catch(Throwable ignored){}
            try{if(watch)ActivityTaskManager.getInstance().unregisterTaskStackListener(listener);}catch(Throwable ignored){}
            main.removeCallbacksAndMessages(null);worker.quitSafely();
        }
        public void onReceive(Context c,Intent i){
            try{
                switch(i.getAction()){
                    case Intent.ACTION_SCREEN_ON:fire("screenOn");if(watch)queue();break;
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
                    if(!pkg.equals(front)){previous=front;front=pkg;fire("frontPkgChanged");}
                }
            }catch(Throwable t){android.util.Log.e("Gauguin","tasks",t);}
        }
        void fire(String event) {
            if(!running || !owner()) return;
            for(JSONObject r:rules) try {
                if(!r.getBoolean("enabled")||!event.equals(r.getString("trigger")))continue;
                JSONObject cond=r.optJSONObject("condition");
                if(cond!=null){
                    boolean match=true;
                    for(Iterator<String> keys=cond.keys();keys.hasNext();){
                        String k=keys.next();
                        match &= "pkg".equals(k)?front.equals(cond.getString(k)):
                            "from".equals(k)?"frontPkgChanged".equals(event)&&previous.equals(cond.getString(k)):
                            "charging".equals(k)&&charging==cond.getBoolean(k);
                    }
                    if(!match)continue;
                }
                JSONArray a=r.getJSONArray("actions");
                for(int i=0;i<Math.min(16,a.length());i++) act(a.getJSONObject(i));
            }catch(Throwable e){android.util.Log.e("Gauguin","规则执行失败",e);}
        }
        void trim(String pkg){
            if(!running || !owner() || pkg.equals(front))return;
            try{
                android.content.pm.ApplicationInfo info=app.getPackageManager().getApplicationInfo(pkg,0);
                if((info.flags&1)!=0 || info.uid<10000 || info.uid>=100000)return;
                ActivityManager am=app.getSystemService(ActivityManager.class);
                List<ActivityManager.RunningAppProcessInfo> processes=am.getRunningAppProcesses();
                if(processes==null)return;
                for(ActivityManager.RunningAppProcessInfo p:processes){
                    if(p.uid!=info.uid || p.importance<ActivityManager.RunningAppProcessInfo.IMPORTANCE_CACHED
                        || !p.processName.startsWith(pkg+":") || p.processName.endsWith(":ijkservice"))continue;
                    ActivityManager.class.getMethod("killApplicationProcess",String.class,int.class)
                        .invoke(am,p.processName,p.uid);
                }
            }catch(android.content.pm.PackageManager.NameNotFoundException ignored){
            }catch(Throwable e){android.util.Log.e("Gauguin","trim",e);}
        }
        void act(JSONObject a)throws Exception{
            if(a.has("toast"))msg(app,a.getString("toast"));
            else if(a.has("setKprofiles")){mode(a.getString("setKprofiles"));publishMode(app);}
            else if(a.has("trimCachedChildren")){
                JSONArray params=a.getJSONArray("trimCachedChildren");
                String pkg=params.getString(0);
                int delay=params.getInt(1);
                if(delay>=1000 && delay<=60000)main.postDelayed(()->trim(pkg),delay);
            }else if(a.has("forceStop")){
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
