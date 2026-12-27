package com.dadcar.launcher;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.media.AudioManager;
import android.net.Uri;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.KeyEvent;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Queries installed launcher apps and dispatches safe intents & media keys on Android 6.0.1 (API 23+).
 * Zero Bluetooth profile/RFCOMM/GATT/AudioEffect calls so stock BT/MCU is untouched.
 */
public final class AppLoader {

    public static final class AppItem {
        public final String packageName;
        public final String label;
        public final Drawable icon;

        public AppItem(String packageName, String label, Drawable icon) {
            this.packageName = packageName;
            this.label = label;
            this.icon = icon;
        }
    }

    private AppLoader() {
    }

    public static boolean isPackageInstalled(Context ctx, String pkg) {
        if (pkg == null || pkg.isEmpty()) return false;
        try {
            ctx.getPackageManager().getPackageInfo(pkg, 0);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static String getAppLabel(Context ctx, String pkg) {
        if (pkg == null || pkg.isEmpty()) return "";
        try {
            PackageManager pm = ctx.getPackageManager();
            CharSequence cs = pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0));
            return cs != null ? cs.toString().trim() : pkg;
        } catch (Throwable ignored) {
            return pkg;
        }
    }

    public static List<AppItem> loadInstalledApps(Context ctx, boolean includeIcons) {
        List<AppItem> result = new ArrayList<AppItem>();
        Set<String> seen = new HashSet<String>();
        String selfPkg = ctx.getPackageName();
        PackageManager pm = ctx.getPackageManager();

        try {
            Intent mainIntent = new Intent(Intent.ACTION_MAIN, null);
            mainIntent.addCategory(Intent.CATEGORY_LAUNCHER);
            List<ResolveInfo> list = pm.queryIntentActivities(mainIntent, PackageManager.MATCH_ALL);
            if (list != null) {
                for (int i = 0; i < list.size(); i++) {
                    ResolveInfo ri = list.get(i);
                    if (ri == null || ri.activityInfo == null) continue;
                    String pkg = ri.activityInfo.packageName;
                    if (pkg == null || pkg.equals(selfPkg) || seen.contains(pkg)) continue;
                    seen.add(pkg);

                    CharSequence lblCs = null;
                    try {
                        lblCs = ri.loadLabel(pm);
                    } catch (Throwable ignored) {
                    }
                    String lbl = (lblCs != null) ? lblCs.toString().trim() : pkg;
                    if (lbl.isEmpty()) lbl = pkg;

                    Drawable icon = null;
                    if (includeIcons) {
                        try {
                            icon = ri.loadIcon(pm);
                        } catch (Throwable ignored) {
                        }
                    }
                    result.add(new AppItem(pkg, lbl, icon));
                }
            }
        } catch (Throwable ignored) {
        }

        Collections.sort(result, new Comparator<AppItem>() {
            @Override
            public int compare(AppItem a, AppItem b) {
                return a.label.compareToIgnoreCase(b.label);
            }
        });
        return result;
    }

