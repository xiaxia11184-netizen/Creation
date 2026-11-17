package com.zcshou.gogogo;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Point;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.MenuItem;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import androidx.appcompat.app.AlertDialog;
import androidx.preference.PreferenceManager;
import com.baidu.mapapi.map.BaiduMap;
import com.baidu.mapapi.map.MapStatus;
import com.baidu.mapapi.map.MapStatusUpdateFactory;
import com.baidu.mapapi.map.MapView;
import com.baidu.mapapi.map.PolylineOptions;
import com.baidu.mapapi.model.LatLng;
import com.baidu.mapapi.search.core.PoiInfo;
import com.baidu.mapapi.search.core.SearchResult;
import com.baidu.mapapi.search.poi.OnGetPoiSearchResultListener;
import com.baidu.mapapi.search.poi.PoiDetailResult;
import com.baidu.mapapi.search.poi.PoiDetailSearchResult;
import com.baidu.mapapi.search.poi.PoiIndoorResult;
import com.baidu.mapapi.search.poi.PoiNearbySearchOption;
import com.baidu.mapapi.search.poi.PoiResult;
import com.baidu.mapapi.search.poi.PoiSearch;
import com.baidu.mapapi.search.poi.PoiSortType;
import com.zcshou.route.RoutePlan;
import com.zcshou.route.RoutePoint;
import com.zcshou.route.RouteSpeed;
import com.zcshou.route.TrackDetector;
import com.zcshou.utils.GoUtils;
import com.zcshou.utils.MapUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Nearby POI selection, offline satellite-image analysis, closed preview and explicit lap confirmation. */
public class TrackRecognitionActivity extends BaseActivity {
    private MapView mapView;
    private BaiduMap map;
    private PoiSearch search;
    private TextView status;
    private Spinner radius;
    private EditText laps;
    private String selectedName;
    private RoutePlan preview;
    private boolean mapReady, searching, recognizing, cameraMoving;
    private int searchGeneration, recognitionGeneration;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();

