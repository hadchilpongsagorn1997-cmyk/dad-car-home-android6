package com.dadcar.launcher;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

/**
 * Lightweight GPS speed monitor using Android framework LocationManager.GPS_PROVIDER only.
 * Starts in onResume() and stops in onPause() so zero background battery/CPU drain.
 */
public final class GpsSpeedMonitor implements LocationListener {

    public interface Listener {
        void onSpeedChanged(int speedKmh);
    }

    private final Context appCtx;
    private final Listener listener;
    private final LocationManager lm;
    private final Handler ui = new Handler(Looper.getMainLooper());

    private boolean active = false;
    private int speedKmh = -1;
    private double lastLat = Double.NaN;
    private double lastLon = Double.NaN;
    private long lastFixMs = 0L;

    private final Runnable staleCheck = new Runnable() {
        @Override
        public void run() {
            if (!active) return;
            if (lastFixMs > 0L && (System.currentTimeMillis() - lastFixMs) > 8000L && speedKmh >= 0) {
                speedKmh = -1;
                notifyListener();
            }
            ui.postDelayed(this, 3000L);
        }
    };

    public GpsSpeedMonitor(Context ctx, Listener listener) {
        this.appCtx = ctx.getApplicationContext();
        this.listener = listener;
        this.lm = (LocationManager) this.appCtx.getSystemService(Context.LOCATION_SERVICE);
    }

    public int getSpeedKmh() {
        return speedKmh;
    }

    public double getLastLat() {
        return lastLat;
    }

    public double getLastLon() {
        return lastLon;
    }

    public boolean hasValidCoords() {
        return !Double.isNaN(lastLat) && !Double.isNaN(lastLon);
    }

    public boolean hasLocationPermission() {
        return appCtx.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    public void start() {
        if (active || lm == null || !hasLocationPermission()) return;
        try {
            if (!lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                return;
            }
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, this, Looper.getMainLooper());
            active = true;
            ui.removeCallbacks(staleCheck);
            ui.postDelayed(staleCheck, 3000L);
        } catch (Throwable ignored) {
            active = false;
        }
    }

    public void stop() {
        if (!active) return;
        active = false;
        ui.removeCallbacks(staleCheck);
        if (lm != null) {
            try {
                lm.removeUpdates(this);
            } catch (Throwable ignored) {
            }
        }
    }

    @Override
    public void onLocationChanged(Location loc) {
        if (loc == null) return;
        lastLat = loc.getLatitude();
        lastLon = loc.getLongitude();
        lastFixMs = System.currentTimeMillis();
        int nextSpeed;
        if (loc.hasSpeed()) {
            float kmh = loc.getSpeed() * 3.6f;
            nextSpeed = (kmh < 2.0f) ? 0 : Math.round(kmh);
            if (nextSpeed > 260) nextSpeed = -1;
        } else {
            nextSpeed = 0;
        }
        if (nextSpeed != speedKmh) {
            speedKmh = nextSpeed;
            notifyListener();
        }
    }

    @Override
    public void onStatusChanged(String provider, int status, Bundle extras) {
    }

    @Override
    public void onProviderEnabled(String provider) {
    }

    @Override
    public void onProviderDisabled(String provider) {
        if (LocationManager.GPS_PROVIDER.equals(provider) && speedKmh >= 0) {
            speedKmh = -1;
            notifyListener();
        }
    }

    private void notifyListener() {
        if (listener != null) {
            listener.onSpeedChanged(speedKmh);
        }
    }
}
