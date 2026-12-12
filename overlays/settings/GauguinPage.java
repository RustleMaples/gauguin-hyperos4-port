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
    static final String[] MODES={"停用调度干预","省电","均衡","性能"};
    Context c;
    PreferenceScreen screen;

    public static void attach(PreferenceScreen parent){
        if(parent==null)return;
        TextPreference row=new TextPreference(parent.getContext());
        row.setTitle(TITLE);
        row.setKey("gauguin_advanced");
        row.setPersistent(false);
        row.setFragment(GauguinPage.class.getName());
        parent.addPreference(row);
    }
    DropDownPreference modeRow;
    TextPreference status;
    final android.database.ContentObserver observer=new android.database.ContentObserver(new Handler(Looper.getMainLooper())){
        public void onChange(boolean self){refresh();}
    };
    void refresh(){
        if(status==null)return;
        ContentResolver cr=c.getContentResolver();
        String v=Settings.Secure.getString(cr,"gauguin_kp_actual");
        if(v!=null&&v.matches("[0-3]")){
            modeRow.setValue(v);
            modeRow.setSummary(MODES[Integer.parseInt(v)]);
        }else modeRow.setSummary("未收到内核读回值");
        String state=Settings.Secure.getString(cr,"gauguin_status");
        status.setSummary(state==null?"等待系统服务响应":state);
    }
    public void onResume(){
        super.onResume();
        for(String k:new String[]{"gauguin_status","gauguin_kp_actual"})
            c.getContentResolver().registerContentObserver(Settings.Secure.getUriFor(k),false,observer);
        Settings.Secure.putString(c.getContentResolver(),"gauguin_kp_request","read:"+SystemClock.elapsedRealtime());
        refresh();
    }
    public void onPause(){c.getContentResolver().unregisterContentObserver(observer);super.onPause();}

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
        modeRow=d;
        d.setOnPreferenceChangeListener((p,v)->{
            Settings.Secure.putString(c.getContentResolver(),"gauguin_kp_request",v+":"+SystemClock.elapsedRealtime());
            return false;
        });
        group("情景模式");
        toggle(ENGINE,"启用情景引擎");
        status=new TextPreference(c);
        add(status,"活跃规则");
        refresh();
        row("新建规则","选择触发条件和动作，或编辑 JSON",null,SAMPLE);
        group("我的规则");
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
            if(id==null && SAMPLE.equals(raw)){wizard();return true;}
            editor(title,id,raw);
            return true;
        });
    }
    Spinner choices(LinearLayout box,String label,String... items){
        TextView t=new TextView(c);t.setText(label);t.setTextSize(15);box.addView(t);
        Spinner sp=new Spinner(c);
        sp.setAdapter(new ArrayAdapter<String>(c,android.R.layout.simple_spinner_dropdown_item,items));
        box.addView(sp,-1,(int)(56*c.getResources().getDisplayMetrics().density));
        return sp;
    }
    void wizard(){
        int pad=(int)(20*c.getResources().getDisplayMetrics().density);
        LinearLayout box=new LinearLayout(c);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(pad,pad,pad,pad);
        ScrollView sv=new ScrollView(c);sv.addView(box);
        EditText name=new EditText(c);name.setHint("规则名称");name.setSingleLine();box.addView(name);
        Spinner event=choices(box,"何时触发","亮屏","熄屏","前台应用切换","接入电源","断开电源");
        EditText pkg=new EditText(c);pkg.setHint("限定前台包名（选填）");pkg.setSingleLine();box.addView(pkg);
        Spinner action=choices(box,"执行动作","显示提醒","停用调度干预","省电档","均衡档","性能档");
        EditText message=new EditText(c);message.setHint("提醒文字（留空使用规则名）");box.addView(message);
        CheckBox enable=new CheckBox(c);enable.setText("保存后启用此规则");box.addView(enable);
        AlertDialog dialog=new AlertDialog.Builder(c).setTitle("新建规则").setView(sv)
            .setNeutralButton("编辑 JSON",null).setNegativeButton("取消",null).setPositiveButton("保存",null).create();
        dialog.show();
        for(int button:new int[]{-1,-3})dialog.getButton(button).setOnClickListener(v->{
            try{
                String n=name.getText().toString().trim(),m=message.getText().toString().trim();
                if(n.isEmpty()&&button==-1){name.setError("请填写规则名称");return;}
                int e=event.getSelectedItemPosition(),a=action.getSelectedItemPosition();
                JSONObject cond=new JSONObject(),act=new JSONObject();
                if(e>=3)cond.put("charging",e==3);
                if(pkg.length()>0)cond.put("pkg",pkg.getText().toString().trim());
                if(a==0)act.put("toast",m.isEmpty()?n:m);else act.put("setKprofiles",a-1);
                JSONObject rule=new JSONObject().put("name",n).put("enabled",enable.isChecked())
                    .put("condition",cond).put("trigger",new String[]{"screenOn","screenOff","frontPkgChanged","batteryCharging","batteryCharging"}[e])
                    .put("actions",new JSONArray().put(act));
                dialog.dismiss();
                if(button==-3)editor("编辑 JSON",null,rule.toString());
                else{store(c).edit().putString(UUID.randomUUID().toString(),rule.toString()).apply();start(c);onCreatePreferences(null,null);}
            }catch(Exception ex){msg(c,ex.toString());}
        });
    }
    void editor(String title,String id,String raw){
            EditText input=new EditText(c);
            input.setTypeface(android.graphics.Typeface.MONOSPACE);
            input.setTextSize(14);input.setGravity(android.view.Gravity.TOP);
            input.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            input.setMinLines(7);
            input.setMaxLines(16);
            try {input.setText(new JSONObject(id==null?raw:store(c).getString(id,raw)).toString(2));}
            catch(Exception e){input.setText(raw);}
            AlertDialog dlg=new AlertDialog.Builder(c).setTitle(title).setView(input)
                .setNegativeButton("取消",null).setPositiveButton("保存",null).create();
            dlg.setButton(-3,"格式化",(DialogInterface.OnClickListener)null);
            dlg.show();
            dlg.getButton(-3).setOnClickListener(v->{try{input.setText(new JSONObject(input.getText().toString()).toString(2));}catch(Exception e){input.setError(e.getMessage());}});
            dlg.getButton(-1).setOnClickListener(view->{
                try {
                    JSONObject j=new JSONObject(input.getText().toString());
                    if(j.getString("name").trim().isEmpty())throw new JSONException("请填写名称"); j.getBoolean("enabled");
                    if(!j.getString("trigger").matches("screenOn|screenOff|frontPkgChanged|batteryCharging"))
                        throw new JSONException("不支持的触发器");
                    JSONArray actions=j.getJSONArray("actions");
                    if(actions.length()<1||actions.length()>16)throw new JSONException("请指定 1 至 16 个动作");
                    for(int i=0;i<actions.length();i++){
                        JSONObject a=actions.getJSONObject(i);
                        if(a.length()!=1 || !a.keys().next().matches("toast|setKprofiles|setProp|putSetting|forceStop|trimCachedChildren|shell"))
                            throw new JSONException("不支持的动作");
                    }
                    store(c).edit().putString(id==null?UUID.randomUUID().toString():id,j.toString()).apply();
                    start(c);dlg.dismiss();onCreatePreferences(null,null);
                } catch(Exception e){input.setError(e.getMessage());}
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
            String key="gauguin_profile_config";
            if(!rules.toString().equals(Settings.Secure.getString(c.getContentResolver(),key)))
                Settings.Secure.putString(c.getContentResolver(),key,rules.toString());
        }catch(Exception e){android.util.Log.e("Gauguin","publish",e);}
    }
}
