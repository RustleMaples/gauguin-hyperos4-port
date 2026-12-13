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
                        int policy=Settings.Secure.getInt(cr,"gauguin_auto",0);
                        list.removeIf(rule->{
                            JSONArray actions=rule.optJSONArray("actions");
                            return actions!=null&&actions.optJSONObject(0)!=null&&actions.optJSONObject(0).has("adaptive");
                        });
                        if(policy>=1&&policy<=4)
                            for(String event:new String[]{"frontPkgChanged","screenOn","screenOff","batteryCharging"})
                                list.add(0,new JSONObject().put("enabled",true).put("trigger",event)
                                    .put("name","自动调度 · "+event).put("actions",new JSONArray().put(new JSONObject().put("adaptive",policy))));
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
        cr.registerContentObserver(Settings.Secure.getUriFor("gauguin_auto"),false,observer);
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
        boolean charging,wifi;
        final Map<JSONObject,Runnable> pending=new HashMap<>();
        void record(JSONObject r,String result){
            try{
                ContentResolver cr=app.getContentResolver();
                String key="gauguin_history",old=Settings.Secure.getString(cr,key);
                String line=new java.text.SimpleDateFormat("HH:mm:ss",Locale.ROOT).format(new Date())+" "+r.optString("name")+" · "+result;
                if(old!=null)line+="\n"+old;
                Settings.Secure.putString(cr,key,line.substring(0,Math.min(line.length(),800)));
            }catch(Throwable ignored){}
        }
        final List<JSONObject> rules;
        final boolean watch;
        PowerManager.OnThermalStatusChangedListener thermal;
        JSONObject adaptive;
        long ticks,idle;
        int load=-1;
        boolean busy;
        String saved;
        final Runnable sample=new Runnable(){
            public void run(){
                if(!running||adaptive==null||!app.getSystemService(PowerManager.class).isInteractive())return;
                try(BufferedReader in=new BufferedReader(new FileReader("/proc/stat"))){
                    String[] a=in.readLine().trim().split(" +");
                    long sum=0;
                    for(int i=1;i<=8;i++)sum+=Long.parseLong(a[i]);
                    long rest=Long.parseLong(a[4])+Long.parseLong(a[5]);
                    if(ticks>0&&sum>ticks){
                        load=(int)Math.max(0,Math.min(100,100-100*(rest-idle)/(sum-ticks)));
                        boolean nextBusy=load>=(busy?35:65);
                        if(nextBusy!=busy){busy=nextBusy;reconsider();}
                    }
                    ticks=sum;idle=rest;
                    if(running)main.postDelayed(this,3000);
                }catch(Exception e){android.util.Log.w("Gauguin","CPU sample unavailable",e);}
            }
        };
        void monitor(){
            main.removeCallbacks(sample);
            if(adaptive!=null&&adaptive.optInt("adaptive")==2)main.post(sample);
        }
        static final class Pin{
            int uid,mask;
            long inode;
        }
        final Map<Integer,Pin> pins=new HashMap<>();
        boolean affinity(int tid,int mask){
            try{
                java.lang.Process p=new ProcessBuilder("/system/bin/taskset","-p",Integer.toHexString(mask),String.valueOf(tid)).redirectErrorStream(true).start();
                if(!p.waitFor(200,java.util.concurrent.TimeUnit.MILLISECONDS)){p.destroyForcibly();android.util.Log.w("Gauguin","taskset timeout tid="+tid+" mask="+Integer.toHexString(mask));return false;}
                if(p.exitValue()!=0){android.util.Log.w("Gauguin","taskset failed tid="+tid+" mask="+Integer.toHexString(mask)+" rc="+p.exitValue());return false;}
                return true;
            }catch(Exception e){android.util.Log.w("Gauguin","taskset error tid="+tid,e);return false;}
        }
        int allowed(int tid)throws Exception{
            for(String line:read(new File("/proc/"+tid+"/status")).split("\n"))
                if(line.startsWith("Cpus_allowed:"))return Integer.parseInt(line.substring(13).trim(),16);
            return 0;
        }
        void pin(int tid)throws Exception{
            if(pins.size()>=2||pins.containsKey(tid)||allowed(tid)!=255)return;
            android.system.StructStat stat=android.system.Os.stat("/proc/"+tid);
            if(stat.st_uid!=gameUid)return;
            Pin pin=new Pin();pin.uid=gameUid;pin.inode=stat.st_ino;pin.mask=255;
            if(affinity(tid,0xc0))pins.put(tid,pin);
        }
        static final class Boost{
            int uid,prio;
            long inode;
        }
        final Map<Integer,Boost> boosted=new HashMap<>();
        int gameUid=-1;
        final Runnable scan=this::boostGame;
        synchronized void boostGame(){
            if(!running || gameUid<0 || !owner())return;
            try{
                List<ActivityManager.RunningAppProcessInfo> ps=app.getSystemService(ActivityManager.class).getRunningAppProcesses();
                if(ps==null)return;
                for(ActivityManager.RunningAppProcessInfo p:ps){
                    if(p.uid!=gameUid||!front.equals(p.processName)||p.importance>100)continue;
                    File[] tasks=new File("/proc/"+p.pid+"/task").listFiles();
                    if(tasks==null)continue;
                    for(File t:tasks)try{
                        if(boosted.size()>=4&&pins.size()>=2)break;
                        int tid=Integer.parseInt(t.getName());
                        if(tid!=p.pid&&!read(new File(t,"comm")).matches("UnityMain|UnityGfxDeviceW|RenderThread|RHIThread|GameThread"))continue;
                        if(tid!=p.pid&&running)pin(tid);
                        if(boosted.size()<4&&!boosted.containsKey(tid)){
                            int old=android.os.Process.getThreadPriority(tid);
                            android.system.StructStat st=android.system.Os.stat("/proc/"+tid);
                            if(old==0&&running&&st.st_uid==gameUid){
                                Boost b=new Boost();b.uid=gameUid;b.prio=old;b.inode=st.st_ino;
                                android.os.Process.setThreadPriority(tid,-2);
                                boosted.put(tid,b);
                            }
                        }
                    }catch(Exception ignored){}
                }
            }catch(Throwable e){android.util.Log.w("Gauguin","game",e);}
        }
        synchronized void game(int uid){
            if(uid==gameUid)return;
            main.removeCallbacks(scan);
            for(Map.Entry<Integer,Boost> e:boosted.entrySet())try{
                int tid=e.getKey();Boost b=e.getValue();
                android.system.StructStat st=android.system.Os.stat("/proc/"+tid);
                if(st.st_uid==b.uid&&st.st_ino==b.inode&&android.os.Process.getThreadPriority(tid)==-2)
                    android.os.Process.setThreadPriority(tid,b.prio);
            }catch(Exception ignored){}
            for(Map.Entry<Integer,Pin> e:pins.entrySet())try{
                int tid=e.getKey();Pin pin=e.getValue();
                android.system.StructStat st=android.system.Os.stat("/proc/"+tid);
                if(st.st_uid==pin.uid&&st.st_ino==pin.inode&&allowed(tid)==0xc0)affinity(tid,pin.mask);
            }catch(Exception ignored){}
            pins.clear();
            boosted.clear();gameUid=uid;
            if(uid>=0 && running){boostGame();main.postDelayed(scan,2500);}
        }
        void reconsider(){
            if(!running || adaptive==null || !owner())return;
            try{act(adaptive);}catch(Throwable t){android.util.Log.e("Gauguin","adaptive",t);}
        }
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
                if(events.contains("screenOn")||events.contains("screenOff"))f.addAction(Intent.ACTION_SCREEN_ON);
                if(events.contains("screenOn")||events.contains("screenOff"))f.addAction(Intent.ACTION_SCREEN_OFF);
                if(events.contains("batteryCharging") || list.stream().anyMatch(r ->
                        r.optJSONObject("condition")!=null && r.optJSONObject("condition").has("charging"))){
                f.addAction(Intent.ACTION_POWER_CONNECTED);f.addAction(Intent.ACTION_POWER_DISCONNECTED);
                charging=c.getSystemService(BatteryManager.class).isCharging();
                }
                if(events.contains("wifiChanged")||list.stream().anyMatch(r->r.optJSONObject("condition")!=null&&r.optJSONObject("condition").has("wifi"))){
                    f.addAction("android.net.wifi.STATE_CHANGE");
                    android.net.NetworkInfo n=c.getSystemService(android.net.ConnectivityManager.class).getNetworkInfo(1);
                    wifi=n!=null&&n.isConnected();
                }
                for(JSONObject r:list){
                    JSONArray actions=r.optJSONArray("actions");
                    if(actions==null||actions.optJSONObject(0)==null||!actions.optJSONObject(0).has("adaptive"))continue;
                    adaptive=actions.optJSONObject(0);
                    try{saved=read(KP);}catch(Exception ignored){}
                    monitor();
                    f.addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED);
                    f.addAction(Intent.ACTION_BATTERY_LOW);
                    f.addAction(Intent.ACTION_BATTERY_OKAY);
                    thermal=status->reconsider();
                    try{c.getSystemService(PowerManager.class).addThermalStatusListener(main::post,thermal);}
                    catch(Throwable t){thermal=null;android.util.Log.w("Gauguin","thermal listener",t);}
                    break;
                }
                if(f.countActions()>0)c.registerReceiver(this,f,null,main,Context.RECEIVER_NOT_EXPORTED);
                if(watch){ActivityTaskManager.getInstance().registerTaskStackListener(listener);queue();}
            }catch(Throwable t){close();throw t;}
        }
        void close(){
            running=false;
            if(saved!=null&&Settings.Secure.getInt(app.getContentResolver(),KEY,0)==0)
                try{mode(saved);publishMode(app);}catch(Exception ignored){}
            if(thermal!=null)try{app.getSystemService(PowerManager.class).removeThermalStatusListener(thermal);}catch(Throwable ignored){}
            try{app.unregisterReceiver(this);}catch(Throwable ignored){}
            try{if(watch)ActivityTaskManager.getInstance().unregisterTaskStackListener(listener);}catch(Throwable ignored){}
            java.util.concurrent.CountDownLatch latch=new java.util.concurrent.CountDownLatch(1);
            main.removeCallbacksAndMessages(null);
            main.post(()->{try{game(-1);}finally{latch.countDown();}});
            try{latch.await(500,java.util.concurrent.TimeUnit.MILLISECONDS);}catch(InterruptedException ignored){}
            worker.quitSafely();
        }
        public void onReceive(Context c,Intent i){
            try{
                switch(i.getAction()){
                    case "android.net.wifi.STATE_CHANGE":
                        android.net.NetworkInfo n=i.getParcelableExtra("networkInfo");
                        if(n!=null && (n.isConnected()||n.getState()==android.net.NetworkInfo.State.DISCONNECTED)
                                && wifi!=n.isConnected()){wifi=n.isConnected();fire("wifiChanged");}
                        break;
                    case PowerManager.ACTION_POWER_SAVE_MODE_CHANGED:
                    case Intent.ACTION_BATTERY_LOW:
                    case Intent.ACTION_BATTERY_OKAY:reconsider();break;
                    case Intent.ACTION_SCREEN_ON:monitor();fire("screenOn");if(watch)queue();break;
                    case Intent.ACTION_SCREEN_OFF:main.removeCallbacks(sample);ticks=0;busy=false;fire("screenOff");break;
                    default:charging=Intent.ACTION_POWER_CONNECTED.equals(i.getAction());fire("batteryCharging");
                }
            }catch(Throwable t){android.util.Log.e("Gauguin","broadcast",t);}
        }
        public void run(){
            try {
                List<ActivityManager.RunningTaskInfo> tasks=app.getSystemService(ActivityManager.class).getRunningTasks(1);
                if(!tasks.isEmpty()&&tasks.get(0).topActivity!=null){
                    String pkg=tasks.get(0).topActivity.getPackageName();
                    if(!pkg.equals(front)){previous=front;front=pkg;
                        Runnable cancel=trims.remove(pkg);
                        if(cancel!=null)main.removeCallbacks(cancel);
                        fire("frontPkgChanged");}
                }
            }catch(Throwable t){android.util.Log.e("Gauguin","tasks",t);}
        }
        void fire(String event) {
            if(!running || !owner()) return;
            for(JSONObject r:rules) try {
                String trigger=r.getString("trigger");
                if(!trigger.equals(event) && !(trigger.startsWith("screen")&&event.startsWith("screen")))continue;
                JSONObject cond=r.optJSONObject("condition");
                if(cond!=null&&cond.has("from")&&trigger.equals("frontPkgChanged")
                        &&!front.equals(cond.optString("from"))&&!previous.equals(cond.optString("from")))continue;
                Runnable last=pending.remove(r);
                if(last!=null)main.removeCallbacks(last);
                if(!trigger.equals(event)||!r.getBoolean("enabled")||!matches(r,false))continue;
                Runnable job=()->{
                    pending.remove(r);
                    try{
                        if(!running||!owner()||!matches(r,true))return;
                        JSONArray a=r.getJSONArray("actions");
                        for(int i=0;i<Math.min(16,a.length());i++)act(a.getJSONObject(i),r);
                        if(!a.getJSONObject(0).has("adaptive"))record(r,"已调度");
                    }catch(Throwable e){record(r,e.getClass().getSimpleName()+" "+String.valueOf(e.getMessage()));}
                };
                int delay=r.optInt("delayMs",0);
                if(delay>0){pending.put(r,job);main.postDelayed(job,Math.min(3600000,delay));}
                else job.run();
            }catch(Throwable e){record(r,e.getClass().getSimpleName()+" "+String.valueOf(e.getMessage()));}
        }
        boolean matches(JSONObject r,boolean dispatched)throws Exception{
            JSONObject cond=r.optJSONObject("condition");
            if(cond==null)return true;
            for(Iterator<String> keys=cond.keys();keys.hasNext();){
                String k=keys.next();
                switch(k){
                    case "pkg":if(!front.equals(cond.getString(k)))return false;break;
                    case "from":if(dispatched?front.equals(cond.getString(k)):!previous.equals(cond.getString(k)))return false;break;
                    case "charging":if(charging!=cond.getBoolean(k))return false;break;
                    case "wifi":if(wifi!=cond.getBoolean(k))return false;break;
                    case "minBattery":
                        int level=app.getSystemService(BatteryManager.class).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
                        if(level<cond.getInt(k))return false;break;
                    case "maxTemp":
                        Intent i=app.registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
                        if(i==null||i.getIntExtra("temperature",9999)>cond.getDouble(k)*10)return false;break;
                    default:return false;
                }
            }
            return true;
        }
        final Map<String,Runnable> trims=new HashMap<>();
        void trim(String pkg,JSONObject rule){
            if(!running || !owner())return;
            if(pkg.equals(front)){record(rule,"跳过 · 应用在前台");return;}
            try{
                android.content.pm.ApplicationInfo info=app.getPackageManager().getApplicationInfo(pkg,0);
                if((info.flags&1)!=0 || info.uid<10000 || info.uid>=100000)return;
                ActivityManager am=app.getSystemService(ActivityManager.class);
                List<ActivityManager.RunningAppProcessInfo> processes=am.getRunningAppProcesses();
                if(processes==null){record(rule,"无可清理进程");return;}
                int requested=0;
                for(ActivityManager.RunningAppProcessInfo p:processes){
                    if(p.uid!=info.uid || p.importance<ActivityManager.RunningAppProcessInfo.IMPORTANCE_CACHED
                        || !p.processName.startsWith(pkg+":") || p.processName.endsWith(":ijkservice") || p.processName.endsWith(":push") || p.processName.matches(".*:(MSF|video|mini.*)"))continue;
                    ActivityManager.class.getMethod("killApplicationProcess",String.class,int.class)
                        .invoke(am,p.processName,p.uid);requested++;
                }
                record(rule,"已请求清理 "+requested+" 个缓存子进程");
            }catch(android.content.pm.PackageManager.NameNotFoundException ignored){record(rule,"应用未安装");
            }catch(Throwable e){record(rule,"清理失败 "+e.getClass().getSimpleName());}
        }
        void act(JSONObject a)throws Exception{act(a,a);}
        void act(JSONObject a,JSONObject rule)throws Exception{
            if(a.has("toast"))msg(app,a.getString("toast"));
            else if(a.has("adaptive")){
                PowerManager pm=app.getSystemService(PowerManager.class);
                int policy=a.getInt("adaptive");
                int level=app.getSystemService(BatteryManager.class).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
                int target=2,uid=-1;
                if(!pm.isInteractive()||level<=15||pm.isPowerSaveMode()||policy==1)target=1;
                else if(pm.getCurrentThermalStatus()<PowerManager.THERMAL_STATUS_MODERATE){
                    if(policy==2&&busy)target=3;
                    if(policy==3&&!front.isEmpty())target=3;
                    if(policy==4 && !front.isEmpty())try{
                        android.content.pm.ApplicationInfo ai=app.getPackageManager().getApplicationInfo(front,0);
                        if(ai.category==0||(ai.flags&android.content.pm.ApplicationInfo.FLAG_IS_GAME)!=0){
                            target=3;if(ai.uid>=10000&&ai.uid<100000)uid=ai.uid;
                        }
                    }catch(android.content.pm.PackageManager.NameNotFoundException ignored){}
                }
                game(uid);
                String v=String.valueOf(target);
                if(!read(KP).equals(v)){mode(v);publishMode(app);}
            }
            else if(a.has("locationEnabled")){
                android.location.LocationManager lm=app.getSystemService(android.location.LocationManager.class);
                android.location.LocationManager.class.getMethod("setLocationEnabledForUser",boolean.class,UserHandle.class)
                    .invoke(lm,a.getBoolean("locationEnabled"),UserHandle.getUserHandleForUid(1000));
            }else if(a.has("nfcEnabled")){
                android.nfc.NfcAdapter nfc=android.nfc.NfcAdapter.getDefaultAdapter(app);
                if(nfc==null)throw new IllegalStateException("无 NFC 适配器");
                boolean on=a.getBoolean("nfcEnabled");
                if(nfc.isEnabled()!=on&&!Boolean.TRUE.equals(android.nfc.NfcAdapter.class.getMethod(on?"enable":"disable").invoke(nfc)))
                    throw new IllegalStateException("NFC 未接受请求");
            }
            else if(a.has("setKprofiles")){mode(a.getString("setKprofiles"));publishMode(app);}
            else if(a.has("trimCachedChildren")){
                JSONArray params=a.getJSONArray("trimCachedChildren");
                String pkg=params.getString(0);
                int delay=params.getInt(1);
                if(delay<1000||delay>3600000)throw new IllegalArgumentException("delay");
                Runnable task=()->{trims.remove(pkg);trim(pkg,rule);};
                Runnable old=trims.put(pkg,task);
                if(old!=null)main.removeCallbacks(old);
                main.postDelayed(task,delay);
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
            }else throw new IllegalArgumentException("未知动作");
        }
    }
}
