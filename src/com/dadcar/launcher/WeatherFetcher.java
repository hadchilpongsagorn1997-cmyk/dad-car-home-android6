package com.dadcar.launcher;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.URL;
import java.util.Locale;

import javax.net.ssl.HttpsURLConnection;

/**
 * Tiny Open-Meteo temperature fetcher (zero API key, zero extra deps).
 * Runs ONLY when Wi-Fi is connected and at most once per 30 minutes.
 */
public final class WeatherFetcher {

    public interface Listener {
        void onWeatherUpdated(int tempC, String desc);
    }

    private static final long MIN_INTERVAL_MS = 30L * 60L * 1000L;
    private static volatile boolean inFlight = false;
    private static final Handler UI = new Handler(Looper.getMainLooper());

    private WeatherFetcher() {
    }

    public static void fetchIfNeeded(Context ctx, boolean wifiConnected,
                                     double lat, double lon, final Listener listener) {
        final Context appCtx = ctx.getApplicationContext();
        if (!Prefs.isShowWeather(appCtx) || !wifiConnected || inFlight) return;
        long last = Prefs.getWeatherTime(appCtx);
        if (last > 0L && (System.currentTimeMillis() - last) < MIN_INTERVAL_MS) return;

        final double useLat = (!Double.isNaN(lat) && !Double.isNaN(lon)) ? lat : 13.7563;
        final double useLon = (!Double.isNaN(lat) && !Double.isNaN(lon)) ? lon : 100.5018;

        inFlight = true;
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                HttpsURLConnection conn = null;
                BufferedReader br = null;
                try {
                    String urlStr = String.format(Locale.US,
                            "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f&current_weather=true",
                            useLat, useLon);
                    conn = (HttpsURLConnection) new URL(urlStr).openConnection();
                    TlsHelper.apply(appCtx, conn);
                    conn.setConnectTimeout(10000);
                    conn.setReadTimeout(10000);
                    conn.setRequestMethod("GET");
                    conn.setRequestProperty("User-Agent", "CarHomeLauncher/1.6.1");
                    int code = conn.getResponseCode();
                    if (code != 200) return;

                    br = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
                    StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = br.readLine()) != null) {
                        sb.append(line);
                    }
                    JSONObject root = new JSONObject(sb.toString());
                    JSONObject cur = root.optJSONObject("current_weather");
                    if (cur == null) return;
                    final int tempC = (int) Math.round(cur.getDouble("temperature"));
                    final String desc = mapWeatherCode(cur.optInt("weathercode", 0));
                    Prefs.setWeatherCache(appCtx, tempC, desc, System.currentTimeMillis());

                    if (listener != null) {
                        UI.post(new Runnable() {
                            @Override
                            public void run() {
                                listener.onWeatherUpdated(tempC, desc);
                            }
                        });
                    }
                } catch (Throwable ignored) {
                } finally {
                    inFlight = false;
                    try { if (br != null) br.close(); } catch (Throwable ignored) {}
                    if (conn != null) conn.disconnect();
                }
            }
        });
        t.setDaemon(true);
        t.start();
    }

    private static String mapWeatherCode(int code) {
        if (code == 0) return "ฟ้าโปร่ง";
        if (code <= 3) return "มีเมฆ";
        if (code <= 48) return "มีหมอก";
        if (code <= 67) return "ฝนตก";
        if (code <= 77) return "อากาศเย็น";
        if (code <= 82) return "ฝนซู่";
        return "พายุฝน";
    }
}
