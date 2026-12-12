"""Compile Settings additions against compile-only API declarations."""
import tempfile, subprocess, os
from pathlib import Path

sdk = Path(os.environ.get('ANDROID_HOME','/mnt/c/Users/13722/AppData/Local/Android/Sdk'))
android = sdk/'platforms/android-35/android.jar'
source = Path(__file__).resolve().parents[1]/'overlays/settings/GauguinPage.java'
api = {
'android.app.TaskStackListener':'',
'android.app.ActivityTaskManager':'public static native ActivityTaskManager getInstance(); public native void registerTaskStackListener(TaskStackListener t); public native void unregisterTaskStackListener(TaskStackListener t);',
'androidx.preference.Preference': """
public interface OnPreferenceChangeListener { boolean onPreferenceChange(Preference p,Object v); }
public interface OnPreferenceClickListener { boolean onPreferenceClick(Preference p); }
public native void setOnPreferenceChangeListener(OnPreferenceChangeListener l);
public native void setOnPreferenceClickListener(OnPreferenceClickListener l);
public native Context getContext(); public native void setFragment(String s); public native void setPersistent(boolean b);
public native void setTitle(CharSequence s);
public native void setSummary(CharSequence s);
public native void setKey(String s);
""",
'androidx.preference.PreferenceScreen extends Preference':'public native boolean addPreference(Preference p);',
'androidx.preference.PreferenceManager':'public native PreferenceScreen createPreferenceScreen(Context c);',
'miuix.preference.PreferenceFragment':"""
public native Context getContext();
public void onResume(){} public void onPause(){} public native PreferenceManager getPreferenceManager();
public native void setPreferenceScreen(PreferenceScreen p);
""",
'miuix.preference.CheckBoxPreference extends Preference':'public CheckBoxPreference(Context c){} public native void setChecked(boolean v);',
'miuix.preference.TextPreference extends Preference':'public TextPreference(Context c){}',
'miuix.preference.PreferenceCategory extends Preference':'public PreferenceCategory(Context c,android.util.AttributeSet a){}',
'miuix.preference.DropDownPreference extends Preference':"""
public DropDownPreference(Context c){}
public native void setEntries(CharSequence[] e);
public native void setEntryValues(CharSequence[] e);
public native void setValue(String s);
""",
'com.android.settingslib.miuisettings.preference.PreferenceActivity':"""
public static class Header {
 public CharSequence title,key; public String fragment; public long id; public int iconRes;
}
"""}
with tempfile.TemporaryDirectory() as tmp:
    d=Path(tmp)
    for spec, body in api.items():
        pkg,cls=spec.rsplit('.',1)
        (d/(cls.split()[0]+'.java')).write_text(f'package {pkg}; import android.content.Context; import androidx.preference.*; public class {cls} {{ {body} }}')
    subprocess.run(['javac','--release','8','-cp',android,'-d',d,*d.glob('*.java'),source,source.with_name('GauguinProfiles.java')],check=True)
    subprocess.run(['java','-cp',sdk/'build-tools/36.0.0/lib/d8.jar','com.android.tools.r8.D8','--lib',android,'--min-api','35','--output',d,*sorted((d/'com/android/settings').glob('*.class'))],check=True)
    Path('page.dex').write_bytes((d/'classes.dex').read_bytes())
    subprocess.run(['java','-cp',sdk/'build-tools/36.0.0/lib/d8.jar','com.android.tools.r8.D8','--lib',android,'--min-api','35','--output',d,*sorted((d/'com/android/server').glob('*.class'))],check=True)
    Path('profiles.dex').write_bytes((d/'classes.dex').read_bytes())
