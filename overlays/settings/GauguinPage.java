package com.android.settings;

import android.app.*;
import android.content.*;
import android.os.*;
import android.provider.Settings;
import android.widget.*;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;
import miuix.preference.*;
import com.android.settingslib.miuisettings.preference.PreferenceActivity.Header;
import java.io.*;
import java.nio.file.Files;
import java.util.*;
import org.json.*;

public final class GauguinPage extends PreferenceFragment {
    static final String TITLE="进阶设置", ENGINE="gauguin_profiles";
    static final File KP=new File("/sys/module/kprofiles/parameters/kp_mode");
    static final File DIR=new File("/sdcard/GauguinDev/profiles");
    static final String SAMPLE="{\"name\":\"亮屏提醒\",\"enabled\":false,\"trigger\":\"screenOn\",\"condition\":{},\"actions\":[{\"toast\":\"屏幕已亮起\"}]}";
    static final String[] MODES={"自动","省电","均衡","性能"};
    Context c;
    PreferenceScreen screen;

    public static void header(List<Header> list) {
        for(Header h:list) if(TITLE.contentEquals(h.title==null?"":h.title)) return;
        Header h=new Header();
        h.title=TITLE;
        h.key="gauguin_advanced";
        h.id=0x67756775;
        h.fragment=GauguinPage.class.getName();
        h.iconRes=android.R.drawable.ic_menu_preferences;
        list.add(h);
    }

    static boolean enabled(Context c,String key) {
        return Settings.Secure.getInt(c.getContentResolver(),key,ENGINE.equals(key)?0:1)==1;
    }
    static void msg(Context c,String text) {
        Toast.makeText(c,text,Toast.LENGTH_LONG).show();
    }
    void add(Preference p,String title) {
        p.setPersistent(false);
        p.setTitle(title);
        screen.addPreference(p);
    }
    void group(String title) { add(new PreferenceCategory(c,null),title); }
    void toggle(String key,String title) {
        CheckBoxPreference p=new CheckBoxPreference(c);
        p.setKey(key);
        add(p,title);
        p.setChecked(enabled(c,key));
        p.setOnPreferenceChangeListener((pref,value)->{
            try {
                if(!Settings.Secure.putInt(c.getContentResolver(),key,(Boolean)value?1:0)) return false;
                if(ENGINE.equals(key)) start(c);
                return true;
            } catch(Exception ex) {msg(c,ex.toString());return false;}
        });
    }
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
    public void onCreatePreferences(Bundle b,String key) {
        c=getContext();
        screen=getPreferenceManager().createPreferenceScreen(c);
        setPreferenceScreen(screen);
        group("系统开关");
        toggle("gauguin_ban_preload","阻止系统应用预加载");
        toggle("gauguin_allow_third_party_theme","允许第三方主题并防止自动恢复");
        toggle("gauguin_douyin_lowend_spoof","抖音低配机模式（重启抖音生效）");
        group("内核性能");
        DropDownPreference d=new DropDownPreference(c);
        d.setEntries(MODES);
        d.setEntryValues(new String[]{"0","1","2","3"});
        add(d,"性能档位");
        try {String v=read(KP); d.setValue(v); d.setSummary(MODES[Integer.parseInt(v)]);}
        catch(Exception e){d.setSummary("无法读取 kp_mode，请检查系统权限");}
        d.setOnPreferenceChangeListener((p,v)->{
            try {mode(v.toString());d.setSummary(MODES[Integer.parseInt(v.toString())]);return true;}
            catch(Exception e){msg(c,e.toString());return false;}
        });
        group("情景模式");
        toggle(ENGINE,"启用 JSON 情景引擎");
        row("新建规则","从亮屏提醒模板开始",null,SAMPLE);
        for(Map.Entry<String,?> entry:store(c).getAll().entrySet()) {
            String id=entry.getKey(), raw=entry.getValue().toString();
            try {
                JSONObject j=new JSONObject(raw);
                String name=j.getString("name");
                CheckBoxPreference check=new CheckBoxPreference(c);
                add(check,name);
                check.setChecked(j.getBoolean("enabled"));
                check.setOnPreferenceChangeListener((p,v)->{
                    try {store(c).edit().putString(id,j.put("enabled",v).toString()).apply();start(c);return true;}
                    catch(Exception ex){return false;}
                });
                row("编辑 "+name,j.getString("trigger"),id,raw);
            } catch(Exception e){msg(c,e.toString());}
        }
        File[] files=DIR.listFiles(f->f.isFile() && f.getName().endsWith(".json"));
        if(files!=null) for(File f:files) try {
            row("导入 "+f.getName(),"确认保存后使用私有副本",null,read(f));
        } catch(IOException ex){msg(c,ex.toString());}
    }
    void row(String title,String summary,String id,String raw) {
        TextPreference p=new TextPreference(c);
        add(p,title);
        p.setSummary(summary);
        p.setOnPreferenceClickListener(pref->{
            EditText input=new EditText(c);
            input.setMinLines(7);
            input.setMaxLines(16);
            try {input.setText(new JSONObject(id==null?raw:store(c).getString(id,raw)).toString(2));}
            catch(Exception e){input.setText(raw);}
            AlertDialog dlg=new AlertDialog.Builder(c).setTitle(title).setView(input)
                .setNegativeButton("取消",null).setPositiveButton("保存",null).create();
            dlg.show();
            dlg.getButton(-1).setOnClickListener(view->{
                try {
                    JSONObject j=new JSONObject(input.getText().toString());
                    j.getString("name"); j.getBoolean("enabled");
                    if(!j.getString("trigger").matches("screenOn|screenOff|frontPkgChanged|batteryCharging"))
                        throw new JSONException("不支持的触发器");
                    JSONArray actions=j.getJSONArray("actions");
                    for(int i=0;i<actions.length();i++){
                        JSONObject a=actions.getJSONObject(i);
                        if(a.length()!=1 || !a.keys().next().matches("toast|setKprofiles|setProp|putSetting|forceStop|shell"))
                            throw new JSONException("不支持的动作");
                    }
                    store(c).edit().putString(id==null?UUID.randomUUID().toString():id,j.toString()).apply();
                    start(c);dlg.dismiss();onCreatePreferences(null,null);
                } catch(Exception e){input.setError(e.getMessage());}
            });
            return true;
        });
    }
    static SharedPreferences store(Context c){return c.getSharedPreferences("gauguin_rules",0);}
    public static void start(Context c) {
        if(!"com.android.settings".equals(Application.getProcessName()))return;
        try {
            JSONArray rules=new JSONArray();
            for(Object v:store(c).getAll().values()){
                JSONObject j=new JSONObject(v.toString());
                if(j.getBoolean("enabled"))rules.put(v.toString());
            }
            if(rules.length()>64||rules.toString().length()>60000)throw new IllegalArgumentException("Rule limit");
            Settings.Secure.putString(c.getContentResolver(),"gauguin_profile_config",rules.toString());
        }catch(Exception e){android.util.Log.e("Gauguin","publish",e);}
    }
}
