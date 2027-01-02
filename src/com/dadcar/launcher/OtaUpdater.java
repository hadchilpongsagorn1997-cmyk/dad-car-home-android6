package com.dadcar.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.Uri;
import android.os.Build;
import android.os.StrictMode;

import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.URL;
import java.security.MessageDigest;
import java.util.Locale;

import javax.net.ssl.HttpsURLConnection;

/**
 * Safe, zero-dependency GitHub Releases OTA updater for Car Home Launcher.
 * - Strict HTTPS host allowlist on every redirect hop.
 * - Verifies byte size + SHA-256 checksum before invoking Android installer.
 * - Saves APK to getExternalCacheDir() so Android 6.0.1 PackageInstaller can read it.
 */
public final class OtaUpdater {

    public static final String OTA_URL =
            "https://github.com/hadchilpongsagorn1997-cmyk/dad-car-home-android6/releases/latest/download/ota.json";

    private static final String[] ALLOWED_HOSTS = {
            "github.com",
            "objects.githubusercontent.com",
            "release-assets.githubusercontent.com",
            "github-releases.githubusercontent.com",
            "raw.githubusercontent.com"
    };

    private static final class ManifestInfo {
        final int versionCode;
        final String versionName;
        final String apkUrl;
        final String sha256;
        final long sizeBytes;
        final String notes;

        ManifestInfo(int vc, String vn, String url, String sha, long size, String notes) {
            this.versionCode = vc;
            this.versionName = vn;
            this.apkUrl = url;
            this.sha256 = sha;
            this.sizeBytes = size;
            this.notes = notes;
        }
    }

    private OtaUpdater() {
    }

    @SuppressWarnings("deprecation")
    public static boolean isOnline(Context ctx) {
        try {
            ConnectivityManager cm = (ConnectivityManager) ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return false;
            NetworkInfo ni = cm.getActiveNetworkInfo();
            return ni != null && ni.isConnected();
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static int getLocalVersionCode(Context ctx) {
        try {
            PackageInfo pi = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0);
            return pi.versionCode;
        } catch (Throwable ignored) {
            return 0;
        }
    }

    public static String getLocalVersionName(Context ctx) {
        try {
            PackageInfo pi = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0);
            return pi.versionName != null ? pi.versionName : "1.6.0";
        } catch (Throwable ignored) {
            return "1.6.0";
        }
    }

