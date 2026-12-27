package com.dadcar.launcher;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.File;

/**
 * Simple persistent preferences for Car Home Launcher (v1.2).
 * Compatible with Android 6.0.1 (API 23+).
 */
public final class Prefs {

    private static final String PREF_NAME = "car_home_prefs";

    public static final String KEY_GRID_MODE = "grid_mode";
    public static final String KEY_BG_MODE = "bg_mode";
    public static final String KEY_BG_DIM = "bg_dim";
    public static final String KEY_AUTO_NIGHT = "auto_night";
    public static final String KEY_AUTO_RETURN_BT = "auto_return_bt";
    public static final String KEY_BUILTIN_USB_PLAYER = "builtin_usb_player";
    public static final String KEY_USB_SHUFFLE = "usb_shuffle";
    public static final String KEY_USB_LAST_PATH = "usb_last_path";
    public static final String KEY_PKG_MAP = "pkg_map";
    public static final String KEY_PKG_BROWSER = "pkg_browser";
    public static final String KEY_YOUTUBE_URL = "youtube_url";
    public static final String KEY_PKG_BT = "pkg_bt";
    public static final String KEY_PKG_AUX = "pkg_aux";
    public static final String KEY_PKG_USB_MUSIC = "pkg_usb_music";
    public static final String KEY_PKG_RADIO = "pkg_radio";

    // Layout modes
    public static final int GRID_MODE_HERO_4 = 0; // Default: kids photo + media bar + 4 bottom buttons
    public static final int GRID_MODE_4 = 4;      // 2x2 giant buttons (YouTube, Radio, BT Music, USB Music)
    public static final int GRID_MODE_6 = 6;      // 3x2 big buttons (adds Maps & AUX)

    // Background modes
    public static final int BG_MODE_KIDS = 0;   // Default: embedded res/drawable-nodpi/bg_kids.jpg
    public static final int BG_MODE_CUSTOM = 1; // User-picked wallpaper saved in filesDir/custom_bg.jpg
    public static final int BG_MODE_BLACK = 2;  // Pure pitch black #000000

    // Background dim levels (for night driving)
    public static final int BG_DIM_LIGHT = 0;  // Bright & clear
    public static final int BG_DIM_MEDIUM = 1; // Slightly dimmed
    public static final int BG_DIM_DARK = 2;   // Dark (night driving)

    public static final String DEFAULT_YOUTUBE_URL = "https://m.youtube.com";

    // Standalone lightweight YouTube apps (checked FIRST before browsers!)
    public static final String[] YOUTUBE_APP_CANDIDATES = {
            "org.schabi.newpipe",
            "org.schabi.newpipe.debug",
            "com.teamsmart.videomanager.tv"
    };

    // Browser fallback candidates
    public static final String[] BROWSER_CANDIDATES = {
            "mark.via.gp",
            "mark.via",
            "org.mozilla.firefox",
            "org.mozilla.fennec_fdroid",
            "com.android.chrome",
            "com.opera.mini.native",
            "com.android.browser"
    };

    public static final String[] MAP_CANDIDATES = {
            "app.organicmaps",
            "com.google.android.apps.maps",
            "com.waze",
            "com.sygic.aura",
            "com.here.app.maps",
            "com.navitel",
            "com.nng.igoprimoisr.javaclient",
            "net.osmand"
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
        int mode = sp(ctx).getInt(KEY_GRID_MODE, GRID_MODE_HERO_4);
        if (mode == GRID_MODE_4 || mode == GRID_MODE_6) {
            return mode;
        }
        return GRID_MODE_HERO_4;
    }

    public static void setGridMode(Context ctx, int mode) {
        int safe = GRID_MODE_HERO_4;
        if (mode == GRID_MODE_4 || mode == GRID_MODE_6) {
            safe = mode;
        }
        sp(ctx).edit().putInt(KEY_GRID_MODE, safe).apply();
    }

    public static int getBgMode(Context ctx) {
        int mode = sp(ctx).getInt(KEY_BG_MODE, BG_MODE_KIDS);
        if (mode == BG_MODE_CUSTOM || mode == BG_MODE_BLACK) {
            return mode;
        }
        return BG_MODE_KIDS;
    }

    public static void setBgMode(Context ctx, int mode) {
        int safe = BG_MODE_KIDS;
        if (mode == BG_MODE_CUSTOM || mode == BG_MODE_BLACK) {
            safe = mode;
        }
        sp(ctx).edit().putInt(KEY_BG_MODE, safe).apply();
    }

    public static int getBgDim(Context ctx) {
        int dim = sp(ctx).getInt(KEY_BG_DIM, BG_DIM_LIGHT);
        if (dim == BG_DIM_MEDIUM || dim == BG_DIM_DARK) {
            return dim;
        }
        return BG_DIM_LIGHT;
    }

    public static void setBgDim(Context ctx, int dim) {
        int safe = BG_DIM_LIGHT;
        if (dim == BG_DIM_MEDIUM || dim == BG_DIM_DARK) {
            safe = dim;
        }
        sp(ctx).edit().putInt(KEY_BG_DIM, safe).apply();
    }

    public static boolean isAutoReturnBt(Context ctx) {
        return sp(ctx).getBoolean(KEY_AUTO_RETURN_BT, true);
    }

    public static boolean isAutoNight(Context ctx) {
        return sp(ctx).getBoolean(KEY_AUTO_NIGHT, true);
    }

    public static void setAutoNight(Context ctx, boolean enabled) {
        sp(ctx).edit().putBoolean(KEY_AUTO_NIGHT, enabled).apply();
    }

    public static void setAutoReturnBt(Context ctx, boolean enabled) {
        sp(ctx).edit().putBoolean(KEY_AUTO_RETURN_BT, enabled).apply();
    }

    public static boolean isBuiltinUsbPlayer(Context ctx) {
        return sp(ctx).getBoolean(KEY_BUILTIN_USB_PLAYER, true);
    }

    public static void setBuiltinUsbPlayer(Context ctx, boolean enabled) {
        sp(ctx).edit().putBoolean(KEY_BUILTIN_USB_PLAYER, enabled).apply();
    }

    public static boolean isUsbShuffle(Context ctx) {
        return sp(ctx).getBoolean(KEY_USB_SHUFFLE, false);
    }

    public static void setUsbShuffle(Context ctx, boolean enabled) {
        sp(ctx).edit().putBoolean(KEY_USB_SHUFFLE, enabled).apply();
    }

    public static String getUsbLastPath(Context ctx) {
        String p = sp(ctx).getString(KEY_USB_LAST_PATH, "");
        return p != null ? p : "";
    }

    public static void setUsbLastPath(Context ctx, String path) {
        sp(ctx).edit().putString(KEY_USB_LAST_PATH, path != null ? path : "").apply();
    }

    public static File getCustomBgFile(Context ctx) {
        return new File(ctx.getApplicationContext().getFilesDir(), "custom_bg.jpg");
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

    public static boolean isKnownBrowserPackage(String pkg) {
        if (pkg == null || pkg.isEmpty()) return false;
        String low = pkg.toLowerCase();
        for (int i = 0; i < BROWSER_CANDIDATES.length; i++) {
            if (BROWSER_CANDIDATES[i].equalsIgnoreCase(pkg)) {
                return true;
            }
        }
        return low.contains("browser") || low.contains("chrome") || low.contains("firefox");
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
