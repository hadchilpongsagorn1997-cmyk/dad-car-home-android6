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
    public static final String KEY_ACCENT_THEME = "accent_theme";
    public static final String KEY_BG_MODE = "bg_mode";
    public static final String KEY_BG_DIM = "bg_dim";
    public static final String KEY_AUTO_NIGHT = "auto_night";
    public static final String KEY_AUTO_RETURN_BT = "auto_return_bt";
    public static final String KEY_BUILTIN_USB_PLAYER = "builtin_usb_player";
    public static final String KEY_USB_SHUFFLE = "usb_shuffle";
    public static final String KEY_USB_LAST_PATH = "usb_last_path";
    public static final String KEY_USB_LAST_POS_MS = "usb_last_pos_ms";
    public static final String KEY_USB_AUTO_RESUME = "usb_auto_resume";
    public static final String KEY_SHOW_GPS_SPEED = "show_gps_speed";
    public static final String KEY_SHOW_WEATHER = "show_weather";
    public static final String KEY_NIGHT_CLOCK_SLEEP = "night_clock_sleep";
    public static final String KEY_GPS_PERM_ASKED = "gps_perm_asked";
    public static final String KEY_WEATHER_TEMP_C = "weather_temp_c";
    public static final String KEY_WEATHER_DESC = "weather_desc";
    public static final String KEY_WEATHER_TIME = "weather_time";
    public static final String KEY_FM_PRESET_PREFIX = "fm_preset_";
    public static final String KEY_PKG_MAP = "pkg_map";
    public static final String KEY_PKG_BROWSER = "pkg_browser";
    public static final String KEY_YOUTUBE_URL = "youtube_url";
    public static final String KEY_PKG_BT = "pkg_bt";
    public static final String KEY_PKG_AUX = "pkg_aux";
    public static final String KEY_PKG_USB_MUSIC = "pkg_usb_music";
    public static final String KEY_PKG_RADIO = "pkg_radio";
    public static final String KEY_PKG_EQ = "pkg_eq";

    public static final int[] DEFAULT_FM_PRESETS_KHZ = {
            88500, 93000, 95000, 95500, 100500, 107000
    };

    // Layout / Theme modes
    public static final int GRID_MODE_HERO_4 = 0;  // Legacy: kids photo full + media bar + 4 bottom buttons
    public static final int GRID_MODE_SPORT = 1;   // Default: Sport HUD beveled cockpit + 4 right giant buttons
    public static final int GRID_MODE_CARPLAY = 2; // Clean CarPlay-style card + top bar + 5 right buttons
    public static final int GRID_MODE_4 = 4;       // Legacy: 2x2 giant buttons
    public static final int GRID_MODE_6 = 6;       // Legacy: 3x2 big buttons (adds Maps & AUX)

    // 6 selectable accent colors for Sport HUD & CarPlay themes
    public static final int[] ACCENT_COLORS = {
            0xFFA3E635, // 0: Sport Lime
            0xFF22D3EE, // 1: CarPlay Cyan
            0xFF3B82F6, // 2: Electric Blue
            0xFFF59E0B, // 3: Amber Gold
            0xFFEF4444, // 4: Racing Red
            0xFFA855F7  // 5: Neon Purple
    };
    public static final String[] ACCENT_NAMES = {
            "เขียวมะนาวสปอร์ต (Lime)",
            "ฟ้า CarPlay (Cyan)",
            "น้ำเงิน (Blue)",
            "ส้มอำพัน (Amber)",
            "แดงสปอร์ต (Red)",
            "ม่วงนีออน (Purple)"
    };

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

    public static final String[] EQ_CANDIDATES = {
            "com.syu.eq",
            "com.fyt.eq",
            "com.tw.eq",
            "com.ts.eq",
            "com.xyauto.eq"
    };

    private Prefs() {
    }

    private static SharedPreferences sp(Context ctx) {
        return ctx.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public static int getGridMode(Context ctx) {
        int mode = sp(ctx).getInt(KEY_GRID_MODE, GRID_MODE_SPORT);
        if (mode == GRID_MODE_HERO_4 || mode == GRID_MODE_SPORT || mode == GRID_MODE_CARPLAY
                || mode == GRID_MODE_4 || mode == GRID_MODE_6) {
            return mode;
        }
        return GRID_MODE_SPORT;
    }

    public static void setGridMode(Context ctx, int mode) {
        int safe = GRID_MODE_SPORT;
        if (mode == GRID_MODE_HERO_4 || mode == GRID_MODE_SPORT || mode == GRID_MODE_CARPLAY
                || mode == GRID_MODE_4 || mode == GRID_MODE_6) {
            safe = mode;
        }
        sp(ctx).edit().putInt(KEY_GRID_MODE, safe).apply();
    }

    public static int getAccentIndex(Context ctx) {
        int idx = sp(ctx).getInt(KEY_ACCENT_THEME, 0);
        if (idx < 0 || idx >= ACCENT_COLORS.length) return 0;
        return idx;
    }

    public static void setAccentIndex(Context ctx, int idx) {
        int safe = (idx >= 0 && idx < ACCENT_COLORS.length) ? idx : 0;
        sp(ctx).edit().putInt(KEY_ACCENT_THEME, safe).apply();
    }

    public static int getAccentColor(Context ctx) {
        return ACCENT_COLORS[getAccentIndex(ctx)];
    }

    public static String getAccentName(int idx) {
        int safe = (idx >= 0 && idx < ACCENT_NAMES.length) ? idx : 0;
        return ACCENT_NAMES[safe];
    }

    public static int getAccentContrastText(int accentColor) {
        int r = (accentColor >>> 16) & 0xFF;
        int g = (accentColor >>> 8) & 0xFF;
        int b = accentColor & 0xFF;
        double lum = (0.299 * r + 0.587 * g + 0.114 * b) / 255.0;
        return (lum > 0.56) ? 0xFF0A0E12 : 0xFFFFFFFF;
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

    public static int getUsbLastPosMs(Context ctx) {
        return Math.max(0, sp(ctx).getInt(KEY_USB_LAST_POS_MS, 0));
    }

    public static void setUsbLastPosMs(Context ctx, int posMs) {
        sp(ctx).edit().putInt(KEY_USB_LAST_POS_MS, Math.max(0, posMs)).apply();
    }

    public static boolean isUsbAutoResume(Context ctx) {
        return sp(ctx).getBoolean(KEY_USB_AUTO_RESUME, true);
    }

    public static void setUsbAutoResume(Context ctx, boolean enabled) {
        sp(ctx).edit().putBoolean(KEY_USB_AUTO_RESUME, enabled).apply();
    }

    public static boolean isShowGpsSpeed(Context ctx) {
        return sp(ctx).getBoolean(KEY_SHOW_GPS_SPEED, true);
    }

    public static void setShowGpsSpeed(Context ctx, boolean enabled) {
        sp(ctx).edit().putBoolean(KEY_SHOW_GPS_SPEED, enabled).apply();
    }

    public static boolean isShowWeather(Context ctx) {
        return sp(ctx).getBoolean(KEY_SHOW_WEATHER, true);
    }

    public static void setShowWeather(Context ctx, boolean enabled) {
        sp(ctx).edit().putBoolean(KEY_SHOW_WEATHER, enabled).apply();
    }

    public static boolean isNightClockSleep(Context ctx) {
        return sp(ctx).getBoolean(KEY_NIGHT_CLOCK_SLEEP, true);
    }

    public static void setNightClockSleep(Context ctx, boolean enabled) {
        sp(ctx).edit().putBoolean(KEY_NIGHT_CLOCK_SLEEP, enabled).apply();
    }

    public static boolean isGpsPermAsked(Context ctx) {
        return sp(ctx).getBoolean(KEY_GPS_PERM_ASKED, false);
    }

    public static void setGpsPermAsked(Context ctx, boolean asked) {
        sp(ctx).edit().putBoolean(KEY_GPS_PERM_ASKED, asked).apply();
    }

    public static int getWeatherTempC(Context ctx) {
        return sp(ctx).getInt(KEY_WEATHER_TEMP_C, Integer.MIN_VALUE);
    }

    public static String getWeatherDesc(Context ctx) {
        String s = sp(ctx).getString(KEY_WEATHER_DESC, "");
        return s != null ? s : "";
    }

    public static long getWeatherTime(Context ctx) {
        return sp(ctx).getLong(KEY_WEATHER_TIME, 0L);
    }

    public static void setWeatherCache(Context ctx, int tempC, String desc, long timeMs) {
        sp(ctx).edit()
                .putInt(KEY_WEATHER_TEMP_C, tempC)
                .putString(KEY_WEATHER_DESC, desc != null ? desc : "")
                .putLong(KEY_WEATHER_TIME, timeMs)
                .apply();
    }

    public static int getFmPresetKhz(Context ctx, int slot) {
        int safeSlot = (slot >= 0 && slot < DEFAULT_FM_PRESETS_KHZ.length) ? slot : 0;
        return sp(ctx).getInt(KEY_FM_PRESET_PREFIX + safeSlot, DEFAULT_FM_PRESETS_KHZ[safeSlot]);
    }

    public static void setFmPresetKhz(Context ctx, int slot, int khz) {
        if (slot < 0 || slot >= DEFAULT_FM_PRESETS_KHZ.length) return;
        if (khz < 76000 || khz > 108500) return;
        sp(ctx).edit().putInt(KEY_FM_PRESET_PREFIX + slot, khz).apply();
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