    public static boolean launchPackage(Context ctx, String pkg) {
        if (pkg == null || pkg.isEmpty()) return false;
        try {
            PackageManager pm = ctx.getPackageManager();
            Intent intent = pm.getLaunchIntentForPackage(pkg);
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                ctx.startActivity(intent);
                return true;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    public static void launchMap(Context ctx) {
        String pkg = Prefs.getEffectivePackage(ctx, Prefs.KEY_PKG_MAP, Prefs.MAP_CANDIDATES);
        if (!pkg.isEmpty() && launchPackage(ctx, pkg)) {
            return;
        }
        try {
            Intent geo = new Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q="));
            geo.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(geo);
            return;
        } catch (Throwable ignored) {
        }
        toast(ctx, "ไม่พบแอปแผนที่ กดค้างปุ่มพักจอเพื่อผูกแอป");
    }

    /**
     * Opens NewPipe (or user-bound standalone YouTube app) directly;
     * falls back to lightweight browser with YouTube URL only when no app is available.
     */
    public static void launchYoutube(Context ctx) {
        String url = Prefs.getYoutubeUrl(ctx);
        String bound = Prefs.getBoundPackage(ctx, Prefs.KEY_PKG_BROWSER);

        if (!bound.isEmpty() && isPackageInstalled(ctx, bound)) {
            if (Prefs.isKnownBrowserPackage(bound)) {
                if (tryViewUrl(ctx, url, bound)) {
                    return;
                }
            } else {
                // Standalone app like NewPipe — open directly!
                if (launchPackage(ctx, bound)) {
                    return;
                }
            }
        }

        // Auto-detect NewPipe or similar standalone lightweight YouTube app first
        for (int i = 0; i < Prefs.YOUTUBE_APP_CANDIDATES.length; i++) {
            String app = Prefs.YOUTUBE_APP_CANDIDATES[i];
            if (isPackageInstalled(ctx, app) && launchPackage(ctx, app)) {
                return;
            }
        }

        // Fallback to lightweight browsers with m.youtube.com
        for (int i = 0; i < Prefs.BROWSER_CANDIDATES.length; i++) {
            String cand = Prefs.BROWSER_CANDIDATES[i];
            if (isPackageInstalled(ctx, cand) && tryViewUrl(ctx, url, cand)) {
                return;
            }
        }

        if (tryViewUrl(ctx, url, null)) {
            return;
        }
        toast(ctx, "ไม่พบ NewPipe หรือเบราว์เซอร์สำหรับเปิด YouTube");
    }

    private static boolean tryViewUrl(Context ctx, String url, String pkg) {
        try {
            Intent view = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            view.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (pkg != null && !pkg.isEmpty()) {
                view.setPackage(pkg);
            }
            ctx.startActivity(view);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Launches the stock Bluetooth app straight into its Bluetooth Music (A2DP / Note icon) screen
     * on FYT/SYU units when possible, so audio starts immediately without extra taps.
     */
    public static boolean launchBluetoothMusic(Context ctx) {
        String bound = Prefs.getBoundPackage(ctx, Prefs.KEY_PKG_BT);
        if ("SYSTEM_BT_SETTINGS".equals(bound)) {
            openBluetoothSettings(ctx);
            return false;
        }

        String btPkg = Prefs.getEffectivePackage(ctx, Prefs.KEY_PKG_BT, Prefs.BT_CANDIDATES);
        if (btPkg.isEmpty()) {
            openBluetoothSettings(ctx);
            return false;
        }

        // 1. Try FYT/SYU explicit secondary BTAV music category
        try {
            Intent btav = new Intent(Intent.ACTION_MAIN);
            btav.addCategory("com.syu.intent.category.BTAV");
            btav.setPackage(btPkg);
            btav.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (btav.resolveActivity(ctx.getPackageManager()) != null) {
                ctx.startActivity(btav);
                return true;
            }
        } catch (Throwable ignored) {
        }

        // 2. Scan activities inside btPkg for BtAv / AvStart / BtMusic (exported only)
        try {
            PackageInfo pi = ctx.getPackageManager().getPackageInfo(btPkg, PackageManager.GET_ACTIVITIES);
            if (pi != null && pi.activities != null) {
                for (int i = 0; i < pi.activities.length; i++) {
                    ActivityInfo ai = pi.activities[i];
                    if (ai == null || !ai.exported || ai.name == null) continue;
                    String low = ai.name.toLowerCase(Locale.US);
                    if (low.contains("btav") || low.contains("avstart") || low.contains("btmusic")
                            || low.contains("musicactivity")) {
                        Intent act = new Intent();
                        act.setComponent(new ComponentName(btPkg, ai.name));
                        act.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        ctx.startActivity(act);
                        return true;
                    }
                }
            }
        } catch (Throwable ignored) {
        }

        // 3. Fallback: open main Bluetooth app screen
        return launchPackage(ctx, btPkg);
    }

    /**
     * Opens stock Bluetooth phone/pairing screen without auto-returning.
     */
    public static void launchBluetoothPairing(Context ctx) {
        String bound = Prefs.getBoundPackage(ctx, Prefs.KEY_PKG_BT);
        if ("SYSTEM_BT_SETTINGS".equals(bound)) {
            openBluetoothSettings(ctx);
            return;
        }
        String pkg = Prefs.getEffectivePackage(ctx, Prefs.KEY_PKG_BT, Prefs.BT_CANDIDATES);
        if (!pkg.isEmpty() && launchPackage(ctx, pkg)) {
            toast(ctx, "เปิดหน้าจับคู่ Bluetooth");
            return;
        }
        openBluetoothSettings(ctx);
    }

    public static void openBluetoothSettings(Context ctx) {
        try {
            Intent i = new Intent(Settings.ACTION_BLUETOOTH_SETTINGS);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
            return;
        } catch (Throwable ignored) {
        }
        toast(ctx, "เปิดหน้า Bluetooth ไม่ได้ กรุณาผูกแอปในตั้งค่า");
    }

    public static boolean launchBoundOrCandidate(Context ctx, String prefKey, String[] candidates, String missingMsg) {
        String pkg = Prefs.getEffectivePackage(ctx, prefKey, candidates);
        if (!pkg.isEmpty() && launchPackage(ctx, pkg)) {
            return true;
        }
        toast(ctx, missingMsg);
        return false;
    }

    public static boolean launchEq(Context ctx) {
        return launchBoundOrCandidate(ctx, Prefs.KEY_PKG_EQ, Prefs.EQ_CANDIDATES,
                "ไม่พบแอปปรับเสียง EQ ในเครื่อง ลองผูกในหน้าตั้งค่า");
    }

    /**
     * Sends Previous / Play-Pause / Next commands across both standard Android media players
     * (USB music, NewPipe, etc.) and FYT/SYU Bluetooth Music.
     */
    public static void sendMediaControl(Context ctx, int keyCode, String activeSource) {
        AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
        long now = SystemClock.uptimeMillis();

        // 1. FYT/SYU BT Music broadcasts when BT is the active source
        if ("bt".equals(activeSource)) {
            try {
                String act = "com.syu.bt.music.pp";
                if (keyCode == KeyEvent.KEYCODE_MEDIA_PREVIOUS) act = "com.syu.bt.music.prev";
                else if (keyCode == KeyEvent.KEYCODE_MEDIA_NEXT) act = "com.syu.bt.music.next";
                ctx.sendBroadcast(new Intent(act));
            } catch (Throwable ignored) {
            }
        }

        // 2. Standard AudioManager media key dispatch
        if (am != null) {
            try {
                am.dispatchMediaKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0));
                am.dispatchMediaKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0));
            } catch (Throwable ignored) {
            }
        }

        // 3. Explicit ACTION_MEDIA_BUTTON targeted to active music/BT package
        String targetPkg = "";
        if ("bt".equals(activeSource)) {
            targetPkg = Prefs.getEffectivePackage(ctx, Prefs.KEY_PKG_BT, Prefs.BT_CANDIDATES);
        } else if ("usb".equals(activeSource)) {
            targetPkg = Prefs.getEffectivePackage(ctx, Prefs.KEY_PKG_USB_MUSIC, Prefs.MUSIC_CANDIDATES);
        }
        sendMediaButtonBroadcast(ctx, keyCode, targetPkg, now);
    }