    private MapPositionControls positionControls;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_track_recognition);
        setTitle("自动识别操场");
        if (getSupportActionBar() != null) getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        status = findViewById(R.id.track_status);
        status.setOnClickListener(v -> new com.google.android.material.dialog.MaterialAlertDialogBuilder(this).setTitle("操场识别状态")
                .setMessage(status.getText()).setPositiveButton("知道了", null).show());
        radius = findViewById(R.id.track_radius);
        laps = findViewById(R.id.track_laps);
        ArrayAdapter<String> ranges = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item,
                new String[]{"地图中心附近3公里", "地图中心附近5公里", "地图中心附近10公里"});
        ranges.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        radius.setAdapter(ranges);
        radius.setSelection(state == null ? 1 : state.getInt("radius", 1));
        mapView = findViewById(R.id.track_map);
        map = mapView.getMap();
        positionControls = new MapPositionControls(this, map, findViewById(R.id.map_position_controls));
        map.setMapType(BaiduMap.MAP_TYPE_SATELLITE);
        map.getUiSettings().setRotateGesturesEnabled(false);
        map.getUiSettings().setOverlookingGesturesEnabled(false);
        double latitude = state == null ? getIntent().getDoubleExtra(RouteEditorActivity.EXTRA_LATITUDE, 36.667662)
                : state.getDouble("center_lat");
        double longitude = state == null ? getIntent().getDoubleExtra(RouteEditorActivity.EXTRA_LONGITUDE, 117.027707)
                : state.getDouble("center_lon");
        if (state != null) {
            selectedName = state.getString("selected_name");
            laps.setText(state.getString("laps", "1"));
            try { preview = RoutePlan.decode(state.getString("preview")); }
            catch (IllegalArgumentException e) { preview = null; }
        }
        map.setOnMapLoadedCallback(() -> {
            if (isDestroyed() || isFinishing()) return;
            mapReady = true;
            if (preview != null) showPreview();
            else if (selectedName == null) searchNearby();
            else status.setText("已选择：" + selectedName + "。卫星图清晰后点击识别。");
            updateButtons();
        });
        map.setMapStatus(MapStatusUpdateFactory.newLatLngZoom(new LatLng(latitude, longitude),
                state == null ? 16 : state.getFloat("zoom", 19)));
        map.setOnMapStatusChangeListener(new BaiduMap.OnMapStatusChangeListener() {
            @Override public void onMapStatusChangeStart(MapStatus value) { cameraStarted(); }
            @Override public void onMapStatusChangeStart(MapStatus value, int reason) { cameraStarted(); }
            @Override public void onMapStatusChange(MapStatus value) { }
            @Override public void onMapStatusChangeFinish(MapStatus value) { cameraMoving = false; updateButtons(); }
        });
        findViewById(R.id.track_search).setOnClickListener(v -> searchNearby());
        findViewById(R.id.track_detect).setOnClickListener(v -> detectTrack());
        findViewById(R.id.track_confirm).setOnClickListener(v -> confirmPlayback());
        updateButtons();
    }

    private void cameraStarted() {
        cameraMoving = true;
        if (recognizing) failRecognition(recognitionGeneration, "地图位置已变化，请等画面稳定后重新识别。");
        if (!recognizing && preview != null) {
            preview = null; map.clear(); if (positionControls != null) positionControls.mapCleared();
            status.setText("地图已调整，请重新识别并检查预览。");
        }
        updateButtons();
    }
    private void updateButtons() {
        boolean idle = mapReady && !searching && !recognizing && !cameraMoving;
        findViewById(R.id.track_search).setEnabled(idle);
        radius.setEnabled(!searching && !recognizing);
        findViewById(R.id.track_detect).setEnabled(idle && selectedName != null);
        findViewById(R.id.track_confirm).setEnabled(idle && preview != null);
        map.getUiSettings().setScrollGesturesEnabled(!recognizing);
        map.getUiSettings().setZoomGesturesEnabled(!recognizing);
        map.getUiSettings().setDoubleClickZoomEnabled(!recognizing);
        map.getUiSettings().setTwoTouchClickZoomEnabled(!recognizing);
        mapView.showZoomControls(!recognizing);
    }

    private void searchNearby() {
        if (!mapReady || searching || recognizing) return;
        searching = true;
        int generation = ++searchGeneration;
        int meters = new int[]{3000, 5000, 10000}[radius.getSelectedItemPosition()];
        status.setText("正在以地图中心搜索附近操场…");
        updateButtons();
        if (search != null) search.destroy();
        search = PoiSearch.newInstance();
        search.setOnGetPoiSearchResultListener(new OnGetPoiSearchResultListener() {
            @Override public void onGetPoiResult(PoiResult result) {
                if (isDestroyed() || isFinishing() || generation != searchGeneration || !searching) return;
                searching = false; updateButtons();
                if (result == null || result.error != SearchResult.ERRORNO.NO_ERROR || result.getAllPoi() == null) {
                    status.setText("没有获得操场结果。可扩大范围或移动地图中心后重试；请确认网络正常。"
                            + (result == null ? "" : "（" + result.error + "）"));
                    return;
                }
                List<PoiInfo> candidates = new ArrayList<>();
                for (PoiInfo poi : result.getAllPoi()) if (poi.location != null) candidates.add(poi);
                if (candidates.isEmpty()) { status.setText("附近没有找到操场，请扩大范围或移动地图中心后重试。"); return; }
                String[] names = new String[candidates.size()];
                for (int i = 0; i < names.length; i++) {
                    PoiInfo poi = candidates.get(i);
                    names[i] = poi.name + "\n" + (poi.address == null ? "" : poi.address);
                }
                status.setText("找到 " + names.length + " 个候选地点，请选择实际带有跑道的操场。");
                new com.google.android.material.dialog.MaterialAlertDialogBuilder(TrackRecognitionActivity.this).setTitle("选择附近操场")
                        .setItems(names, (dialog, which) -> select(candidates.get(which)))
                        .setNegativeButton("取消", null).show();
            }
            @Override public void onGetPoiDetailResult(PoiDetailResult result) { }
            @Override public void onGetPoiDetailResult(PoiDetailSearchResult result) { }
            @Override public void onGetPoiIndoorResult(PoiIndoorResult result) { }
        });
        boolean accepted = search.searchNearby(new PoiNearbySearchOption().location(map.getMapStatus().target)
                .keyword("操场").radius(meters).radiusLimit(true).pageCapacity(20)
                .sortType(PoiSortType.distance_from_near_to_far));
        if (!accepted) { searching = false; status.setText("搜索未能启动，请稍后重试。"); updateButtons(); }
        handler.postDelayed(() -> {
            if (generation == searchGeneration && searching) {
                searching = false; searchGeneration++;
                if (search != null) search.destroy();
                status.setText("操场搜索超时，请检查网络后重试。"); updateButtons();
            }
        }, 15000);
    }

    private void select(PoiInfo poi) {
        selectedName = poi.name == null ? "操场跑道" : poi.name;
        if (selectedName.length() > 190) selectedName = selectedName.substring(0, 190);
        preview = null;
        map.clear(); if (positionControls != null) positionControls.mapCleared();
        map.setMapStatus(MapStatusUpdateFactory.newMapStatus(new MapStatus.Builder()
                .target(poi.location).zoom(19).rotate(0).overlook(0).build()));
        status.setText("已选择：" + selectedName + "。等卫星图清晰后，把整个跑道放入画面，点击识别。");
        updateButtons();
    }

    private void detectTrack() {
        if (!mapReady || recognizing || selectedName == null) return;
        recognizing = true;
        preview = null;
        map.clear(); if (positionControls != null) positionControls.mapCleared();
        int generation = ++recognitionGeneration;
        status.setText("正在分析当前卫星图中的跑道位置、朝向和大小…");
        updateButtons();
        map.snapshot(bitmap -> {
            if (isDestroyed() || isFinishing() || generation != recognitionGeneration) {
                if (bitmap != null) bitmap.recycle();
                return;
            }
            if (bitmap == null) { failRecognition(generation, "未取得卫星图，请等底图加载后重试。"); return; }
            worker.execute(() -> {
                try {
                    double factor = Math.min(1, 640.0 / Math.max(bitmap.getWidth(), bitmap.getHeight()));
                    int width = Math.max(1, (int) Math.round(bitmap.getWidth() * factor));
                    int height = Math.max(1, (int) Math.round(bitmap.getHeight() * factor));
                    Bitmap small = Bitmap.createScaledBitmap(bitmap, width, height, true);
                    int[] pixels = new int[width * height];
                    small.getPixels(pixels, 0, width, 0, 0, width, height);
                    if (small != bitmap) small.recycle();
                    TrackDetector.Result result = TrackDetector.detect(pixels, width, height);
                    handler.post(() -> applyDetection(generation, result, width, height));
                } catch (IllegalArgumentException e) {
                    handler.post(() -> failRecognition(generation, e.getMessage()));
                } finally { bitmap.recycle(); }
            });
        });
        handler.postDelayed(() -> {
            if (generation == recognitionGeneration && recognizing)
                failRecognition(generation, "识别超时，请等卫星图加载后重试。");
        }, 15000);
    }

    private void applyDetection(int generation, TrackDetector.Result result, int width, int height) {
        if (isDestroyed() || isFinishing() || generation != recognitionGeneration || !recognizing) return;
        try {
            List<RoutePoint> points = new ArrayList<>();
            double altitude;
            try { altitude = Double.parseDouble(PreferenceManager.getDefaultSharedPreferences(this)
                    .getString("setting_altitude", "55.0")); }
            catch (IllegalArgumentException e) { altitude = 55; }
            if (!Double.isFinite(altitude)) altitude = 55;
            for (TrackDetector.Pixel pixel : result.path) {
                LatLng bd = map.getProjection().fromScreenLocation(new Point(
                        (int) Math.round(pixel.x * mapView.getWidth() / width),
                        (int) Math.round(pixel.y * mapView.getHeight() / height)));
                if (bd == null) throw new IllegalArgumentException("地图坐标转换失败，请重新识别。");
                double[] wgs = MapUtils.bd2wgs(bd.longitude, bd.latitude);
                points.add(new RoutePoint(wgs[1], wgs[0], altitude));
            }
            points.set(points.size() - 1, points.get(0));
            RoutePlan detected = new RoutePlan(points, RoutePlan.Source.TRACK, selectedName, 1);
            if (detected.lengthMeters < 150 || detected.lengthMeters > 1200)
                throw new IllegalArgumentException("识别出的跑道尺寸异常，请调整缩放，确保预览对应实际操场后重试。");
            preview = detected;
            recognizing = false;
            showPreview();
            status.setText(String.format(Locale.CHINA, "%s：单圈约 %.1f 米，环形拟合覆盖率 %.0f%%。请检查预览是否沿着实际跑道，再输入圈数并确认。",
                    selectedName, detected.lengthMeters, result.confidence * 100));
            updateButtons();
        } catch (IllegalArgumentException e) { failRecognition(generation, e.getMessage()); }
    }

    private void showPreview() {
        if (!mapReady || preview == null) return;
        map.clear(); if (positionControls != null) positionControls.mapCleared();
        List<LatLng> positions = new ArrayList<>();
        for (RoutePoint point : preview.points) positions.add(RouteEditorActivity.toMap(point));
        map.addOverlay(new PolylineOptions().points(positions).color(0xff00e5ff).width(8));
        status.setText(String.format(Locale.CHINA, "%s：已恢复闭合路线预览，单圈约 %.1f 米，请检查后确认。",
                preview.name, preview.lengthMeters));
    }

    private void failRecognition(int generation, String message) {
        if (isDestroyed() || isFinishing() || generation != recognitionGeneration) return;
        recognitionGeneration++;
        recognizing = false; preview = null;
        status.setText(message == null ? "无法识别，请调整卫星图后重试。" : message);
        updateButtons();
    }

    private void confirmPlayback() {
        if (preview == null) return;
        RoutePlan route;
        try {
            int count = Integer.parseInt(laps.getText().toString().trim());
            route = new RoutePlan(preview.points, RoutePlan.Source.TRACK, preview.name, count);
            laps.setError(null);
        } catch (IllegalArgumentException e) { laps.setError("请输入1～100的整数圈数"); laps.requestFocus(); return; }
        double speed = RouteSpeed.fromSavedValue(PreferenceManager.getDefaultSharedPreferences(this)
                .getString(RouteSpeed.PREFERENCE_KEY, null));
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this).setTitle("确认跑道预览并开始移动")
                .setMessage(String.format(Locale.CHINA, "%s\n%d 圈，共约 %.1f 公里；沿用速度 %.2f 米/秒。\n定位会移到预览起点，跑完后停止。%s",
                        route.name, route.laps, route.lengthMeters * route.laps / 1000, speed,
                        CustomRouteStore.load(this) == null ? "" : "\n保存将替换上一条自定义路线。"))
                .setNegativeButton("返回检查", null).setPositiveButton("确认并开始", (dialog, which) -> {
                    if (!CustomRouteStore.save(this, route)) { GoUtils.DisplayToast(this, "保存失败，请重试"); return; }
                    setResult(RESULT_OK, new Intent().putExtra(RouteEditorActivity.EXTRA_PLAY, true));
                    finish();
                }).show();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putDouble("center_lat", map.getMapStatus().target.latitude);
        state.putDouble("center_lon", map.getMapStatus().target.longitude);
        state.putFloat("zoom", map.getMapStatus().zoom);
        state.putInt("radius", radius.getSelectedItemPosition());
        state.putString("selected_name", selectedName);
        state.putString("laps", laps.getText().toString());
        if (preview != null) state.putString("preview", preview.encode());
        super.onSaveInstanceState(state);
    }
    @Override public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) { finish(); return true; }
        return super.onOptionsItemSelected(item);
    }
    @Override protected void onResume() { super.onResume(); mapView.onResume(); positionControls.resume(); }
    @Override protected void onPause() { positionControls.pause(); mapView.onPause(); super.onPause(); }
    @Override protected void onDestroy() {
        searchGeneration++; recognitionGeneration++;
        handler.removeCallbacksAndMessages(null);
        if (search != null) search.destroy();
        worker.shutdownNow();
        positionControls.destroy(); mapView.onDestroy();
        super.onDestroy();
    }
}
