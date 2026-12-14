package com.android.settings;

import android.content.*;
import android.database.ContentObserver;
import android.graphics.*;
import android.os.*;
import android.provider.Settings;
import android.widget.*;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;
import miuix.preference.*;

public final class GauguinPage extends PreferenceFragment {
    static final String TITLE = "进阶设置";
    static final String[] MODES = {"停用调度干预", "省电", "均衡", "性能"};
    Context c;
    PreferenceScreen screen;
    DropDownPreference modeRow;
    CheckBoxPreference autoKpRow;

    final ContentObserver observer = new ContentObserver(new Handler(Looper.getMainLooper())) {
        @Override
        public void onChange(boolean self) {
            refresh();
        }
    };

    public static void brand(ImageView icon) {
        if (icon == null) return;
        boolean dark = (icon.getResources().getConfiguration().uiMode & 48) == 32;
        Bitmap bmp = Bitmap.createBitmap(1200, 260, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
        pen.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        pen.setTextSize(178);
        pen.setLetterSpacing(-0.045f);
        int ink = dark ? 0xfff2f6ff : 0xff162036;
        pen.setColor(ink);
        float x = (1200 - pen.measureText("HyperTi")) / 2;
        canvas.drawText("Hyper", x, 148, pen);
        x += pen.measureText("Hyper");
        pen.setShader(new LinearGradient(x, 18, x + 140, 148,
                dark ? 0xffecf5ff : 0xff75869d,
                dark ? 0xff6abaff : 0xff1774dc,
                Shader.TileMode.CLAMP));
        canvas.drawText("Ti", x, 148, pen);
        pen.setShader(null);
        pen.setTextSize(43);
        pen.setLetterSpacing(0.1f);
        pen.setTextAlign(Paint.Align.CENTER);
        canvas.drawText("4.0  ·  Titanium Edition", 600, 240, pen);
        icon.setBackground(null);
        icon.setImageTintList(null);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        icon.setImageBitmap(bmp);
        icon.post(() -> {
            int w = icon.getWidth(), h = icon.getHeight();
            if (w <= 0 || h <= 0) return;
            float factor = Math.min(1.50f,
                    icon.getResources().getDisplayMetrics().widthPixels * 0.88f
                            / (Math.min(w, h * 1200f / 260f) * 0.52f));
            icon.setScaleX(factor);
            icon.setScaleY(factor);
        });
        icon.setContentDescription("HyperTi 4.0 Titanium Edition");
    }

    public static void attach(PreferenceScreen parent) {
        if (parent == null) return;
        TextPreference row = new TextPreference(parent.getContext());
        row.setTitle(TITLE);
        row.setKey("gauguin_advanced");
        row.setPersistent(false);
        row.setFragment(GauguinPage.class.getName());
        parent.addPreference(row);
    }

    void refresh() {
        if (c == null || modeRow == null || autoKpRow == null) return;
        ContentResolver cr = c.getContentResolver();
        String v = Settings.Secure.getString(cr, "gauguin_kp_actual");
        if (v != null && v.matches("[0-3]")) {
            modeRow.setValue(v);
            modeRow.setSummary(MODES[Integer.parseInt(v)]);
        } else {
            modeRow.setSummary("未收到内核读回值");
        }
        String ak = Settings.Secure.getString(cr, "gauguin_auto_kp_actual");
        if ("1".equals(ak) || "0".equals(ak)) {
            autoKpRow.setChecked("1".equals(ak));
            autoKpRow.setSummary("息屏自动切省电、亮屏自动恢复");
        } else {
            autoKpRow.setSummary("未收到内核读回值");
        }
    }

    public void onResume() {
        super.onResume();
        ContentResolver cr = c.getContentResolver();
        for (String k : new String[]{"gauguin_kp_actual", "gauguin_auto_kp_actual"}) {
            cr.registerContentObserver(Settings.Secure.getUriFor(k), false, observer);
        }
        long ts = SystemClock.elapsedRealtime();
        Settings.Secure.putString(cr, "gauguin_kp_request", "read:" + ts);
        Settings.Secure.putString(cr, "gauguin_auto_kp_request", "read:" + ts);
        refresh();
    }

    public void onPause() {
        if (c != null) {
            c.getContentResolver().unregisterContentObserver(observer);
        }
        super.onPause();
    }

    static boolean enabled(Context c, String key) {
        return Settings.Secure.getInt(c.getContentResolver(), key, 1) == 1;
    }

    static void msg(Context c, String text) {
        Toast.makeText(c, text, Toast.LENGTH_LONG).show();
    }

    void add(Preference p, String title) {
        p.setPersistent(false);
        p.setTitle(title);
        screen.addPreference(p);
    }

    void group(String title) {
        add(new PreferenceCategory(c, null), title);
    }

    void toggle(String key, String title, String summary) {
        CheckBoxPreference p = new CheckBoxPreference(c);
        p.setKey(key);
        if (summary != null) {
            p.setSummary(summary);
        }
        add(p, title);
        p.setChecked(enabled(c, key));
        p.setOnPreferenceChangeListener((pref, value) -> {
            try {
                return Settings.Secure.putInt(c.getContentResolver(), key, (Boolean) value ? 1 : 0);
            } catch (Exception ex) {
                msg(c, ex.toString());
                return false;
            }
        });
    }

    public void onCreatePreferences(Bundle b, String key) {
        c = getContext();
        screen = getPreferenceManager().createPreferenceScreen(c);
        setPreferenceScreen(screen);

        group("系统功能");
        toggle("gauguin_ban_preload", "阻止系统应用预加载", null);
        toggle("gauguin_allow_third_party_theme", "允许第三方主题并防止自动恢复", null);
        toggle("gauguin_douyin_lowend_spoof", "抖音低配机伪装", "重启抖音生效");

        group("天气增强");
        toggle("gauguin_weather_hyper", "天气渲染增强", "解锁高等级设备渲染与完整特效，重启天气生效");
        toggle("gauguin_weather_app", "天气特效增强", "解锁动态天气特效与完整界面，重启天气生效");
        toggle("gauguin_weather_city", "解除天气城市数量上限", "解锁最多 1023 个城市，重启天气生效");

        group("内核调度");
        DropDownPreference d = new DropDownPreference(c);
        d.setKey("gauguin_kp_mode_ui");
        d.setEntries(MODES);
        d.setEntryValues(new String[]{"0", "1", "2", "3"});
        add(d, "性能档位");
        modeRow = d;
        d.setOnPreferenceChangeListener((p, v) -> {
            Settings.Secure.putString(c.getContentResolver(), "gauguin_kp_request",
                    v + ":" + SystemClock.elapsedRealtime());
            return false;
        });

        CheckBoxPreference ak = new CheckBoxPreference(c);
        ak.setKey("gauguin_auto_kp_ui");
        ak.setSummary("息屏自动切省电、亮屏自动恢复");
        add(ak, "亮熄屏自动切换");
        autoKpRow = ak;
        ak.setOnPreferenceChangeListener((p, v) -> {
            Settings.Secure.putString(c.getContentResolver(), "gauguin_auto_kp_request",
                    ((Boolean) v ? "1" : "0") + ":" + SystemClock.elapsedRealtime());
            return false;
        });

        refresh();
    }
}
