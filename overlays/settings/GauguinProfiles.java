package com.android.server;

import android.content.ContentResolver;
import android.content.Context;
import android.database.ContentObserver;
import android.os.Handler;
import android.os.HandlerThread;
import android.provider.Settings;
import android.util.Log;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

public final class GauguinProfiles {
    private static final String TAG = "GauguinKProfiles";
    private static final File KP_MODE = new File("/sys/module/kprofiles/parameters/kp_mode");
    private static final File AUTO_KP = new File("/sys/module/kprofiles/parameters/auto_kprofiles");
    private static boolean sInitialized;

    private GauguinProfiles() {}

    public static synchronized void init(final Context app) {
        if (sInitialized || app == null) {
            return;
        }
        sInitialized = true;
        HandlerThread ht = new HandlerThread(TAG);
        ht.start();
        final Handler h = new Handler(ht.getLooper());
        final ContentResolver cr = app.getContentResolver();

        cr.registerContentObserver(
            Settings.Secure.getUriFor("gauguin_kp_request"),
            false,
            new ContentObserver(h) {
                @Override
                public void onChange(boolean selfChange) {
                    try {
                        String req = Settings.Secure.getString(cr, "gauguin_kp_request");
                        if (req != null && req.matches("[0-3]:[0-9]+")) {
                            writeSysfs(KP_MODE, req.substring(0, 1) + "\n");
                        }
                        publishKpMode(cr);
                    } catch (Throwable t) {
                        Log.e(TAG, "kp_mode update failed", t);
                        putSafe(cr, "gauguin_kp_actual", "error");
                    }
                }
            });

        cr.registerContentObserver(
            Settings.Secure.getUriFor("gauguin_auto_kp_request"),
            false,
            new ContentObserver(h) {
                @Override
                public void onChange(boolean selfChange) {
                    try {
                        String req = Settings.Secure.getString(cr, "gauguin_auto_kp_request");
                        if (req != null && req.matches("[01]:[0-9]+")) {
                            writeSysfs(AUTO_KP, req.charAt(0) == '1' ? "Y\n" : "N\n");
                        }
                        publishAutoKp(cr);
                    } catch (Throwable t) {
                        Log.e(TAG, "auto_kprofiles update failed", t);
                        putSafe(cr, "gauguin_auto_kp_actual", "error");
                    }
                }
            });

        ContentObserver weatherObs = new ContentObserver(h) {
            @Override
            public void onChange(boolean selfChange) {
                publishWeatherFlags(cr);
            }
        };
        cr.registerContentObserver(Settings.Secure.getUriFor("gauguin_weather_hyper"), false, weatherObs);
        cr.registerContentObserver(Settings.Secure.getUriFor("gauguin_weather_app"), false, weatherObs);
        cr.registerContentObserver(Settings.Secure.getUriFor("gauguin_weather_city"), false, weatherObs);

        h.post(new Runnable() {
            @Override
            public void run() {
                publishAll(cr);
            }
        });
    }

    private static void publishAll(ContentResolver cr) {
        try {
            publishKpMode(cr);
        } catch (Throwable t) {
            Log.w(TAG, "initial kp_mode read failed", t);
            putSafe(cr, "gauguin_kp_actual", "error");
        }
        try {
            publishAutoKp(cr);
        } catch (Throwable t) {
            Log.w(TAG, "initial auto_kprofiles read failed", t);
            putSafe(cr, "gauguin_auto_kp_actual", "error");
        }
        publishWeatherFlags(cr);
    }

    private static void publishWeatherFlags(ContentResolver cr) {
        try {
            int h = Settings.Secure.getInt(cr, "gauguin_weather_hyper", 1) != 0 ? 1 : 0;
            int a = Settings.Secure.getInt(cr, "gauguin_weather_app", 1) != 0 ? 2 : 0;
            int c = Settings.Secure.getInt(cr, "gauguin_weather_city", 1) != 0 ? 4 : 0;
            Class.forName("android.os.SystemProperties")
                .getMethod("set", String.class, String.class)
                .invoke(null, "persist.sys.gauguin_weather", Integer.toString(h | a | c));
        } catch (Throwable t) {
            Log.w(TAG, "weather prop sync failed", t);
        }
    }

    private static void publishKpMode(ContentResolver cr) throws IOException {
        String v = readSysfs(KP_MODE);
        putSafe(cr, "gauguin_kp_actual", v.matches("[0-3]") ? v : "error");
    }

    private static void publishAutoKp(ContentResolver cr) throws IOException {
        String v = readSysfs(AUTO_KP);
        String norm = "error";
        if ("Y".equalsIgnoreCase(v) || "1".equals(v)) {
            norm = "1";
        } else if ("N".equalsIgnoreCase(v) || "0".equals(v)) {
            norm = "0";
        }
        putSafe(cr, "gauguin_auto_kp_actual", norm);
    }

    private static void putSafe(ContentResolver cr, String key, String val) {
        try {
            Settings.Secure.putString(cr, key, val);
        } catch (Throwable ignored) {}
    }

    private static String readSysfs(File f) throws IOException {
        byte[] buf = new byte[64];
        try (FileInputStream in = new FileInputStream(f)) {
            int n = in.read(buf);
            if (n <= 0) {
                throw new IOException("Empty sysfs read: " + f);
            }
            return new String(buf, 0, n, StandardCharsets.UTF_8).trim();
        }
    }

    private static void writeSysfs(File f, String val) throws IOException {
        try (FileOutputStream out = new FileOutputStream(f)) {
            out.write(val.getBytes(StandardCharsets.UTF_8));
        }
    }
}
