package com.zcshou.gogogo;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.SharedPreferences;
import android.location.Location;
import android.os.IBinder;
import android.os.SystemClock;
import android.os.ParcelFileDescriptor;
import android.provider.Settings;

import androidx.preference.PreferenceManager;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.zcshou.service.ServiceGo;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.Assert.*;
import static org.junit.Assume.assumeFalse;

/** Run with mock-location access allowed and overlay permission denied on the test device. */
@RunWith(AndroidJUnit4.class)
public class OptionalOverlayInstrumentedTest {
    @Test public void locationAndRouteWorkWithoutOverlayPermission() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        assumeFalse("This regression test requires overlay permission to be denied",
                Settings.canDrawOverlays(context));
        SharedPreferences preferences = PreferenceManager.getDefaultSharedPreferences(context);
        boolean hadSetting = preferences.contains(ServiceGo.FLOATING_CONTROLS_KEY);
        boolean oldSetting = preferences.getBoolean(ServiceGo.FLOATING_CONTROLS_KEY, false);
        String oldHistory = preferences.getString("played_route_history_v1", null);
        // A saved 'on' value with missing permission must also leave location working.
        preferences.edit().putBoolean(ServiceGo.FLOATING_CONTROLS_KEY, true).commit();
        CountDownLatch connected = new CountDownLatch(1);
        AtomicReference<ServiceGo.ServiceGoBinder> binder = new AtomicReference<>();
        ServiceConnection connection = new ServiceConnection() {
            @Override public void onServiceConnected(ComponentName name, IBinder service) {
                binder.set((ServiceGo.ServiceGoBinder) service);
                connected.countDown();
            }
            @Override public void onServiceDisconnected(ComponentName name) { binder.set(null); }
        };
        Intent service = new Intent(context, ServiceGo.class)
                .putExtra(MainActivity.LAT_MSG_ID, 30.0)
                .putExtra(MainActivity.LNG_MSG_ID, 120.0)
                .putExtra(MainActivity.ALT_MSG_ID, 55.0);
        boolean bound = false;
        try {
            context.startForegroundService(service);
            bound = context.bindService(service, connection, Context.BIND_AUTO_CREATE);
            assertTrue(bound);
            assertTrue("Location service did not connect", connected.await(10, TimeUnit.SECONDS));
            Location fixed = awaitFix(0);
            assertEquals(30, fixed.getLatitude(), 1e-6);
            assertEquals(120, fixed.getLongitude(), 1e-6);

            double speed = binder.get().getRouteSpeedSetting().metersPerSecond;
            com.zcshou.route.RoutePoint start = new com.zcshou.route.RoutePoint(30, 120, 55);
            onMain(() -> binder.get().startRoute(java.util.Arrays.asList(start, start.destination(90, 10000)), speed));
            Location first = awaitFix(speed);
            SystemClock.sleep(1200);
            Location moved = awaitFix(speed);
            assertTrue("Route should advance without any overlay", first.distanceTo(moved) > 0.05);

            // A foreground service must keep publishing after the UI client disconnects.
            context.unbindService(connection); bound = false; binder.set(null);
            SystemClock.sleep(1000);
            Location background = awaitFix(speed);
            assertTrue("Unbinding the page must not stop route movement", moved.distanceTo(background) > 0.05);
            bound = context.bindService(service, connection, 0);
            assertTrue("Must reconnect to the existing service without starting it again", bound);
            long reconnectDeadline = SystemClock.elapsedRealtime() + 3000;
            while (binder.get() == null && SystemClock.elapsedRealtime() < reconnectDeadline) SystemClock.sleep(50);
            assertNotNull("Service should reconnect", binder.get());
            assertTrue(binder.get().isMocking());
            Location reconnected = awaitFix(speed);
            assertTrue("Reconnecting must not reset position to the route origin", start.distanceTo(
                    new com.zcshou.route.RoutePoint(reconnected.getLatitude(), reconnected.getLongitude(), 55)) > 0.1);

            onMain(() -> binder.get().pauseRoute());
            Location paused = awaitFix(0);
            preferences.edit().putBoolean(ServiceGo.FLOATING_CONTROLS_KEY, false).commit();
            SystemClock.sleep(500);
            Location still = awaitFix(0);
            assertEquals(0, paused.distanceTo(still), 0.01);
            onMain(() -> binder.get().resumeRoute());
            awaitFix(speed);
            onMain(() -> binder.get().stopRoute());
            awaitFix(0);
        } finally {
            if (bound) context.unbindService(connection);
            context.stopService(service);
            SharedPreferences.Editor restore = preferences.edit();
            if (hadSetting) restore.putBoolean(ServiceGo.FLOATING_CONTROLS_KEY, oldSetting);
            else restore.remove(ServiceGo.FLOATING_CONTROLS_KEY);
            if (oldHistory == null) restore.remove("played_route_history_v1");
            else restore.putString("played_route_history_v1", oldHistory);
            restore.commit();
        }
    }

    private static void onMain(Runnable action) {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(action);
    }

    private static Location awaitFix(double speed) throws Exception {
        // Read the provider itself: background location access can filter getLastKnownLocation().
        Pattern gps = Pattern.compile("last mock location=Location\\[gps ([-0-9.]+),([-0-9.]+).*? vel=([0-9.]+)");
        long deadline = SystemClock.elapsedRealtime() + 5000;
        while (SystemClock.elapsedRealtime() < deadline) {
            ParcelFileDescriptor output = InstrumentationRegistry.getInstrumentation()
                    .getUiAutomation().executeShellCommand("dumpsys location");
            String dump;
            try (InputStream input = new ParcelFileDescriptor.AutoCloseInputStream(output);
                 ByteArrayOutputStream bytes = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[4096];
                int count;
                while ((count = input.read(buffer)) != -1) bytes.write(buffer, 0, count);
                dump = bytes.toString(StandardCharsets.UTF_8.name());
            }
            Matcher match = gps.matcher(dump.split("Historical Aggregate Location Provider Data")[0]);
            if (match.find() && Math.abs(Double.parseDouble(match.group(3)) - speed) < 0.001) {
                Location fix = new Location("gps");
                fix.setLatitude(Double.parseDouble(match.group(1)));
                fix.setLongitude(Double.parseDouble(match.group(2)));
                fix.setSpeed(Float.parseFloat(match.group(3)));
                return fix;
            }
            SystemClock.sleep(100);
        }
        throw new AssertionError("No fresh mock GPS fix with expected speed " + speed);
    }
}
