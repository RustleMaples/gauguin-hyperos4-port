package com.android.settings;

import android.app.*;
import android.graphics.*;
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

    public static void brand(ImageView icon){
        if(icon==null)return;
        boolean dark=(icon.getResources().getConfiguration().uiMode&48)==32;
        Bitmap bmp=Bitmap.createBitmap(1200,260,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(bmp);
        Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
        pen.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        pen.setTextSize(178);
        pen.setLetterSpacing(-0.045f);
        int ink=dark?0xfff2f6ff:0xff162036;
        pen.setColor(ink);
        float x=(1200-pen.measureText("HyperTi"))/2;
        canvas.drawText("Hyper",x,148,pen);
        x+=pen.measureText("Hyper");
        pen.setShader(new LinearGradient(x,18,x+140,148,dark?0xffecf5ff:0xff75869d,
                dark?0xff6abaff:0xff1774dc,Shader.TileMode.CLAMP));
        canvas.drawText("Ti",x,148,pen);
        pen.setShader(null);
        pen.setTextSize(43);
        pen.setLetterSpacing(0.1f);
        pen.setTextAlign(Paint.Align.CENTER);
        canvas.drawText("4.0  ·  Titanium Edition",600,240,pen);
        icon.setBackground(null);
        icon.setImageTintList(null);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        icon.setImageBitmap(bmp);
        icon.post(()->{
            int w=icon.getWidth(),h=icon.getHeight();
            if(w<=0||h<=0)return;
            float factor=Math.min(1.50f,icon.getResources().getDisplayMetrics().widthPixels*0.88f/(Math.min(w,h*1200f/260f)*0.52f));
            icon.setScaleX(factor);
            icon.setScaleY(factor);
        });
        icon.setContentDescription("HyperTi 4.0 Titanium Edition");
    }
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
        group("情景模式 · Ti Profiles");
        toggle(ENGINE,"启用情景引擎");
        status=new TextPreference(c);
        add(status,"活跃规则");
        refresh();
        row("新建规则","选择触发条件和动作，或编辑 JSON",null,SAMPLE);
        TextPreference history=new TextPreference(c);
        add(history,"执行记录");
        history.setOnPreferenceClickListener(pref->{
            String h=Settings.Secure.getString(c.getContentResolver(),"gauguin_history");
            new AlertDialog.Builder(c).setTitle("最近调度记录").setMessage(h==null?"暂无记录":h).setPositiveButton("关闭",null).show();
            return true;
        });
        DropDownPreference policy=new DropDownPreference(c);
        String[] modes={"手动","省电","均衡","流畅","游戏"};
        policy.setEntries(modes);
        policy.setEntryValues(new String[]{"0","1","2","3","4"});
        add(policy,"自动调度 · Ti Engine");
        int selected=Math.max(0,Math.min(4,Settings.Secure.getInt(c.getContentResolver(),"gauguin_auto",0)));
        policy.setValue(String.valueOf(selected));
        String[] details={"手动选择内核档位","使用内核省电档","亮屏时按 CPU 负载切换档位","优先保障前台响应","实验性线程优化，退出游戏时恢复"};
        policy.setSummary(details[selected]);
        policy.setOnPreferenceChangeListener((pref,value)->{
            int i=Integer.parseInt(value.toString());
            if(!Settings.Secure.putInt(c.getContentResolver(),"gauguin_auto",i))return false;
            if(i==0)Settings.Secure.putString(c.getContentResolver(),"gauguin_kp_request","2:"+SystemClock.elapsedRealtime());
            start(c);policy.setSummary(details[i]);return true;
        });
        TextPreference share=new TextPreference(c);
        add(share,"导入或导出规则包");
        share.setSummary("使用剪贴板传递 JSON 数组，导入后默认停用");
        share.setOnPreferenceClickListener(pref->{
            new AlertDialog.Builder(c).setItems(new String[]{"复制全部规则","从剪贴板导入"},(dlg,i)->{
                try{
                    ClipboardManager cb=c.getSystemService(ClipboardManager.class);
                    if(i==0){
                        JSONArray all=new JSONArray();
                        for(Object v:store(c).getAll().values())all.put(new JSONObject(v.toString()));
                        cb.setPrimaryClip(ClipData.newPlainText("Gauguin",all.toString(2)));
                    }else{
                        String text=cb.getPrimaryClip().getItemAt(0).getText().toString();
                        if(text.length()>60000)throw new JSONException("超过 60 KB");
                        JSONArray all=new JSONArray(text);
                        if(all.length()+store(c).getAll().size()>60)throw new JSONException("最多 60 条");
                        SharedPreferences.Editor edit=store(c).edit();
                        for(int n=0;n<all.length();n++){
                            JSONObject j=all.getJSONObject(n);
                            validate(j.put("enabled",false));
                            edit.putString(UUID.randomUUID().toString(),j.put("enabled",false).toString());
                        }
                        edit.apply();onCreatePreferences(null,null);
                    }
                }catch(Exception e){msg(c,"请检查 JSON 规则包格式");}
            }).show();return true;
        });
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
        Spinner event=choices(box,"何时触发","亮屏","熄屏","前台应用切换","接入电源","断开电源","连接 Wi-Fi","断开 Wi-Fi","离开应用");
        EditText pkg=new EditText(c);pkg.setHint("限定前台包名（选填）");pkg.setSingleLine();box.addView(pkg);
        Button picker=new Button(c);picker.setText("选择应用");box.addView(picker);
        picker.setOnClickListener(v->{
            android.content.pm.PackageManager pm=c.getPackageManager();
            TreeMap<String,String> apps=new TreeMap<>();
            for(android.content.pm.ResolveInfo ri:pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0))
                apps.put(ri.loadLabel(pm)+" · "+ri.activityInfo.packageName,ri.activityInfo.packageName);
            String[] labels=apps.keySet().toArray(new String[0]);
            new AlertDialog.Builder(c).setItems(labels,(dlg,i)->pkg.setText(apps.get(labels[i]))).show();
        });
        EditText delay=new EditText(c);delay.setHint("延迟秒数（0 至 3600）");delay.setInputType(2);box.addView(delay);
        EditText battery=new EditText(c);battery.setHint("最低电量 %（选填）");battery.setInputType(2);box.addView(battery);
        EditText temp=new EditText(c);temp.setHint("最高电池温度 °C（选填）");temp.setInputType(8194);box.addView(temp);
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
                if(e==5||e==6)cond.put("wifi",e==5);
                if(e==7&&pkg.length()==0){pkg.setError("请选择应用");return;}
                if(e==3||e==4)cond.put("charging",e==3);
                if(pkg.length()>0)cond.put(e==7?"from":"pkg",pkg.getText().toString().trim());
                if(battery.length()>0){
                    int min=Integer.parseInt(battery.getText().toString());
                    if(min>100){battery.setError("请输入 0 至 100");return;}
                    cond.put("minBattery",min);
                }
                if(temp.length()>0)cond.put("maxTemp",Double.parseDouble(temp.getText().toString()));
                if(a==0)act.put("toast",m.isEmpty()?n:m);else act.put("setKprofiles",a-1);
                JSONObject rule=new JSONObject().put("name",n).put("enabled",enable.isChecked())
                    .put("condition",cond).put("trigger",new String[]{"screenOn","screenOff","frontPkgChanged","batteryCharging","batteryCharging","wifiChanged","wifiChanged","frontPkgChanged"}[e])
                    .put("actions",new JSONArray().put(act));
                if(delay.length()>0)rule.put("delayMs",Math.min(3600,Integer.parseInt(delay.getText().toString()))*1000);
                dialog.dismiss();
                if(button==-3)editor("编辑 JSON",null,rule.toString());
                else{store(c).edit().putString(UUID.randomUUID().toString(),rule.toString()).apply();start(c);onCreatePreferences(null,null);}
            }catch(Exception ex){msg(c,ex.toString());}
        });
    }
    static void validate(JSONObject j)throws JSONException{
                    if(j.getString("name").trim().isEmpty())throw new JSONException("请填写名称"); j.getBoolean("enabled");
                    if(!j.getString("trigger").matches("screenOn|screenOff|frontPkgChanged|wifiChanged|batteryCharging"))
                        throw new JSONException("不支持的触发器");
                    JSONArray actions=j.getJSONArray("actions");
                    if(actions.length()<1||actions.length()>16)throw new JSONException("请指定 1 至 16 个动作");
                    for(int i=0;i<actions.length();i++){
                        JSONObject a=actions.getJSONObject(i);
                        if(a.length()!=1 || !a.keys().next().matches("toast|setKprofiles|setProp|putSetting|forceStop|trimCachedChildren|shell"))
                            throw new JSONException("不支持的动作");
                    }
        int delay=j.optInt("delayMs",0);
        if(delay<0||delay>3600000)throw new JSONException("延迟超出范围");
        JSONObject cond=j.optJSONObject("condition");
        if(j.has("condition")&&cond==null)throw new JSONException("条件须为 JSON 对象");
        if(cond!=null)for(Iterator<String> it=cond.keys();it.hasNext();){
            String k=it.next();
            if(!k.matches("pkg|from|wifi|charging|minBattery|maxTemp"))throw new JSONException("未知条件 "+k);
        }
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
            LinearLayout editorBox=new LinearLayout(c);editorBox.setOrientation(LinearLayout.VERTICAL);
            editorBox.addView(input,-1,-2);
            AlertDialog dlg=new AlertDialog.Builder(c).setTitle(title).setView(editorBox)
                .setNegativeButton("取消",null).setPositiveButton("保存",null).create();
            dlg.setButton(-3,"格式化",(DialogInterface.OnClickListener)null);
            dlg.show();
            dlg.getButton(-3).setOnClickListener(v->{try{input.setText(new JSONObject(input.getText().toString()).toString(2));}catch(Exception e){input.setError(e.getMessage());}});
            if(id!=null){
                Button remove=new Button(c);
                remove.setText("删除此规则");
                remove.setOnClickListener(v->new AlertDialog.Builder(c).setTitle("删除此规则？")
                    .setNegativeButton("取消",null).setPositiveButton("删除",(d,i)->{
                        store(c).edit().remove(id).apply();start(c);dlg.dismiss();onCreatePreferences(null,null);
                    }).show());
                editorBox.addView(remove);
            }
            dlg.getButton(-1).setOnClickListener(view->{
                try {
                    JSONObject j=new JSONObject(input.getText().toString());
                    validate(j);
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
            int auto=Settings.Secure.getInt(c.getContentResolver(),"gauguin_auto",0);
            if(auto>=1&&auto<=4)for(String event:new String[]{"frontPkgChanged","screenOn","screenOff","batteryCharging"})
                rules.put(new JSONObject().put("name","自动调度 · "+event).put("enabled",true).put("trigger",event)
                    .put("actions",new JSONArray().put(new JSONObject().put("adaptive",auto))).toString());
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
