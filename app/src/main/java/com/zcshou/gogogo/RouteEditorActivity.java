package com.zcshou.gogogo;

import android.os.Bundle;
import android.view.MenuItem;
import android.widget.CheckBox;
import android.widget.TextView;
import androidx.appcompat.app.AlertDialog;
import com.baidu.mapapi.map.BaiduMap;
import com.baidu.mapapi.map.CircleOptions;
import com.baidu.mapapi.map.MapPoi;
import com.baidu.mapapi.map.MapStatusUpdateFactory;
import com.baidu.mapapi.map.MapView;
import com.baidu.mapapi.map.PolylineOptions;
import com.baidu.mapapi.model.LatLng;
import com.zcshou.route.RouteDraft;
import com.zcshou.route.RoutePlan;
import com.zcshou.route.RoutePoint;
import com.zcshou.utils.GoUtils;
import com.zcshou.utils.MapUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Map-based route authoring. The editor holds WGS84 points; only map display uses BD09. */
public class RouteEditorActivity extends BaseActivity {
    public static final String EXTRA_SOURCE = "route_source";
    public static final String EXTRA_LATITUDE = "map_latitude";
    public static final String EXTRA_LONGITUDE = "map_longitude";
    public static final String EXTRA_PLAY = "play_saved_route";
    protected final RouteDraft draft = new RouteDraft();
    protected MapView mapView;
    protected BaiduMap map;
    protected RoutePlan.Source source;
    protected boolean mapReady;
    private CheckBox closed;
    private double altitude;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_route_editor);
        source = RoutePlan.Source.valueOf(getIntent().getStringExtra(EXTRA_SOURCE) == null
                ? "POINTS" : getIntent().getStringExtra(EXTRA_SOURCE));
        setTitle(source == RoutePlan.Source.FREEHAND ? "手动画线" : "取点形成路线");
        if (getSupportActionBar() != null) getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        try { altitude = Double.parseDouble(androidx.preference.PreferenceManager.getDefaultSharedPreferences(this)
                .getString("setting_altitude", "55.0")); }
        catch (IllegalArgumentException e) { altitude = 55; }
        if (!Double.isFinite(altitude)) altitude = 55;
        mapView = findViewById(R.id.editor_map);
        map = mapView.getMap();
        map.getUiSettings().setRotateGesturesEnabled(false);
        map.getUiSettings().setOverlookingGesturesEnabled(false);
        closed = findViewById(R.id.editor_closed);
        closed.setOnCheckedChangeListener((button, checked) -> render());
        map.setOnMapLoadedCallback(() -> { mapReady = true; render(); });
        map.setOnMapClickListener(new BaiduMap.OnMapClickListener() {
            @Override public void onMapClick(LatLng point) { addMapPoint(point); }
            @Override public void onMapPoiClick(MapPoi poi) { addMapPoint(poi.getPosition()); }
        });
        LatLng center = new LatLng(state == null ? getIntent().getDoubleExtra(EXTRA_LATITUDE, 36.667662)
                : state.getDouble("center_lat"), state == null ? getIntent().getDoubleExtra(EXTRA_LONGITUDE, 117.027707)
                : state.getDouble("center_lon"));
        map.setMapStatus(MapStatusUpdateFactory.newLatLngZoom(center, state == null ? 18 : state.getFloat("zoom")));
        if (state != null) {
            draft.restore(state.getDoubleArray("points"), state.getIntArray("undo"));
            closed.setChecked(state.getBoolean("closed"));
        }
        findViewById(R.id.editor_undo).setOnClickListener(v -> { draft.undo(); render(); });
        findViewById(R.id.editor_clear).setOnClickListener(v -> {
            if (draft.size() == 0) return;
            new AlertDialog.Builder(this).setMessage("清空当前未保存的路线？")
                    .setNegativeButton("取消", null).setPositiveButton("清空", (d, which) -> {
                        draft.clear(); render();
                    }).show();
        });
        findViewById(R.id.editor_cancel).setOnClickListener(v -> onBackPressed());
        findViewById(R.id.editor_save).setOnClickListener(v -> confirmRoute());
        render();
    }

    protected void addMapPoint(LatLng point) {
        if (!mapReady) return;
        try {
            double[] wgs = MapUtils.bd2wgs(point.longitude, point.latitude);
            draft.add(new RoutePoint(wgs[1], wgs[0], altitude));
            render();
        } catch (IllegalArgumentException e) { GoUtils.DisplayToast(this, e.getMessage()); }
    }

    protected void render() {
        ((TextView) findViewById(R.id.editor_summary)).setText(String.format(Locale.CHINA,
                "%d 个轨迹点 · %.1f 米（未保存）", draft.size(), draft.lengthMeters()));
        findViewById(R.id.editor_undo).setEnabled(draft.size() > 0);
        findViewById(R.id.editor_save).setEnabled(draft.size() >= 2);
        if (!mapReady) return;
        map.clear();
        List<LatLng> positions = new ArrayList<>();
        for (RoutePoint point : draft.points()) positions.add(toMap(point));
        if (positions.size() > 1) {
            if (closed.isChecked()) positions.add(positions.get(0));
            map.addOverlay(new PolylineOptions().points(positions).width(8).color(0xff008577));
        }
        if (!positions.isEmpty()) {
            map.addOverlay(new CircleOptions().center(positions.get(0)).radius(2).fillColor(0xff22aa44));
            map.addOverlay(new CircleOptions().center(positions.get(positions.size() - 1)).radius(2).fillColor(0xffdd5533));
        }
    }

    static LatLng toMap(RoutePoint point) {
        double[] bd = MapUtils.wgs2bd09(point.longitude, point.latitude);
        return new LatLng(bd[1], bd[0]);
    }

    private void confirmRoute() {
        try {
            List<RoutePoint> points = new ArrayList<>(draft.points());
            if (closed.isChecked() && points.size() > 1
                    && points.get(0).distanceTo(points.get(points.size() - 1)) > 0.01) points.add(points.get(0));
            RoutePlan route = new RoutePlan(points, source, getTitle().toString(), 1);
            new AlertDialog.Builder(this).setTitle("确认保存预览路线")
                    .setMessage(String.format(Locale.CHINA, "共 %d 点，约 %.1f 米。保存后可在自动移动中播放。%s",
                            route.points.size(), route.lengthMeters,
                            CustomRouteStore.load(this) == null ? "" : "\n将替换上一条自定义路线。"))
                    .setNegativeButton("继续编辑", null).setPositiveButton("保存", (d, which) -> {
                        if (!CustomRouteStore.save(this, route)) { GoUtils.DisplayToast(this, "保存失败，请重试"); return; }
                        setResult(RESULT_OK);
                        finish();
                    }).show();
        } catch (IllegalArgumentException e) { GoUtils.DisplayToast(this, e.getMessage()); }
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        draft.endStroke();
        state.putDoubleArray("points", draft.coordinates());
        state.putIntArray("undo", draft.undoStarts());
        state.putBoolean("closed", closed.isChecked());
        state.putDouble("center_lat", map.getMapStatus().target.latitude);
        state.putDouble("center_lon", map.getMapStatus().target.longitude);
        state.putFloat("zoom", map.getMapStatus().zoom);
        super.onSaveInstanceState(state);
    }
    @Override public void onBackPressed() {
        if (draft.size() == 0) { finish(); return; }
        new AlertDialog.Builder(this).setMessage("放弃当前未保存的路线？")
                .setNegativeButton("继续编辑", null).setPositiveButton("放弃", (d, which) -> finish()).show();
    }
    @Override public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) { onBackPressed(); return true; }
        return super.onOptionsItemSelected(item);
    }
    @Override protected void onResume() { super.onResume(); mapView.onResume(); }
    @Override protected void onPause() { draft.endStroke(); mapView.onPause(); super.onPause(); }
    @Override protected void onDestroy() { mapView.onDestroy(); super.onDestroy(); }
}