    @SuppressWarnings("deprecation")
    public static void checkForUpdate(final Activity activity) {
        if (activity == null || activity.isFinishing()) return;
        if (!isOnline(activity)) {
            showSimpleDialog(activity, "ยังไม่ได้ต่อเน็ต",
                    "กรุณาต่อ Wi-Fi หรือแชร์เน็ตมือถือก่อนกดเช็กอัปเดตครับ");
            return;
        }

        final ProgressDialog pd = new ProgressDialog(activity);
        pd.setMessage("กำลังเช็กอัปเดตจาก GitHub...");
        pd.setCancelable(false);
        pd.show();

        new Thread(new Runnable() {
            @Override
            public void run() {
                ManifestInfo info = null;
                String err = null;
                try {
                    String jsonText = fetchTextAllowed(activity, OTA_URL);
                    JSONObject obj = new JSONObject(jsonText);
                    int vc = obj.getInt("versionCode");
                    String vn = obj.optString("versionName", "v" + vc);
                    String url = obj.getString("apkUrl");
                    String sha = obj.optString("sha256", "").trim().toLowerCase(Locale.US);
                    long size = obj.optLong("sizeBytes", 0L);
                    String notes = obj.optString("notes", "");
                    if (!isAllowedHttpsUrl(url)) {
                        throw new SecurityException("ลิงก์ไฟล์ไม่อยู่ในรายการที่อนุญาต");
                    }
                    info = new ManifestInfo(vc, vn, url, sha, size, notes);
                } catch (Throwable t) {
                    err = describeError(t);
                }

                final ManifestInfo finalInfo = info;
                final String finalErr = err;
                activity.runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        dismissQuietly(pd);
                        if (activity.isFinishing()) return;
                        if (finalErr != null || finalInfo == null) {
                            showSimpleDialog(activity, "เช็กอัปเดตไม่สำเร็จ",
                                    (finalErr != null ? finalErr : "อ่านข้อมูลอัปเดตไม่ได้")
                                            + "\n\n(ถ้าจอ Android 6.0.1 ขึ้นเตือน SSL แปลว่าใบรับรองเว็บในเครื่องเก่าไป สามารถลงผ่านแฟลชไดรฟ์แทนได้ครับ)");
                            return;
                        }
                        int localVc = getLocalVersionCode(activity);
                        String localVn = getLocalVersionName(activity);
                        if (finalInfo.versionCode <= localVc) {
                            showSimpleDialog(activity, "เป็นเวอร์ชั่นล่าสุดแล้ว",
                                    "คุณใช้อยู่คือ v" + localVn + " (รหัส " + localVc + ") ซึ่งเป็นตัวใหม่สุดแล้วครับ");
                            return;
                        }
                        showUpdateConfirmDialog(activity, finalInfo, localVn);
                    }
                });
            }
        }).start();
    }

    private static void showUpdateConfirmDialog(final Activity activity,
                                                final ManifestInfo info, String localVn) {
        StringBuilder msg = new StringBuilder();
        msg.append("พบเวอร์ชั่นใหม่: v").append(info.versionName);
        msg.append(" (ปัจจุบัน v").append(localVn).append(")\n");
        if (info.sizeBytes > 0L) {
            msg.append("ขนาดไฟล์: ").append(Math.max(1L, info.sizeBytes / 1024L)).append(" KB\n");
        }
        if (info.notes != null && !info.notes.trim().isEmpty()) {
            msg.append("\nมีอะไรใหม่:\n").append(info.notes.trim());
        }
        new AlertDialog.Builder(activity)
                .setTitle("มีอัปเดตใหม่!")
                .setMessage(msg.toString())
                .setPositiveButton("ดาวน์โหลดและติดตั้ง", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        downloadAndInstall(activity, info);
                    }
                })
                .setNegativeButton("ไว้ทีหลัง", null)
                .show();
    }

    @SuppressWarnings("deprecation")
    private static void downloadAndInstall(final Activity activity, final ManifestInfo info) {
        final File cacheDir = activity.getExternalCacheDir();
        if (cacheDir == null) {
            showSimpleDialog(activity, "ดาวน์โหลดไม่สำเร็จ", "ไม่พบพื้นที่จัดเก็บชั่วคราวในเครื่อง");
            return;
        }
        final File apkFile = new File(cacheDir, "carhome_update.apk");

        final ProgressDialog pd = new ProgressDialog(activity);
        pd.setMessage("กำลังดาวน์โหลด v" + info.versionName + "...");
        pd.setCancelable(false);
        pd.show();

        new Thread(new Runnable() {
            @Override
            public void run() {
                String err = null;
                try {
                    if (apkFile.exists()) {
                        apkFile.delete();
                    }
                    String actualSha = downloadFileAllowed(activity, info.apkUrl, apkFile);
                    long actualSize = apkFile.length();
                    if (info.sizeBytes > 0L && actualSize != info.sizeBytes) {
                        apkFile.delete();
                        throw new IllegalStateException("ขนาดไฟล์ไม่ตรงกัน (" + actualSize + " != " + info.sizeBytes + ")");
                    }
                    if (!info.sha256.isEmpty() && !info.sha256.equals(actualSha)) {
                        apkFile.delete();
                        throw new SecurityException("รหัสตรวจสอบ SHA-256 ไม่ตรงกัน");
                    }
                } catch (Throwable t) {
                    err = describeError(t);
                }

                final String finalErr = err;
                activity.runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        dismissQuietly(pd);
                        if (activity.isFinishing()) return;
                        if (finalErr != null) {
                            showSimpleDialog(activity, "ดาวน์โหลดไม่สำเร็จ", finalErr);
                            return;
                        }
                        launchApkInstaller(activity, apkFile);
                    }
                });
            }
        }).start();
    }

    private static void launchApkInstaller(Activity activity, File apkFile) {
        StrictMode.VmPolicy prevPolicy = null;
        try {
            if (Build.VERSION.SDK_INT >= 24) {
                prevPolicy = StrictMode.getVmPolicy();
                StrictMode.setVmPolicy(new StrictMode.VmPolicy.Builder().build());
            }
            Intent install = new Intent(Intent.ACTION_VIEW);
            install.setDataAndType(Uri.fromFile(apkFile), "application/vnd.android.package-archive");
            install.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_GRANT_READ_URI_PERMISSION);
            activity.startActivity(install);
        } catch (Throwable t) {
            showSimpleDialog(activity, "เปิดหน้าติดตั้งไม่ได้", describeError(t));
        } finally {
            if (Build.VERSION.SDK_INT >= 24 && prevPolicy != null) {
                try {
                    StrictMode.setVmPolicy(prevPolicy);
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private static boolean isAllowedHttpsUrl(String urlStr) {
        try {
            URL u = new URL(urlStr);
            if (!"https".equalsIgnoreCase(u.getProtocol())) return false;
            String host = u.getHost();
            if (host == null) return false;
            String low = host.toLowerCase(Locale.US);
            for (int i = 0; i < ALLOWED_HOSTS.length; i++) {
                if (ALLOWED_HOSTS[i].equals(low)) return true;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private static HttpsURLConnection openAllowedConnection(Context ctx, String urlStr) throws Exception {
        String cur = urlStr;
        for (int hop = 0; hop <= 5; hop++) {
            if (!isAllowedHttpsUrl(cur)) {
                throw new SecurityException("Redirect ถูกบล็อกเพื่อความปลอดภัย");
            }
            HttpsURLConnection conn = (HttpsURLConnection) new URL(cur).openConnection();
            TlsHelper.apply(ctx, conn);
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(12000);
            conn.setReadTimeout(15000);
            conn.setRequestMethod("GET");
            conn.setRequestProperty("User-Agent", "CarHomeLauncher/1.7.0");
            int code = conn.getResponseCode();
            if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                String loc = conn.getHeaderField("Location");
                conn.disconnect();
                if (loc == null || loc.isEmpty()) {
                    throw new IllegalStateException("ลิงก์เปลี่ยนเส้นทางไม่สมบูรณ์");
                }
                cur = new URL(new URL(cur), loc).toString();
                continue;
            }
            if (code != 200) {
                conn.disconnect();
                throw new IllegalStateException("เซิร์ฟเวอร์ตอบกลับ HTTP " + code);
            }
            return conn;
        }
        throw new IllegalStateException("เปลี่ยนเส้นทางเกินจำนวนครั้งที่กำหนด");
    }

    private static String fetchTextAllowed(Context ctx, String urlStr) throws Exception {
        HttpsURLConnection conn = null;
        InputStream is = null;
        try {
            conn = openAllowedConnection(ctx, urlStr);
            is = new BufferedInputStream(conn.getInputStream());
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            int total = 0;
            while ((n = is.read(buf)) != -1) {
                total += n;
                if (total > 262144) {
                    throw new IllegalStateException("ไฟล์ข้อมูลอัปเดตใหญ่ผิดปกติ");
                }
                bos.write(buf, 0, n);
            }
            return new String(bos.toByteArray(), "UTF-8");
        } finally {
            try { if (is != null) is.close(); } catch (Throwable ignored) {}
            if (conn != null) conn.disconnect();
        }
    }

    private static String downloadFileAllowed(Context ctx, String urlStr, File outFile) throws Exception {
        HttpsURLConnection conn = null;
        InputStream is = null;
        FileOutputStream fos = null;
        try {
            conn = openAllowedConnection(ctx, urlStr);
            is = new BufferedInputStream(conn.getInputStream());
            fos = new FileOutputStream(outFile);
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) != -1) {
                fos.write(buf, 0, n);
                md.update(buf, 0, n);
            }
            fos.flush();
            byte[] digest = md.digest();
            StringBuilder hex = new StringBuilder(digest.length * 2);
            for (int i = 0; i < digest.length; i++) {
                String h = Integer.toHexString(digest[i] & 0xFF);
                if (h.length() == 1) hex.append('0');
                hex.append(h);
            }
            return hex.toString();
        } finally {
            try { if (is != null) is.close(); } catch (Throwable ignored) {}
            try { if (fos != null) fos.close(); } catch (Throwable ignored) {}
            if (conn != null) conn.disconnect();
        }
    }

    private static String describeError(Throwable t) {
        if (t == null) return "เกิดข้อผิดพลาดไม่ทราบสาเหตุ";
        String msg = t.getMessage();
        String cls = t.getClass().getSimpleName();
        if (cls.contains("SSL") || cls.contains("Cert")) {
            return "เชื่อมต่อ SSL ไม่สำเร็จ (" + cls + ")";
        }
        return (msg != null && !msg.isEmpty()) ? msg : cls;
    }

    @SuppressWarnings("deprecation")
    private static void dismissQuietly(ProgressDialog pd) {
        try {
            if (pd != null && pd.isShowing()) {
                pd.dismiss();
            }
        } catch (Throwable ignored) {
        }
    }

    private static void showSimpleDialog(Activity activity, String title, String msg) {
        try {
            new AlertDialog.Builder(activity)
                    .setTitle(title)
                    .setMessage(msg)
                    .setPositiveButton("ตกลง", null)
                    .show();
        } catch (Throwable ignored) {
        }
    }
}