    private static void sendMediaButtonBroadcast(Context ctx, int keyCode, String pkg, long now) {
        try {
            Intent down = new Intent(Intent.ACTION_MEDIA_BUTTON);
            if (pkg != null && !pkg.isEmpty()) down.setPackage(pkg);
            down.putExtra(Intent.EXTRA_KEY_EVENT, new KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0));
            ctx.sendBroadcast(down);

            Intent up = new Intent(Intent.ACTION_MEDIA_BUTTON);
            if (pkg != null && !pkg.isEmpty()) up.setPackage(pkg);
            up.putExtra(Intent.EXTRA_KEY_EVENT, new KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0));
            ctx.sendBroadcast(up);
        } catch (Throwable ignored) {
        }
    }

    public static void openWifiSettings(Context ctx) {
        try {
            Intent i = new Intent(Settings.ACTION_WIFI_SETTINGS);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
        } catch (Throwable ignored) {
            toast(ctx, "เปิดหน้าตั้งค่า Wi-Fi ไม่ได้");
        }
    }

    public static void openHomeSettings(Context ctx) {
        try {
            Intent i = new Intent(Settings.ACTION_HOME_SETTINGS);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
            return;
        } catch (Throwable ignored) {
        }
        openSystemSettings(ctx);
    }

    public static void openSystemSettings(Context ctx) {
        try {
            Intent i = new Intent(Settings.ACTION_SETTINGS);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
        } catch (Throwable ignored) {
            toast(ctx, "เปิดหน้าตั้งค่าระบบไม่ได้");
        }
    }

    public static void toast(Context ctx, String msg) {
        try {
            Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show();
        } catch (Throwable ignored) {
        }
    }
}
