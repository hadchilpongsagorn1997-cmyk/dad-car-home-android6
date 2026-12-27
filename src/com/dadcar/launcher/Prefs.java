package com.dadcar.launcher;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Simple persistent preferences for Car Home Launcher.
 * Compatible with Android 6.0.1 (API 23+).
 */
public final class Prefs {

    private static final String PREF_NAME = "car_home_prefs";

    public static final String KEY_GRID_MODE = "grid_mode";
    public static final String KEY_PKG_MAP = "pkg_map";
    public static final String KEY_PKG_BROWSER = "pkg_browser";
    public static final String KEY_YOUTUBE_URL = "youtube_url";
    public static final String KEY_PKG_BT = "pkg_bt";
    public static final String KEY_PKG_AUX = "pkg_aux";
    public static final String KEY_PKG_USB_MUSIC = "pkg_usb_music";
    public static final String KEY_PKG_RADIO = "pkg_radio";

    public static final int GRID_MODE_4 = 4;
    public static final int GRID_MODE_6 = 6;
    public static final String DEFAULT_YOUTUBE_URL = "https://m.youtube.com";

    // Auto-detection candidate lists (in priority order) for FYT Sofia 3GR & common Android units
    public static final String[] MAP_CANDIDATES = {
            "com.google.android.apps.maps",
            "com.waze",
            "com.sygic.aura",
            "com.here.app.maps",
            "com.navitel",
            "com.nng.igoprimoisr.javaclient",
            "net.osmand"
    };

    public static final String[] BROWSER_CANDIDATES = {
            "mark.via.gp",
            "mark.via",
            "org.mozilla.firefox",
            "org.mozilla.fennec_fdroid",
            "com.android.chrome",
            "com.opera.mini.native",
            "com.android.browser"
    };

    public static final String[] BT_CANDIDATES = {
            "com.syu.bt",
            "com.fyt.bt",
            "com.syu.bt.phone",
            "com.tw.bt",
            "com.ts.bt",
            "com.xyauto.bt",
            "com.microntek.bluetooth",
            "com.autochips.bluetooth"
    };

    public static final String[] AUX_CANDIDATES = {
            "com.syu.av",
            "com.syu.avin",
            "com.fyt.av",
            "com.syu.music",
            "com.tw.avin",
            "com.ts.avin",
            "com.xyauto.avin",
            "com.microntek.avin"
    };

    public static final String[] AUX_ONLY_CANDIDATES = {
            "com.syu.av",
            "com.syu.avin",
            "com.fyt.av",
            "com.tw.avin",
            "com.ts.avin",
            "com.xyauto.avin",
            "com.microntek.avin"
    };

    public static final String[] MUSIC_CANDIDATES = {
            "com.syu.music",
            "com.fyt.music",
            "com.tw.music",
            "com.ts.music",
            "com.xyauto.music",
            "com.microntek.music",
            "com.android.music"
    };

    public static final String[] RADIO_CANDIDATES = {
            "com.syu.radio",
            "com.fyt.radio",
            "com.tw.radio",
            "com.ts.radio",
            "com.xyauto.radio",
            "com.microntek.radio"
    };

    private Prefs() {
    }

    private static SharedPreferences sp(Context ctx) {
        return ctx.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public static int getGridMode(Context ctx) {
        int mode = sp(ctx).getInt(KEY_GRID_MODE, GRID_MODE_4);
        return (mode == GRID_MODE_6) ? GRID_MODE_6 : GRID_MODE_4;
    }

    public static void setGridMode(Context ctx, int mode) {
        int safe = (mode == GRID_MODE_6) ? GRID_MODE_6 : GRID_MODE_4;
        sp(ctx).edit().putInt(KEY_GRID_MODE, safe).apply();
    }

    public static String getBoundPackage(Context ctx, String key) {
        String val = sp(ctx).getString(key, "");
        return val != null ? val.trim() : "";
    }

    public static void setBoundPackage(Context ctx, String key, String pkg) {
        String safe = pkg != null ? pkg.trim() : "";
        sp(ctx).edit().putString(key, safe).apply();
    }

    public static String getYoutubeUrl(Context ctx) {
        String url = sp(ctx).getString(KEY_YOUTUBE_URL, DEFAULT_YOUTUBE_URL);
        if (url == null) return DEFAULT_YOUTUBE_URL;
        url = url.trim();
        return url.isEmpty() ? DEFAULT_YOUTUBE_URL : url;
    }

    public static void setYoutubeUrl(Context ctx, String url) {
        String safe = (url == null) ? "" : url.trim();
        if (safe.isEmpty()) {
            safe = DEFAULT_YOUTUBE_URL;
        } else if (!safe.startsWith("http://") && !safe.startsWith("https://")) {
            safe = "https://" + safe;
        }
        sp(ctx).edit().putString(KEY_YOUTUBE_URL, safe).apply();
    }

    public static String getEffectivePackage(Context ctx, String key, String[] candidates) {
        String bound = getBoundPackage(ctx, key);
        if (!bound.isEmpty() && AppLoader.isPackageInstalled(ctx, bound)) {
            return bound;
        }
        if (candidates != null) {
            for (int i = 0; i < candidates.length; i++) {
                String c = candidates[i];
                if (AppLoader.isPackageInstalled(ctx, c)) {
                    return c;
                }
            }
        }
        return "";
    }
}
