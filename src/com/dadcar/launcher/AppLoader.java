package com.dadcar.launcher;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.provider.Settings;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Queries installed launcher apps and launches them safely on Android 6.0.1 (API 23+).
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

    public static void launchYoutubeWeb(Context ctx) {
        String url = Prefs.getYoutubeUrl(ctx);
        String boundBrowser = Prefs.getBoundPackage(ctx, Prefs.KEY_PKG_BROWSER);

        // If user explicitly bound a standalone app (e.g. NewPipe) or browser, try VIEW URL with it first
        if (!boundBrowser.isEmpty() && isPackageInstalled(ctx, boundBrowser)) {
            if (tryViewUrl(ctx, url, boundBrowser)) {
                return;
            }
            if (launchPackage(ctx, boundBrowser)) {
                return;
            }
        }

        // Try auto-detected lightweight browsers first
        for (int i = 0; i < Prefs.BROWSER_CANDIDATES.length; i++) {
            String cand = Prefs.BROWSER_CANDIDATES[i];
            if (isPackageInstalled(ctx, cand) && tryViewUrl(ctx, url, cand)) {
                return;
            }
        }

        // Fallback to system default handler for https URL
        if (tryViewUrl(ctx, url, null)) {
            return;
        }

        toast(ctx, "ไม่พบเบราว์เซอร์สำหรับเปิด YouTube");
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

    public static void launchBluetooth(Context ctx) {
        String bound = Prefs.getBoundPackage(ctx, Prefs.KEY_PKG_BT);
        if ("SYSTEM_BT_SETTINGS".equals(bound)) {
            openBluetoothSettings(ctx);
            return;
        }
        String pkg = Prefs.getEffectivePackage(ctx, Prefs.KEY_PKG_BT, Prefs.BT_CANDIDATES);
        if (!pkg.isEmpty() && launchPackage(ctx, pkg)) {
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
