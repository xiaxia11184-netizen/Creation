package com.zcshou.gogogo;

import android.content.Context;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

/** Requests a fresh system fix after mock providers have been removed; never uses cached mock data. */
final class RealLocationRequest {
    interface Callback { void located(Location location); void failed(); }
    private final LocationManager manager;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private LocationListener listener;
    RealLocationRequest(Context context) { manager = (LocationManager) context.getSystemService(Context.LOCATION_SERVICE); }
    void start(Callback callback) {
        cancel();
        long after = SystemClock.elapsedRealtimeNanos();
        listener = new LocationListener() {
            @Override public void onLocationChanged(Location fix) {
                if (listener != this || fix == null || fix.isFromMockProvider() || fix.getElapsedRealtimeNanos() < after
                        || !Double.isFinite(fix.getLatitude()) || !Double.isFinite(fix.getLongitude())
                        || Math.abs(fix.getLatitude()) > 90 || Math.abs(fix.getLongitude()) > 180) return;
                cancel(); callback.located(fix);
            }
            @Override public void onProviderEnabled(String provider) { }
            @Override public void onProviderDisabled(String provider) { }
            @Override public void onStatusChanged(String provider, int status, Bundle extras) { }
        };
        int registered = 0;
        for (String provider : new String[]{LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER}) {
            try {
                if (manager.isProviderEnabled(provider)) {
                    manager.requestLocationUpdates(provider, 1000, 0, listener, Looper.getMainLooper());
                    registered++;
                }
            } catch (SecurityException | IllegalArgumentException ignored) { }
        }
        if (registered == 0) { cancel(); callback.failed(); return; }
        handler.postDelayed(() -> { cancel(); callback.failed(); }, 30000);
    }
    void cancel() {
        handler.removeCallbacksAndMessages(null);
        if (listener != null) {
            try { manager.removeUpdates(listener); } catch (SecurityException ignored) { }
            listener = null;
        }
    }
}
