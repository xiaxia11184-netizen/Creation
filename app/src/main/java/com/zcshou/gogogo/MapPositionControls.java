package com.zcshou.gogogo;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.location.Location;
import android.location.LocationManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.Handler;
import android.os.Looper;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.preference.PreferenceManager;
import com.baidu.mapapi.map.BaiduMap;
import com.baidu.mapapi.map.BitmapDescriptor;
import com.baidu.mapapi.map.BitmapDescriptorFactory;
import com.baidu.mapapi.map.Marker;
import com.baidu.mapapi.map.MarkerOptions;
import com.baidu.mapapi.map.MapStatusUpdateFactory;
import com.baidu.mapapi.model.LatLng;
import com.zcshou.route.RoutePoint;
import com.zcshou.service.ServiceGo;
import com.zcshou.utils.GoUtils;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Camera shortcuts only: never starts, stops or relocates a mock session. */
final class MapPositionControls {
    private final Activity activity;
    private final BaiduMap map;
    private final SharedPreferences prefs;
    private final RealLocationRequest request;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Marker realMarker, mockMarker;
    private BitmapDescriptor realIcon, mockIcon;
    private RoutePoint real;
    private long realTime;
    private boolean active, requesting, centerOnFix, wasMocking;
    private final TextView realButton, mockButton;
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!active) return;
            refresh(); handler.postDelayed(this, 500);
        }
    };

    MapPositionControls(Activity activity, BaiduMap map, LinearLayout container) {
        this.activity = activity; this.map = map;
        prefs = PreferenceManager.getDefaultSharedPreferences(activity);
        request = new RealLocationRequest(activity);
        realButton = button(container, "●\n真实", 0xff1565c0);
        mockButton = button(container, "◆\n虚拟", 0xff7b36bd);
        realButton.setContentDescription("查看真实位置，仅移动地图视角");
        mockButton.setContentDescription("查看虚拟位置，仅移动地图视角");
        realButton.setOnClickListener(v -> {
            readReal();
            if (real != null) {
                center(real);
                GoUtils.DisplayToast(activity, "上次真实位置：" + time() + "。仅移动地图视角");
            }
            if (!ServiceGo.isRunning()) requestReal(true);
            else if (real == null) GoUtils.DisplayToast(activity, "暂无可信真实位置，请先停止模拟定位后获取");
        });
        mockButton.setOnClickListener(v -> {
            RoutePoint point = ServiceGo.getMockPosition();
            if (point == null) GoUtils.DisplayToast(activity, "尚未开启虚拟定位");
            else center(point);
        });
        map.setOnMarkerClickListener(this::showDetails);
    }

    private TextView button(LinearLayout parent, String title, int color) {
        TextView button = new TextView(activity);
        button.setText(title); button.setTextSize(12); button.setTextColor(color);
        button.setGravity(Gravity.CENTER); button.setTypeface(null, android.graphics.Typeface.BOLD);
        GradientDrawable shape = new GradientDrawable(); shape.setColor(0xfaffffff);
        shape.setCornerRadius(dp(16)); shape.setStroke(dp(1), (color & 0xffffff) | 0x44000000);
        button.setBackground(shape); button.setElevation(dp(3));
        LinearLayout.LayoutParams layout = new LinearLayout.LayoutParams(dp(56), dp(52));
        layout.setMargins(0, dp(4), 0, dp(4)); parent.addView(button, layout);
        return button;
    }

    void resume() {
        active = true; wasMocking = ServiceGo.isRunning(); readReal(); readSystemCache();
        handler.removeCallbacks(tick); handler.post(tick);
        if (!ServiceGo.isRunning()) requestReal(false);
    }
    void pause() {
        active = false; handler.removeCallbacksAndMessages(null);
        request.cancel(); requesting = false; centerOnFix = false;
    }
    void destroy() {
        pause(); clearMarkers();
        if (realIcon != null) realIcon.recycle();
        if (mockIcon != null) mockIcon.recycle();
    }
    void mapCleared() { realMarker = null; mockMarker = null; if (active) refresh(); }

    private void readReal() {
        long previousTime = realTime;
        realTime = prefs.getLong("trusted_real_time", 0);
        if (previousTime != realTime) invalidateRealMarker();
        if (realTime <= 0) return;
        try { real = new RoutePoint(Double.parseDouble(prefs.getString("trusted_real_lat", "")),
                Double.parseDouble(prefs.getString("trusted_real_lon", "")), 0); }
        catch (IllegalArgumentException e) { real = null; realTime = 0; }
    }
    private void readSystemCache() {
        if (ServiceGo.isRunning()) return;
        LocationManager manager = (LocationManager) activity.getSystemService(Context.LOCATION_SERVICE);
        for (String provider : new String[]{LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER}) {
            try { remember(manager.getLastKnownLocation(provider)); }
            catch (SecurityException | IllegalArgumentException ignored) { }
        }
    }
    void remember(Location fix) {
        if (ServiceGo.isRunning() || fix == null || fix.isFromMockProvider() || fix.getTime() <= realTime
                || fix.getTime() > System.currentTimeMillis() + 60000) return;
        try { real = new RoutePoint(fix.getLatitude(), fix.getLongitude(), 0); }
        catch (IllegalArgumentException e) { return; }
        realTime = fix.getTime();
        prefs.edit().putString("trusted_real_lat", Double.toString(real.latitude))
                .putString("trusted_real_lon", Double.toString(real.longitude))
                .putLong("trusted_real_time", realTime).apply();
        invalidateRealMarker();
    }
    private void invalidateRealMarker() {
        if (realMarker != null) { realMarker.remove(); realMarker = null; }
        if (realIcon != null) { realIcon.recycle(); realIcon = null; }
    }
    private void requestReal(boolean center) {
        centerOnFix |= center;
        if (requesting) return;
        requesting = true;
        if (center) GoUtils.DisplayToast(activity, "正在获取真实位置…");
        request.start(new RealLocationRequest.Callback() {
            @Override public void located(Location fix) {
                requesting = false;
                remember(fix);
                if (active) { refresh(); if (centerOnFix && real != null) center(real); }
                centerOnFix = false;
            }
            @Override public void failed() {
                requesting = false;
                if (active && centerOnFix) GoUtils.DisplayToast(activity, "未取得新的真实位置，请检查定位权限和系统定位开关");
                centerOnFix = false;
            }
        });
    }
    private void refresh() {
        boolean mocking = ServiceGo.isRunning();
        if (wasMocking && !mocking) requestReal(false);
        wasMocking = mocking;
        if (realMarker != null && realMarker.isRemoved()) realMarker = null;
        if (mockMarker != null && mockMarker.isRemoved()) mockMarker = null;
        RoutePoint mock = ServiceGo.getMockPosition();
        mockButton.setAlpha(mock == null ? .5f : 1);
        if (real != null) {
            if (realIcon == null) realIcon = icon(false);
            if (realMarker == null) realMarker = marker(real, realIcon);
        }
        if (mock != null) {
            if (mockIcon == null) mockIcon = icon(true);
            if (mockMarker == null) mockMarker = marker(mock, mockIcon);
            else mockMarker.setPosition(RouteEditorActivity.toMap(mock));
        } else if (mockMarker != null) { mockMarker.remove(); mockMarker = null; }
    }
    boolean showDetails(Marker marker) {
        if (marker == realMarker) {
            GoUtils.DisplayToast(activity, "蓝色圆点：上次真实位置 · " + time());
            return true;
        }
        if (marker == mockMarker) {
            GoUtils.DisplayToast(activity, "紫色菱形：当前虚拟位置");
            return true;
        }
        return false;
    }

    private BitmapDescriptor icon(boolean mock) {
        // Both glyphs are centered on the exact coordinate. Keep the real circle
        // larger so its blue rim remains visible when the two positions coincide.
        int size = dp(36);
        Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.scale(size / 36f, size / 36f);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        if (mock) {
            diamond(canvas, paint, 12, 0xff7b36bd);
            diamond(canvas, paint, 9, 0xffffffff);
            diamond(canvas, paint, 6, 0xff7b36bd);
            paint.setColor(0xffffffff); canvas.drawCircle(18, 18, 2, paint);
        } else {
            paint.setColor(0x331565c0); canvas.drawCircle(18, 18, 17, paint);
            paint.setColor(0xff1565c0); canvas.drawCircle(18, 18, 14, paint);
            paint.setColor(0xffffffff); canvas.drawCircle(18, 18, 11, paint);
            paint.setColor(0xff1565c0); canvas.drawCircle(18, 18, 7, paint);
        }
        return BitmapDescriptorFactory.fromBitmap(bitmap);
    }
    private void diamond(Canvas canvas, Paint paint, float radius, int color) {
        Path path = new Path();
        path.moveTo(18, 18 - radius); path.lineTo(18 + radius, 18);
        path.lineTo(18, 18 + radius); path.lineTo(18 - radius, 18); path.close();
        paint.setColor(color); canvas.drawPath(path, paint);
    }
    private Marker marker(RoutePoint point, BitmapDescriptor icon) {
        return (Marker) map.addOverlay(new MarkerOptions().position(RouteEditorActivity.toMap(point))
                .icon(icon).anchor(.5f, .5f).zIndex(icon == realIcon ? 20 : 21));
    }
    private void clearMarkers() {
        if (realMarker != null) realMarker.remove();
        if (mockMarker != null) mockMarker.remove();
        realMarker = null; mockMarker = null;
    }
    private void center(RoutePoint point) {
        map.animateMapStatus(MapStatusUpdateFactory.newLatLngZoom(RouteEditorActivity.toMap(point), 18));
    }
    private String time() { return new SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(new Date(realTime)); }
    private int dp(float value) { return Math.round(value * activity.getResources().getDisplayMetrics().density); }
}
