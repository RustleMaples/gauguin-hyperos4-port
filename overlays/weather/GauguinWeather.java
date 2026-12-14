package com.gauguin.advanced;

import android.content.Context;
import android.system.Os;
import android.system.OsConstants;
import android.util.Log;
import java.io.BufferedReader;
import java.io.FileReader;
import java.util.concurrent.atomic.AtomicBoolean;

public final class GauguinWeather {
    private static final String TAG = "GauguinWeather";
    private static final String LIB_PATH = "/system_ext/lib64/libgauguin_weather.so";
    private static final int TARGET_HYPER = 1;
    private static final int TARGET_APP = 2;
    private static final int CITY_LIMIT = 1023;
    private static final AtomicBoolean sStarted = new AtomicBoolean(false);

    private GauguinWeather() {}

    public static void start(final Context ctx) {
        if (ctx == null) {
            return;
        }
        final int hyperFlag = GauguinNative.getSecureInt(ctx, "gauguin_weather_hyper", 1) != 0 ? 1 : 0;
        final int appFlag = GauguinNative.getSecureInt(ctx, "gauguin_weather_app", 1) != 0 ? 2 : 0;
        final int cityFlag = GauguinNative.getSecureInt(ctx, "gauguin_weather_city", 1) != 0 ? 4 : 0;
        if ((hyperFlag | appFlag | cityFlag) == 0) {
            return;
        }
        if (!sStarted.compareAndSet(false, true)) {
            return;
        }
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                runPatch(hyperFlag, appFlag | cityFlag);
            }
        }, TAG);
        t.setDaemon(true);
        t.start();
    }

    private static void runPatch(int hyperFlags, int appFlags) {
        try {
            System.load(LIB_PATH);
        } catch (Throwable t) {
            Log.w(TAG, "load failed", t);
            return;
        }

        int pageSize = 4096;
        try {
            int ps = (int) Os.sysconf(OsConstants._SC_PAGESIZE);
            if (ps >= 4096) {
                pageSize = ps;
            }
        } catch (Throwable ignored) {}

        boolean doneHyper = (hyperFlags == 0);
        boolean doneApp = (appFlags == 0);
        int hyperCount = 0;
        int appCount = 0;

        for (int attempt = 0; attempt < 30 && (!doneHyper || !doneApp); attempt++) {
            long[] bases = scanBases(!doneHyper, !doneApp);
            if (!doneHyper && bases[0] != 0L) {
                int rc = GauguinNative.nativePatchWeather(bases[0], TARGET_HYPER, hyperFlags, 0, pageSize);
                if (rc >= 0) {
                    hyperCount = rc;
                    doneHyper = true;
                }
            }
            if (!doneApp && bases[1] != 0L) {
                int rc = GauguinNative.nativePatchWeather(bases[1], TARGET_APP, appFlags, CITY_LIMIT, pageSize);
                if (rc >= 0) {
                    appCount = rc;
                    doneApp = true;
                }
            }
            if (doneHyper && doneApp) {
                break;
            }
            try {
                Thread.sleep(150L);
            } catch (InterruptedException e) {
                break;
            }
        }
        Log.i(TAG, "patched hyper=" + hyperCount + " app=" + appCount);
    }

    private static long[] scanBases(boolean wantHyper, boolean wantApp) {
        long[] bases = new long[2];
        try (BufferedReader br = new BufferedReader(new FileReader("/proc/self/maps"))) {
            String line;
            while ((line = br.readLine()) != null) {
                if (wantHyper && bases[0] == 0L && line.endsWith("/libhyper_opengl.so")) {
                    bases[0] = parseZeroOffsetStart(line);
                } else if (wantApp && bases[1] == 0L && line.endsWith("/libapp.so")) {
                    bases[1] = parseZeroOffsetStart(line);
                }
                if ((!wantHyper || bases[0] != 0L) && (!wantApp || bases[1] != 0L)) {
                    break;
                }
            }
        } catch (Throwable ignored) {}
        return bases;
    }

    private static long parseZeroOffsetStart(String line) {
        int sp1 = line.indexOf(' ');
        if (sp1 <= 0) return 0L;
        int dash = line.indexOf('-');
        if (dash <= 0 || dash >= sp1) return 0L;
        int sp2 = line.indexOf(' ', sp1 + 1);
        if (sp2 <= sp1 + 1) return 0L;
        int sp3 = line.indexOf(' ', sp2 + 1);
        if (sp3 <= sp2 + 1) return 0L;
        if (line.charAt(sp1 + 1) != 'r') return 0L;
        try {
            long off = Long.parseUnsignedLong(line.substring(sp2 + 1, sp3), 16);
            if (off != 0L) return 0L;
            return Long.parseUnsignedLong(line.substring(0, dash), 16);
        } catch (Throwable ignored) {
            return 0L;
        }
    }
}
