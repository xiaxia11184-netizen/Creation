package com.zcshou.gogogo;

import android.os.Bundle;
import android.graphics.Point;
import android.view.MenuItem;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.CheckBox;
import android.widget.TextView;
import android.widget.EditText;
import android.text.InputType;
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
    private RouteDrawingView drawing;
    private boolean drawingMode = true;
    private boolean strokeLimitReported;
    private String lapDraft = "1";
    private EditText lapInput;

    private MapPositionControls positionControls;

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
        positionControls = new MapPositionControls(this, map, findViewById(R.id.map_position_controls));
        map.getUiSettings().setRotateGesturesEnabled(false);
        map.getUiSettings().setOverlookingGesturesEnabled(false);
        closed = findViewById(R.id.editor_closed);
        closed.setOnCheckedChangeListener((button, checked) -> render());
        map.setOnMapLoadedCallback(() -> { mapReady = true; render(); });
        map.setOnMapClickListener(new BaiduMap.OnMapClickListener() {
            @Override public void onMapClick(LatLng point) { addMapPoint(point); }
            @Override public void onMapPoiClick(MapPoi poi) { addMapPoint(poi.getPosition()); }
        });
        map.setOnMarkerClickListener(marker -> {
            positionControls.showDetails(marker);
            addMapPoint(marker.getPosition());
            return true;
        });
        LatLng center = new LatLng(state == null ? getIntent().getDoubleExtra(EXTRA_LATITUDE, 36.667662)
                : state.getDouble("center_lat"), state == null ? getIntent().getDoubleExtra(EXTRA_LONGITUDE, 117.027707)
                : state.getDouble("center_lon"));
        map.setMapStatus(MapStatusUpdateFactory.newLatLngZoom(center, state == null ? 18 : state.getFloat("zoom")));
        if (state != null) {
            lapDraft = state.getString("lap_count", "1");
            draft.restore(state.getDoubleArray("points"), state.getIntArray("undo"));
            closed.setChecked(state.getBoolean("closed"));
        }
        findViewById(R.id.editor_undo).setOnClickListener(v -> { draft.undo(); render(); });
        findViewById(R.id.editor_clear).setOnClickListener(v -> {
            if (draft.size() == 0) return;
            new com.google.android.material.dialog.MaterialAlertDialogBuilder(this).setMessage("清空当前未保存的路线？")
                    .setNegativeButton("取消", null).setPositiveButton("清空", (d, which) -> {
                        draft.clear(); render();
                    }).show();
        });
        findViewById(R.id.editor_cancel).setOnClickListener(v -> onBackPressed());
        findViewById(R.id.editor_save).setOnClickListener(v -> confirmRoute());
        findViewById(R.id.editor_gesture).setVisibility(View.GONE);
        if (source == RoutePlan.Source.FREEHAND) setupDrawing(state);
        render();
    }

    private void setupDrawing(Bundle state) {
        ((TextView) findViewById(R.id.editor_hint)).setText("单指在地图上画线；绘制时地图锁定。点“移动地图”可缩放拖动，再点“继续画线”。多笔按先后连接，撤销会删除整笔。");
        drawing = new RouteDrawingView(this, new RouteDrawingView.Listener() {
            @Override public void begin(float x, float y) {
                draft.beginStroke(); strokeLimitReported = false; sample(x, y);
            }
            @Override public void sample(float x, float y) {
                if (!mapReady || strokeLimitReported) return;
                LatLng point = map.getProjection().fromScreenLocation(new Point(Math.round(x), Math.round(y)));
                if (point == null) return;
                try {
                    double[] wgs = MapUtils.bd2wgs(point.longitude, point.latitude);
                    draft.add(new RoutePoint(wgs[1], wgs[0], altitude));
                    updateSummary();
                } catch (IllegalArgumentException e) {
                    strokeLimitReported = true; GoUtils.DisplayToast(RouteEditorActivity.this, e.getMessage());
                }
            }
            @Override public void end() { draft.endStroke(); render(); }
            @Override public void cancel() { draft.cancelStroke(); render(); }
        });
        ((FrameLayout) findViewById(R.id.editor_map_container)).addView(drawing,
                new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        drawingMode = state == null || state.getBoolean("drawing_mode", true);
        Button gesture = findViewById(R.id.editor_gesture);
        gesture.setVisibility(View.VISIBLE);
        gesture.setOnClickListener(v -> { drawing.cancelStroke(); drawingMode = !drawingMode; updateDrawingMode(); });
        updateDrawingMode();
    }

    private void updateDrawingMode() {
        drawing.setVisibility(drawingMode ? View.VISIBLE : View.GONE);
        map.getUiSettings().setScrollGesturesEnabled(!drawingMode);
        map.getUiSettings().setZoomGesturesEnabled(!drawingMode);
        map.getUiSettings().setDoubleClickZoomEnabled(!drawingMode);
        ((Button) findViewById(R.id.editor_gesture)).setText(drawingMode ? "移动地图" : "继续画线");
    }

    protected void addMapPoint(LatLng point) {
        if (!mapReady || source == RoutePlan.Source.FREEHAND) return;
        try {
            double[] wgs = MapUtils.bd2wgs(point.longitude, point.latitude);
            draft.add(new RoutePoint(wgs[1], wgs[0], altitude));
            render();
        } catch (IllegalArgumentException e) { GoUtils.DisplayToast(this, e.getMessage()); }
    }

    protected void render() {
        updateSummary();
        findViewById(R.id.editor_undo).setEnabled(draft.size() > 0);
        findViewById(R.id.editor_save).setEnabled(draft.size() >= 2);
        if (!mapReady) return;
        map.clear(); if (positionControls != null) positionControls.mapCleared();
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

    private void updateSummary() {
        double length = draft.lengthMeters();
        if (closed != null && closed.isChecked() && draft.size() > 1)
            length += draft.points().get(draft.size() - 1).distanceTo(draft.points().get(0));
        ((TextView) findViewById(R.id.editor_summary)).setText(String.format(Locale.CHINA,
                "%d 个点 · %s %.1f 米 · 未保存", draft.size(), closed != null && closed.isChecked() ? "单圈" : "全程", length));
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
            RoutePlan preview = new RoutePlan(points, source, getTitle().toString(), 1);
            boolean loop = closed.isChecked();
            lapInput = null;
            AlertDialog.Builder builder = new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                    .setTitle(loop ? "闭环路线要跑几圈？" : "确认保存预览路线")
                    .setMessage(String.format(Locale.CHINA, "共 %d 点，%s约 %.1f 米。%s%s",
                            preview.points.size(), loop ? "单圈" : "全程", preview.lengthMeters,
                            loop ? "请输入1～100圈，沿用已设置速度，跑完后停止。" : "保存后可在自动移动中播放。",
                            CustomRouteStore.load(this) == null ? "" : "\n将替换上一条自定义路线。"))
                    .setNegativeButton("继续编辑", null).setPositiveButton("保存", null);
            if (loop) {
                lapInput = new EditText(this);
                lapInput.setInputType(InputType.TYPE_CLASS_NUMBER);
                lapInput.setSingleLine(true);
                lapInput.setSelectAllOnFocus(true);
                lapInput.setHint("圈数（1～100）");
                lapInput.setContentDescription("闭环圈数");
                lapInput.setText(lapDraft);
                android.widget.FrameLayout container = new android.widget.FrameLayout(this);
                int padding = (int) (24 * getResources().getDisplayMetrics().density);
                container.setPadding(padding, 0, padding, 0);
                container.addView(lapInput);
                builder.setView(container);
            }
            EditText countInput = lapInput;
            AlertDialog dialog = builder.create();
            dialog.setOnDismissListener(d -> { if (countInput != null) lapDraft = countInput.getText().toString(); });
            dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                try {
                    int count = loop ? Integer.parseInt(countInput.getText().toString().trim()) : 1;
                    if (count < 1 || count > RoutePlan.MAX_LAPS) throw new IllegalArgumentException("请输入1～100的整数圈数");
                    RoutePlan route = new RoutePlan(points, source, preview.name, count);
                    if (!CustomRouteStore.save(this, route)) { GoUtils.DisplayToast(this, "保存失败，请重试"); return; }
                    dialog.dismiss();
                    setResult(RESULT_OK);
                    finish();
                } catch (IllegalArgumentException e) {
                    if (countInput != null) {
                        countInput.setError(e instanceof NumberFormatException ? "请输入1～100的整数圈数" : e.getMessage());
                        countInput.requestFocus();
                    } else GoUtils.DisplayToast(this, e.getMessage());
                }
            }));
            dialog.show();
        } catch (IllegalArgumentException e) { GoUtils.DisplayToast(this, e.getMessage()); }
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        draft.endStroke();
        state.putDoubleArray("points", draft.coordinates());
        state.putIntArray("undo", draft.undoStarts());
        state.putBoolean("closed", closed.isChecked());
        state.putString("lap_count", lapInput == null ? lapDraft : lapInput.getText().toString());
        state.putBoolean("drawing_mode", drawingMode);
        state.putDouble("center_lat", map.getMapStatus().target.latitude);
        state.putDouble("center_lon", map.getMapStatus().target.longitude);
        state.putFloat("zoom", map.getMapStatus().zoom);
        super.onSaveInstanceState(state);
    }
    @Override public void onBackPressed() {
        if (draft.size() == 0) { finish(); return; }
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this).setMessage("放弃当前未保存的路线？")
                .setNegativeButton("继续编辑", null).setPositiveButton("放弃", (d, which) -> finish()).show();
    }
    @Override public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) { onBackPressed(); return true; }
        return super.onOptionsItemSelected(item);
    }
    @Override protected void onResume() { super.onResume(); mapView.onResume(); positionControls.resume(); }
    @Override protected void onPause() { draft.endStroke(); positionControls.pause(); mapView.onPause(); super.onPause(); }
    @Override protected void onDestroy() { positionControls.destroy(); mapView.onDestroy(); super.onDestroy(); }
}
