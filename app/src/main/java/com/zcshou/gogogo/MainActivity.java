package com.zcshou.gogogo;

import android.app.DownloadManager;
import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.ServiceConnection;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.IBinder;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.RadioButton;
import android.widget.SimpleAdapter;
import android.widget.TextView;
import android.widget.ArrayAdapter;
import android.widget.Spinner;

import androidx.annotation.NonNull;
import androidx.appcompat.app.ActionBarDrawerToggle;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.SearchView;
import androidx.appcompat.widget.Toolbar;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.preference.PreferenceManager;

import com.baidu.location.BDAbstractLocationListener;
import com.baidu.location.BDLocation;
import com.baidu.location.LocationClient;
import com.baidu.location.LocationClientOption;
import com.baidu.mapapi.SDKInitializer;
import com.baidu.mapapi.map.BaiduMap;
import com.baidu.mapapi.map.BitmapDescriptor;
import com.baidu.mapapi.map.BitmapDescriptorFactory;
import com.baidu.mapapi.map.InfoWindow;
import com.baidu.mapapi.map.MapPoi;
import com.baidu.mapapi.map.MapStatus;
import com.baidu.mapapi.map.MapStatusUpdate;
import com.baidu.mapapi.map.MapStatusUpdateFactory;
import com.baidu.mapapi.map.MapView;
import com.baidu.mapapi.map.MarkerOptions;
import com.baidu.mapapi.map.MyLocationConfiguration;
import com.baidu.mapapi.map.MyLocationData;
import com.baidu.mapapi.model.LatLng;
import com.baidu.mapapi.search.core.SearchResult;
import com.baidu.mapapi.search.geocode.GeoCodeResult;
import com.baidu.mapapi.search.geocode.GeoCoder;
import com.baidu.mapapi.search.geocode.OnGetGeoCoderResultListener;
import com.baidu.mapapi.search.geocode.ReverseGeoCodeOption;
import com.baidu.mapapi.search.geocode.ReverseGeoCodeResult;
import com.baidu.mapapi.search.sug.SuggestionResult;
import com.baidu.mapapi.search.sug.SuggestionSearch;
import com.baidu.mapapi.search.sug.SuggestionSearchOption;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.navigation.NavigationView;
import com.google.android.material.snackbar.Snackbar;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.zcshou.service.ServiceGo;
import com.zcshou.route.RoutePlayer;
import com.zcshou.route.RouteSpeed;
import com.zcshou.route.RoutePlan;
import com.zcshou.route.RoutePoint;
import com.zcshou.route.DemoRoute;
import com.zcshou.database.DataBaseHistoryLocation;
import com.zcshou.database.DataBaseHistorySearch;
import com.zcshou.utils.ShareUtils;
import com.zcshou.utils.GoUtils;
import com.zcshou.utils.MapUtils;

import com.elvishew.xlog.XLog;

import io.noties.markwon.Markwon;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.OkHttpClient;
import okhttp3.ResponseBody;

public class MainActivity extends BaseActivity implements SensorEventListener {
    /* 对外 */
    public static final String LAT_MSG_ID = "LAT_VALUE";
    public static final String LNG_MSG_ID = "LNG_VALUE";
    public static final String ALT_MSG_ID = "ALT_VALUE";

    public static final String POI_NAME = "POI_NAME";
    public static final String POI_ADDRESS = "POI_ADDRESS";
    public static final String POI_LONGITUDE = "POI_LONGITUDE";
    public static final String POI_LATITUDE = "POI_LATITUDE";

    private OkHttpClient mOkHttpClient;
    private SharedPreferences sharedPreferences;

    /*============================== 主界面地图 相关 ==============================*/
    /************** 地图 *****************/
    public final static BitmapDescriptor mMapIndicator = BitmapDescriptorFactory.fromResource(R.drawable.icon_gcoding);
    public static String mCurrentCity = null;
    private MapView mMapView;
    private static BaiduMap mBaiduMap = null;
    private static LatLng mMarkLatLngMap = new LatLng(36.547743718042415, 117.07018449827267); // 当前标记的地图点
    private static String mMarkName = null;
    private GeoCoder mGeoCoder;
    private final List<GeoCoder> mHistoryGeocoders = new ArrayList<>();
    private SensorManager mSensorManager;
    private Sensor mSensorAccelerometer;
    private Sensor mSensorMagnetic;
    private float[] mAccValues = new float[3];//加速度传感器数据
    private float[] mMagValues = new float[3];//地磁传感器数据
    private final float[] mR = new float[9];//旋转矩阵，用来保存磁场和加速度的数据
    private final float[] mDirectionValues = new float[3];//模拟方向传感器的数据（原始数据为弧度）
    /************** 定位 *****************/
    private LocationClient mLocClient = null;
    private double mCurrentLat = 0.0;       // 当前位置的百度纬度
    private double mCurrentLon = 0.0;       // 当前位置的百度经度
    private float mCurrentDirection = 0.0f;
    private boolean isFirstLoc = true; // 是否首次定位
    private boolean isMockServStart = false;
    private ServiceGo.ServiceGoBinder mServiceBinder;
    private ServiceConnection mConnection;
    private boolean mServiceBound;
    private FloatingActionButton mButtonStart;
    private android.app.Dialog mRouteDialog;
    private boolean mHasRealFix;
    private String mRealState = "正在获取真实位置";
    private RealLocationRequest mRealLocationRequest;
    private boolean mRealLocationMode;
    private List<RoutePoint> mPendingRoute;
    private double mPendingSpeed;
    private int mPendingLapSegments;
    private RoutePlan mPendingRoutePlan;
    private RoutePlan mHistorySelection;
    private static final int ROUTE_HISTORY_REQUEST = 703;
    private static final int CAMPUS_DRAW_REQUEST = 704;
    private static final double CAMPUS_SPEED_MPS = 6;
    private RouteMapOverlay mRouteOverlay;
    private final Handler mRouteMapHandler = new Handler(Looper.getMainLooper());
    private final Runnable mRouteMapTick = new Runnable() {
        @Override public void run() { refreshRouteMap(); mRouteMapHandler.postDelayed(this, 250); }
    };
    private static final int EDIT_ROUTE_REQUEST = 701;
    private static final int TRACK_ROUTE_REQUEST = 702;
    /*============================== 历史记录 相关 ==============================*/
    private SQLiteDatabase mLocationHistoryDB;
    private SQLiteDatabase mSearchHistoryDB;
    /*============================== SearchView 相关 ==============================*/
    private SearchView searchView;
    private ListView mSearchList;
    private LinearLayout mSearchLayout;
    private ListView mSearchHistoryList;
    private LinearLayout mHistoryLayout;
    private MenuItem searchItem;
    private SuggestionSearch mSuggestionSearch;
    /*============================== 更新 相关 ==============================*/
    private DownloadManager mDownloadManager = null;
    private long mDownloadId;
    private BroadcastReceiver mDownloadBdRcv;
    private String mUpdateFilename;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) getSupportActionBar().setDisplayShowTitleEnabled(false);
        findViewById(R.id.map_search_prompt).setOnClickListener(v -> {
            if (searchItem != null) searchItem.expandActionView();
        });

        DrawerLayout drawer = findViewById(R.id.drawer_layout);
        ActionBarDrawerToggle toggle = new ActionBarDrawerToggle(
                this, drawer, toolbar, R.string.nav_drawer_open, R.string.nav_drawer_close);
        toggle.getDrawerArrowDrawable().setColor(0xff33475a);
        drawer.addDrawerListener(toggle);
        toggle.syncState();

        XLog.i("MainActivity: onCreate");

        sharedPreferences = PreferenceManager.getDefaultSharedPreferences(this);
        mOkHttpClient = new OkHttpClient();

        initNavigationView();

        initMap();

        initMapLocation();

        initMapButton();

        initGoBtn();

        mConnection = new ServiceConnection() {
            @Override
            public void onServiceConnected(ComponentName name, IBinder service) {
                mServiceBinder = (ServiceGo.ServiceGoBinder)service;
                if (!mServiceBinder.isMocking()) { stopGoLocation(); return; }
                isMockServStart = true;
                mMarkLatLngMap = null;
                RoutePoint actual = mServiceBinder.getCurrentPosition();
                LatLng current = RouteEditorActivity.toMap(actual);
                mCurrentLat = current.latitude; mCurrentLon = current.longitude;
                isFirstLoc = false;
                mButtonStart.setImageResource(R.drawable.ic_fly);
                if (mRouteDialog != null && mRouteDialog.isShowing()) mServiceBinder.setRouteControlsVisible(true);
                if (mPendingRoute != null) {
                    List<RoutePoint> pending = mPendingRoute;
                    mPendingRoute = null;
                    if (mPendingRoutePlan != null) mServiceBinder.startRoute(mPendingRoutePlan, mPendingSpeed);
                    else mServiceBinder.startRoute(pending, mPendingSpeed, mPendingLapSegments);
                    mPendingRoutePlan = null;
                    routeStarted();
                }
            }

            @Override
            public void onServiceDisconnected(ComponentName name) {
                mServiceBinder = null;
                isMockServStart = false;
                mHasRealFix = false;
                mRealState = "模拟服务已停止";
            }
        };

        initStoreHistory();

        initSearchView();

        initUpdateVersion();

        if (!BuildConfig.DEBUG) checkUpdateVersion(false);
        consumeSettingsAction(getIntent());
        // Reconnect only to an existing started service: opening a page must never create a mock session.
        if (ServiceGo.isRunning()) {
            mServiceBound = bindService(new Intent(this, ServiceGo.class), mConnection, 0);
            isMockServStart = mServiceBound;
        }
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        consumeSettingsAction(intent);
    }

    private void consumeSettingsAction(Intent intent) {
        if (intent != null && intent.getBooleanExtra("settings_check_update", false)) {
            intent.removeExtra("settings_check_update");
            checkUpdateVersion(true);
        }
    }

    @Override
    protected void onPause() {
        mRouteMapHandler.removeCallbacksAndMessages(null);
        XLog.i("MainActivity: onPause");
        if (positionControls != null) positionControls.pause();
        mMapView.onPause();
        mSensorManager.unregisterListener(this);
        super.onPause();
    }

    @Override
    protected void onResume() {
        XLog.i("MainActivity: onResume");
        mMapView.onResume();
        mSensorManager.registerListener(this, mSensorAccelerometer, SensorManager.SENSOR_DELAY_UI);
        mSensorManager.registerListener(this, mSensorMagnetic, SensorManager.SENSOR_DELAY_UI);
        super.onResume();
        mRouteMapHandler.removeCallbacksAndMessages(null);
        mRouteMapHandler.post(mRouteMapTick);
        if (positionControls != null) positionControls.resume();
    }

    @Override
    protected void onPostResume() {
        super.onPostResume();
        if (!sharedPreferences.getBoolean(BeginnerGuideActivity.SHOWN_KEY, false)) {
            startActivity(new Intent(this, BeginnerGuideActivity.class));
            sharedPreferences.edit().putBoolean(BeginnerGuideActivity.SHOWN_KEY, true).apply();
        }
    }

    @Override
    protected void onStop() {
        XLog.i("MainActivity: onStop");
        //取消注册传感器监听
        mSensorManager.unregisterListener(this);
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        mRouteMapHandler.removeCallbacksAndMessages(null);
        if (mRouteOverlay != null) mRouteOverlay.clear();
        if (mRealLocationRequest != null) mRealLocationRequest.cancel();
        XLog.i("MainActivity: onDestroy");
        if (mRouteDialog != null) mRouteDialog.dismiss();

        // The explicitly started foreground service owns the mock session, not this screen.
        if (mServiceBound) { unbindService(mConnection); mServiceBound = false; }
        unregisterReceiver(mDownloadBdRcv);

        mSensorManager.unregisterListener(this);

        // 退出时销毁定位
        mLocClient.stop();
        // 关闭定位图层
        mBaiduMap.setMyLocationEnabled(false);
        if (positionControls != null) positionControls.destroy();
        mMapView.onDestroy();

        //poi search destroy
        mSuggestionSearch.destroy();

        //close db
        for (GeoCoder lookup : mHistoryGeocoders) lookup.destroy();
        mHistoryGeocoders.clear();
        mGeoCoder.destroy();
        mLocationHistoryDB.close();
        mSearchHistoryDB.close();

        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        DrawerLayout drawer = findViewById(R.id.drawer_layout);
        if (drawer.isDrawerOpen(GravityCompat.START)) drawer.closeDrawer(GravityCompat.START);
        else if (searchItem != null && searchItem.isActionViewExpanded()) searchItem.collapseActionView();
        else moveTaskToBack(true);
    }

    @Override
    public boolean onCreateOptionsMenu(final Menu menu) {
        // Inflate the menu; this adds items to the action bar if it is present.
        getMenuInflater().inflate(R.menu.menu_main, menu);
        //找到searchView
        searchItem = menu.findItem(R.id.action_search);
        if (searchItem.getIcon() != null) searchItem.getIcon().mutate().setTint(0xff526475);
        searchItem.setOnActionExpandListener(new  MenuItem.OnActionExpandListener() {
            @Override
            public boolean onMenuItemActionCollapse(MenuItem item) {
                mSearchLayout.setVisibility(View.INVISIBLE);
                mHistoryLayout.setVisibility(View.INVISIBLE);
                return true;  // Return true to collapse action view
            }
            @Override
            public boolean onMenuItemActionExpand(MenuItem item) {
                mSearchLayout.setVisibility(View.INVISIBLE);
                //展示搜索历史
                List<Map<String, Object>> data = getSearchHistory();

                if (!data.isEmpty()) {
                    SimpleAdapter simAdapt = new SimpleAdapter(
                            MainActivity.this,
                            data,
                            R.layout.search_item,
                            new String[] {DataBaseHistorySearch.DB_COLUMN_KEY,
                                    DataBaseHistorySearch.DB_COLUMN_DESCRIPTION,
                                    DataBaseHistorySearch.DB_COLUMN_TIMESTAMP,
                                    DataBaseHistorySearch.DB_COLUMN_IS_LOCATION,
                                    DataBaseHistorySearch.DB_COLUMN_LONGITUDE_CUSTOM,
                                    DataBaseHistorySearch.DB_COLUMN_LATITUDE_CUSTOM},
                            new int[] {R.id.search_key,
                                    R.id.search_description,
                                    R.id.search_timestamp,
                                    R.id.search_isLoc,
                                    R.id.search_longitude,
                                    R.id.search_latitude});
                    mSearchHistoryList.setAdapter(simAdapt);
                    mHistoryLayout.setVisibility(View.VISIBLE);
                }

                return true;  // Return true to expand action view
            }
        });

        searchView = (SearchView) searchItem.getActionView();
        searchView.setQueryHint("搜索地点、地址");
        searchView.setIconified(false);// 设置searchView处于展开状态
        searchView.onActionViewExpanded();// 当展开无输入内容的时候，没有关闭的图标
        searchView.setIconifiedByDefault(true);//默认为true在框内，设置false则在框外
        searchView.setSubmitButtonEnabled(false);//显示提交按钮
        searchView.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
            @Override
            public boolean onQueryTextSubmit(String query) {
                try {
                    mSuggestionSearch.requestSuggestion((new SuggestionSearchOption())
                            .keyword(query)
                            .city(mCurrentCity)
                    );
                    //搜索历史 插表参数
                    ContentValues contentValues = new ContentValues();
                    contentValues.put(DataBaseHistorySearch.DB_COLUMN_KEY, query);
                    contentValues.put(DataBaseHistorySearch.DB_COLUMN_DESCRIPTION, "搜索关键字");
                    contentValues.put(DataBaseHistorySearch.DB_COLUMN_IS_LOCATION, DataBaseHistorySearch.DB_SEARCH_TYPE_KEY);
                    contentValues.put(DataBaseHistorySearch.DB_COLUMN_TIMESTAMP, System.currentTimeMillis() / 1000);

                    DataBaseHistorySearch.saveHistorySearch(mSearchHistoryDB, contentValues);
                    mBaiduMap.clear();
                    if (positionControls != null) positionControls.mapCleared();
                    mSearchLayout.setVisibility(View.INVISIBLE);
                } catch (Exception e) {
                    GoUtils.DisplayToast(MainActivity.this, getResources().getString(R.string.app_error_search));
                    XLog.d(getResources().getString(R.string.app_error_search));
                }

                return true;
            }

            @Override
            public boolean onQueryTextChange(String newText) {
                //当输入框内容改变的时候回调
                //搜索历史置为不可见
                mHistoryLayout.setVisibility(View.INVISIBLE);

                if (newText != null && !newText.isEmpty()) {
                    try {
                        mSuggestionSearch.requestSuggestion((new SuggestionSearchOption())
                                .keyword(newText)
                                .city(mCurrentCity)
                        );
                    } catch (Exception e) {
                        GoUtils.DisplayToast(MainActivity.this, getResources().getString(R.string.app_error_search));
                        XLog.d(getResources().getString(R.string.app_error_search));
                    }
                }

                return true;
            }
        });

        // 搜索框的清除按钮(该按钮属于安卓系统图标)
        ImageView closeButton = searchView.findViewById(androidx.appcompat.R.id.search_close_btn);
        closeButton.setOnClickListener(v -> {
            EditText et = findViewById(androidx.appcompat.R.id.search_src_text);
            et.setText("");
            searchView.setQuery("", false);
            mSearchLayout.setVisibility(View.INVISIBLE);
            mHistoryLayout.setVisibility(View.VISIBLE);
        });

        return true;
    }

    private void showRouteControls() {
        if (mRouteDialog != null && mRouteDialog.isShowing()) return;
        View controls = getLayoutInflater().inflate(R.layout.route_controls, null);
        RoutePlan saved = mHistorySelection == null ? CustomRouteStore.load(this) : mHistorySelection;
        mHistorySelection = null;
        Spinner routeSource = controls.findViewById(R.id.route_source);
        List<String> sources = new ArrayList<>();
        List<RoutePlan> choices = new ArrayList<>();
        if (saved != null) choices.add(saved);
        if (saved != null) sources.add(String.format(java.util.Locale.CHINA, "%s · %.1f 米 × %d 圈",
                saved.name, saved.lengthMeters, saved.laps));
        for (RoutePlan history : RouteHistoryStore.load(this)) {
            choices.add(history);
            sources.add(String.format(java.util.Locale.CHINA, "历史 · %s · %.0f米 × %d圈", history.name, history.lengthMeters, history.laps));
        }
        sources.add("临时示例路线（约160米）");
        ArrayAdapter<String> routeAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, sources);
        routeAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        routeSource.setAdapter(routeAdapter);
        TextView status = controls.findViewById(R.id.route_status);
        TextView appliedSpeed = controls.findViewById(R.id.route_speed_applied);
        Button applySpeed = controls.findViewById(R.id.route_speed_apply);
        RouteSpeedControls speedControls = new RouteSpeedControls(controls, readRouteSpeed());
        android.widget.CheckBox variedPace = controls.findViewById(R.id.route_varied_pace);
        variedPace.setChecked(sharedPreferences.getBoolean(RouteSpeed.VARIED_PACE_KEY, false));
        controls.findViewById(R.id.route_campus_preset).setOnClickListener(v -> {
            speedControls.useCampusRunPace();
            variedPace.setChecked(true);
        });
        Button start = controls.findViewById(R.id.route_start);
        Button pauseResume = controls.findViewById(R.id.route_pause_resume);
        Button stop = controls.findViewById(R.id.route_stop);
        com.google.android.material.bottomsheet.BottomSheetDialog dialog =
                new com.google.android.material.bottomsheet.BottomSheetDialog(this, R.style.UiBottomSheet);
        ThemeColors.applyStyle(dialog.getContext());
        dialog.setContentView(controls);
        controls.findViewById(R.id.route_sheet_close).setOnClickListener(v -> dialog.dismiss());
        mRouteDialog = dialog;
        Handler handler = new Handler(Looper.getMainLooper());
        Runnable refresh = new Runnable() {
            @Override
            public void run() {
                boolean connected = isMockServStart && mServiceBinder != null;
                speedControls.setEnabled(true);
                applySpeed.setEnabled(true);
                double targetSpeed = readRouteSpeed().metersPerSecond;
                appliedSpeed.setText(getString(R.string.route_speed_applied, targetSpeed, targetSpeed * 3.6));
                if (!connected) {
                    status.setText("模拟定位尚未启动，开始路线时自动启动。定位会移到路线起点。");
                    start.setEnabled(!isMockServStart);
                    pauseResume.setEnabled(false);
                    stop.setEnabled(false);
                } else {
                    RoutePlayer.Snapshot snapshot = mServiceBinder.getRouteSnapshot();
                    int stateText;
                    switch (snapshot.state) {
                        case RUNNING: stateText = R.string.route_running; break;
                        case PAUSED: stateText = R.string.route_paused; break;
                        case COMPLETED: stateText = R.string.route_completed; break;
                        case STOPPED: stateText = R.string.route_stopped; break;
                        default: stateText = R.string.route_idle;
                    }
                    status.setText(getString(R.string.route_progress, getString(stateText),
                            snapshot.traveledMeters, snapshot.totalMeters, snapshot.speedMetersPerSecond));
                    boolean active = snapshot.state == RoutePlayer.State.RUNNING
                            || snapshot.state == RoutePlayer.State.PAUSED;
                    start.setEnabled(!active);
                    pauseResume.setEnabled(active);
                    stop.setEnabled(active);
                    pauseResume.setText(snapshot.state == RoutePlayer.State.PAUSED
                            ? R.string.route_resume : R.string.route_pause);
                }
                handler.postDelayed(this, 500);
            }
        };
        applySpeed.setOnClickListener(v -> applyRouteSpeed(speedControls, controls));
        start.setOnClickListener(v -> {
            if (!applyRouteSpeed(speedControls, controls)) return;
            sharedPreferences.edit().putBoolean(RouteSpeed.VARIED_PACE_KEY, variedPace.isChecked()).apply();
            if (routeSource.getSelectedItemPosition() < choices.size()) {
                beginPlayback(choices.get(routeSource.getSelectedItemPosition()), readRouteSpeed().metersPerSecond);
            } else {
                LatLng center = mBaiduMap.getMapStatus().target;
                double[] wgs = MapUtils.bd2wgs(center.longitude, center.latitude);
                RoutePoint origin = new RoutePoint(wgs[1], wgs[0], routeAltitude());
                if (mServiceBinder != null && isMockServStart) { mServiceBinder.startDemoRoute(); routeStarted(); }
                else beginPlayback(DemoRoute.around(origin), readRouteSpeed().metersPerSecond);
            }
        });
        pauseResume.setOnClickListener(v -> {
            if (mServiceBinder == null) return;
            if (mServiceBinder.getRouteSnapshot().state == RoutePlayer.State.PAUSED) {
                mServiceBinder.resumeRoute();
            } else {
                mServiceBinder.pauseRoute();
            }
        });
        stop.setOnClickListener(v -> {
            if (mServiceBinder != null) mServiceBinder.stopRoute();
        });
        dialog.setOnDismissListener(d -> {
            handler.removeCallbacksAndMessages(null);
            if (mServiceBinder != null) mServiceBinder.setRouteControlsVisible(false);
            mRouteDialog = null;
        });
        dialog.show();
        View sheet = dialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
        if (sheet != null) {
            sheet.getLayoutParams().height = (int) (getResources().getDisplayMetrics().heightPixels * .82);
            sheet.requestLayout();
            dialog.getBehavior().setState(com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_EXPANDED);
        }
        if (mServiceBinder != null) mServiceBinder.setRouteControlsVisible(true);
        refresh.run();
    }

    private boolean applyRouteSpeed(RouteSpeedControls controls, View root) {
        RouteSpeed.Setting setting = controls.read();
        if (setting == null) return false;
        if (mServiceBinder != null && isMockServStart) mServiceBinder.setRouteSpeed(setting);
        else sharedPreferences.edit().putString(RouteSpeed.MODE_KEY, setting.mode.name())
                .putString(RouteSpeed.FIRST_KEY, setting.first).putString(RouteSpeed.SECOND_KEY, setting.second)
                .putString(RouteSpeed.PREFERENCE_KEY, Double.toString(setting.metersPerSecond)).apply();
        InputMethodManager keyboard = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (keyboard != null) keyboard.hideSoftInputFromWindow(root.getWindowToken(), 0);
        return true;
    }

    private RouteSpeed.Setting readRouteSpeed() {
        return RouteSpeed.restore(sharedPreferences.getString(RouteSpeed.MODE_KEY, null),
                sharedPreferences.getString(RouteSpeed.FIRST_KEY, null),
                sharedPreferences.getString(RouteSpeed.SECOND_KEY, null),
                sharedPreferences.getString(RouteSpeed.PREFERENCE_KEY, null));
    }

    private double routeAltitude() {
        try {
            double value = Double.parseDouble(sharedPreferences.getString("setting_altitude", "55.0"));
            return Double.isFinite(value) ? value : 55;
        } catch (IllegalArgumentException e) { return 55; }
    }

    private void beginPlayback(List<RoutePoint> points, double speed) {
        beginPlayback(points, speed, 0);
    }

    private void beginPlayback(RoutePlan plan, double speed) {
        if (isMockServStart && mServiceBinder != null) {
            mServiceBinder.startRoute(plan, speed); routeStarted(); return;
        }
        if (isMockServStart) { GoUtils.DisplayToast(this, "服务连接中，请稍后重试"); return; }
        mPendingRoutePlan = plan;
        beginPlayback(plan.playbackPoints(), speed, plan.points.size() - 1);
        if (mPendingRoute == null) mPendingRoutePlan = null;
    }

    private void beginPlayback(List<RoutePoint> points, double speed, int lapSegments) {
        if (isMockServStart && mServiceBinder != null) {
            mServiceBinder.startRoute(points, speed, lapSegments); routeStarted(); return;
        }
        if (isMockServStart) { GoUtils.DisplayToast(this, "服务连接中，请稍后重试"); return; }
        mPendingRoute = new ArrayList<>(points);
        mPendingSpeed = speed;
        mPendingLapSegments = lapSegments;
        mMarkLatLngMap = RouteEditorActivity.toMap(points.get(0));
        doGoLocation(mButtonStart);
        if (!isMockServStart) mPendingRoute = null;
    }

    private void routeStarted() {
        if (mRouteDialog != null) mRouteDialog.dismiss();
        refreshRouteMap();
    }

    private void refreshRouteMap() {
        if (mRouteOverlay == null || mBaiduMap == null) return;
        if (mServiceBinder != null && !mServiceBinder.isMocking()) {
            stopGoLocation();
            mHasRealFix = false;
            mRealState = "模拟定位已停止";
        }
        List<RoutePoint> points = mServiceBinder == null ? java.util.Collections.emptyList() : mServiceBinder.getDisplayRoute();
        View dock = findViewById(R.id.route_dock);
        boolean visible = isMockServStart && !points.isEmpty();
        dock.setVisibility(View.VISIBLE);
        ((Button) findViewById(R.id.dock_location)).setText(isMockServStart ? (mMarkLatLngMap == null ? "选新位置" : "传送到选点") : "开始定位");
        findViewById(R.id.route_dock_stop).setEnabled(isMockServStart);
        ((Button) findViewById(R.id.route_dock_stop)).setText("停止定位");
        findViewById(R.id.route_dock_pause).setVisibility(View.GONE);
        findViewById(R.id.dock_location).setVisibility(View.VISIBLE);
        if (!visible) {
            mRouteOverlay.clear();
            showLocationState(isMockServStart ? "模拟定位中" : mHasRealFix ? "真实定位" : mRealState,
                    isMockServStart ? "模拟服务已开启 · 可选路线开始移动" : "模拟服务关闭 · 地图中心可自由调整");
            return;
        }
        RoutePlayer.Snapshot snapshot = mServiceBinder.getRouteSnapshot();
        mRouteOverlay.update(points, mServiceBinder.getLapSegments(), snapshot);
        boolean active = snapshot.state == RoutePlayer.State.RUNNING || snapshot.state == RoutePlayer.State.PAUSED;
        findViewById(R.id.route_dock_pause).setVisibility(active ? View.VISIBLE : View.GONE);
        findViewById(R.id.dock_location).setVisibility(active ? View.GONE : View.VISIBLE);
        ((Button) findViewById(R.id.route_dock_pause)).setText(snapshot.state == RoutePlayer.State.PAUSED ? "继续" : "暂停");
        findViewById(R.id.route_dock_pause).setEnabled(active);
        findViewById(R.id.route_dock_stop).setEnabled(isMockServStart);
        ((Button) findViewById(R.id.route_dock_stop)).setText(active ? "停止移动" : "停止定位");
        int span = Math.max(1, mServiceBinder.getLapSegments());
        int totalLaps = (points.size() - 1) / span;
        int lap = Math.min(totalLaps, snapshot.segmentIndex / span + 1);
        showLocationState(snapshot.state == RoutePlayer.State.PAUSED ? "已暂停" : snapshot.state == RoutePlayer.State.RUNNING
                ? "自动移动中" : "模拟定位中", String.format(java.util.Locale.CHINA,
                "%.0f/%.0f米 · %.1f米/秒%s", snapshot.traveledMeters, snapshot.totalMeters, snapshot.speedMetersPerSecond,
                totalLaps > 1 ? " · 第" + lap + "/" + totalLaps + "圈" : ""));
        if (snapshot.position != null) {
            LatLng position = RouteEditorActivity.toMap(snapshot.position);
            mCurrentLat = position.latitude; mCurrentLon = position.longitude; isFirstLoc = false;
            mBaiduMap.setMyLocationEnabled(false); // Real and mock positions use separately labeled markers.
            mBaiduMap.setMyLocationData(new MyLocationData.Builder().latitude(position.latitude)
                    .longitude(position.longitude).accuracy(1).direction((float) snapshot.bearingDegrees).build());
        }
    }

    private void showLocationState(String title, String detail) {
        TextView state = findViewById(R.id.main_location_state);
        if (!title.contentEquals(state.getText())) {
            state.setText(title);
            int color = title.equals("真实定位") ? 0xff087f5b : title.equals("自动移动中") ? 0xffb45309
                    : title.equals("已暂停") ? 0xff946200 : title.equals("模拟定位中") ? 0xff7040a0 : 0xff526575;
            android.graphics.drawable.GradientDrawable badge = new android.graphics.drawable.GradientDrawable();
            badge.setColor((color & 0x00ffffff) | 0x14000000);
            badge.setCornerRadius(8 * getResources().getDisplayMetrics().density);
            state.setBackground(badge); state.setTextColor(color);
            int padding = (int) (6 * getResources().getDisplayMetrics().density);
            state.setPadding(padding, padding / 2, padding, padding / 2);
        }
        TextView explanation = findViewById(R.id.main_location_detail);
        if (!detail.contentEquals(explanation.getText())) explanation.setText(detail);
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == CAMPUS_DRAW_REQUEST) {
            if (resultCode == RESULT_OK) {
                RoutePlan route = CustomRouteStore.load(this);
                if (route != null) confirmCampusRoute(route);
            }
            return;
        }
        if (requestCode == ROUTE_HISTORY_REQUEST && resultCode == RESULT_OK && data != null) {
            try {
                mHistorySelection = RoutePlan.decode(data.getStringExtra(RouteHistoryActivity.EXTRA_ROUTE));
                showRouteControls();
            } catch (IllegalArgumentException e) { GoUtils.DisplayToast(this, "历史路径无法读取，请选择其他路径"); }
            return;
        }
        if ((requestCode == EDIT_ROUTE_REQUEST || requestCode == TRACK_ROUTE_REQUEST) && resultCode == RESULT_OK) {
            RoutePlan route = CustomRouteStore.load(this);
            if (route == null) return;
            if (data != null && data.getBooleanExtra(RouteEditorActivity.EXTRA_PLAY, false)) {
                beginPlayback(route, readRouteSpeed().metersPerSecond);
            } else GoUtils.DisplayToast(this, "路线已保存，请在功能区的自动移动中播放。");
        }
    }

    private void showRouteHistory() {
        startActivityForResult(new Intent(this, RouteHistoryActivity.class), ROUTE_HISTORY_REQUEST);
    }

    private void showCampusRoutes() {
        if (mServiceBinder != null) {
            RoutePlayer.State state = mServiceBinder.getRouteSnapshot().state;
            if (state == RoutePlayer.State.RUNNING || state == RoutePlayer.State.PAUSED) {
                GoUtils.DisplayToast(this, "请先停止当前路线");
                return;
            }
        }
        List<RoutePlan> history = RouteHistoryStore.load(this);
        List<String> options = new ArrayList<>();
        options.add("＋ 画一条新路线");
        for (RoutePlan route : history) options.add(campusRouteLabel(route));
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setTitle("校园跑 · 选择路线")
                .setItems(options.toArray(new String[0]), (dialog, index) -> {
                    if (index == 0) openRouteEditor(FeatureMenu.Action.ROUTE_FREEHAND, CAMPUS_DRAW_REQUEST);
                    else confirmCampusRoute(history.get(index - 1));
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private String campusRouteLabel(RoutePlan route) {
        return String.format(java.util.Locale.CHINA, "%s · %.0f 米 × %d 圈",
                route.name, route.lengthMeters, route.laps);
    }

    private void confirmCampusRoute(RoutePlan route) {
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setTitle("确认校园跑路线")
                .setMessage(campusRouteLabel(route) + "\n速度：6 米／秒")
                .setNegativeButton("取消", null)
                .setPositiveButton("开始跑", (dialog, which) -> {
                    sharedPreferences.edit().putBoolean(RouteSpeed.VARIED_PACE_KEY, false).apply();
                    beginPlayback(route, CAMPUS_SPEED_MPS);
                })
                .show();
    }

    @Override
    public void onSensorChanged(SensorEvent sensorEvent) {
        if(sensorEvent.sensor.getType() == Sensor.TYPE_ACCELEROMETER){
            mAccValues = sensorEvent.values;
        }
        else if(sensorEvent.sensor.getType() == Sensor.TYPE_MAGNETIC_FIELD){
            mMagValues = sensorEvent.values;
        }

        SensorManager.getRotationMatrix(mR, null, mAccValues, mMagValues);
        SensorManager.getOrientation(mR, mDirectionValues);
        mCurrentDirection = (float) Math.toDegrees(mDirectionValues[0]);    // 弧度转角度
        if (mCurrentDirection < 0) {    // 由 -180 ~ + 180 转为 0 ~ 360
            mCurrentDirection += 360;
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int i) {

    }

    /*============================== NavigationView 相关 ==============================*/
    private void initNavigationView() {
        /*============================== NavigationView 相关 ==============================*/
        NavigationView mNavigationView = findViewById(R.id.nav_view);
        mNavigationView.addHeaderView(new FeatureMenu(this, this::openFeature));
        mNavigationView.setNavigationItemSelectedListener(item -> {
            int id = item.getItemId();

            if (id == R.id.nav_settings) {
                Intent intent = new Intent(MainActivity.this, SettingsActivity.class);
                startActivity(intent);
            }

            DrawerLayout drawer = findViewById(R.id.drawer_layout);
            drawer.closeDrawer(GravityCompat.START);

            return true;
        });

    }

    private void openFeature(FeatureMenu.Action action) {
        ((DrawerLayout) findViewById(R.id.drawer_layout)).closeDrawer(GravityCompat.START);
        switch (action) {
            case MAP_PICK: GoUtils.DisplayToast(this, "在地图上点击位置，再启动虚拟定位。"); break;
            case COORDINATES: showCoordinateInput(); break;
            case MOCK_TOGGLE:
                if (isMockServStart) {
                    if (mRouteDialog != null) mRouteDialog.dismiss();
                    stopGoLocation();
                    mButtonStart.setImageResource(R.drawable.ic_position);
                    GoUtils.DisplayToast(this, "模拟定位已停止");
                } else doGoLocation(mButtonStart);
                break;
            case HISTORY: startActivity(new Intent(this, HistoryActivity.class)); break;
            case JOYSTICK: startActivity(new Intent(this, SettingsActivity.class)); break;
            case CUSTOM_ICON: startActivity(new Intent(this, IconCustomizationActivity.class)); break;
            case PRIMARY_COLOR: startActivity(new Intent(this, ThemeColorActivity.class)); break;
            case MOVE_CONTROLS: showRouteControls(); break;
            case ROUTE_HISTORY: showRouteHistory(); break;
            case MOVE_STOP: if (mServiceBinder != null) mServiceBinder.stopRoute(); break;
            case ROUTE_POINTS:
            case ROUTE_FREEHAND:
            case ROUTE_TRACK:
                openRouteEditor(action, action == FeatureMenu.Action.ROUTE_TRACK ? TRACK_ROUTE_REQUEST : EDIT_ROUTE_REQUEST);
                break;
        }
    }

    private void openRouteEditor(FeatureMenu.Action action, int requestCode) {
        LatLng center = mBaiduMap.getMapStatus().target;
        Intent editor = new Intent(this, action == FeatureMenu.Action.ROUTE_TRACK
                ? TrackRecognitionActivity.class : RouteEditorActivity.class);
        editor.putExtra(RouteEditorActivity.EXTRA_LATITUDE, center.latitude);
        editor.putExtra(RouteEditorActivity.EXTRA_LONGITUDE, center.longitude);
        editor.putExtra(RouteEditorActivity.EXTRA_SOURCE,
                action == FeatureMenu.Action.ROUTE_FREEHAND ? "FREEHAND" : "POINTS");
        startActivityForResult(editor, requestCode);
    }

    private void returnToRealLocation() {
        mHasRealFix = false;
        mRealState = "获取真实位置中";
        if (mRouteDialog != null) mRouteDialog.dismiss();
        mPendingRoute = null;
        if (mServiceBinder != null) mServiceBinder.stopMockLocation();
        if (isMockServStart) stopGoLocation();
        mButtonStart.setImageResource(R.drawable.ic_position);
        mMarkLatLngMap = null;
        mBaiduMap.clear();
        if (positionControls != null) positionControls.mapCleared();
        mBaiduMap.setMyLocationEnabled(false);
        mRealLocationMode = true;
        mLocClient.stop();
        if (mRealLocationRequest == null) mRealLocationRequest = new RealLocationRequest(this);
        GoUtils.DisplayToast(this, "模拟定位已停止，正在获取真实位置…");
        mRealLocationRequest.start(new RealLocationRequest.Callback() {
            @Override public void located(android.location.Location fix) {
                if (isDestroyed() || !mRealLocationMode) return;
                mHasRealFix = true;
                if (positionControls != null) positionControls.remember(fix);
                mRealState = "真实定位";
                double[] bd = MapUtils.wgs2bd09(fix.getLongitude(), fix.getLatitude());
                mCurrentLat = bd[1]; mCurrentLon = bd[0];
                isFirstLoc = false;
                mBaiduMap.setMyLocationEnabled(false); // Real and mock positions use separately labeled markers.
                mBaiduMap.setMyLocationData(new MyLocationData.Builder().latitude(bd[1]).longitude(bd[0])
                        .accuracy(fix.getAccuracy()).direction(mCurrentDirection).build());
                mBaiduMap.animateMapStatus(MapStatusUpdateFactory.newLatLngZoom(new LatLng(bd[1], bd[0]), 18));
                GoUtils.DisplayToast(MainActivity.this, "已回到真实位置，模拟定位保持关闭");
            }
            @Override public void failed() {
                mRealState = "真实位置待获取";
                if (!isDestroyed()) GoUtils.DisplayToast(MainActivity.this,
                        "模拟定位已停止，暂未获取到真实位置。请检查定位权限和系统定位开关，在信号良好处重试。");
            }
        });
    }

    /*============================== 主界面地图 相关 ==============================*/
    private void initMap() {
        // 地图初始化
        mMapView = findViewById(R.id.bdMapView);
        MapWorkspace.reserveFooter(mMapView, findViewById(R.id.route_dock));
        mMapView.showZoomControls(false);
        mBaiduMap = mMapView.getMap();
        mRouteOverlay = new RouteMapOverlay(this, mBaiduMap);
        findViewById(R.id.main_real_location).setOnClickListener(v -> returnToRealLocation());
        findViewById(R.id.dock_location).setOnClickListener(v -> {
            if (isMockServStart && mMarkLatLngMap == null) GoUtils.DisplayToast(this, "在地图点击新位置，再点击传送");
            else doGoLocation(mButtonStart);
        });
        findViewById(R.id.route_dock_settings).setOnClickListener(v -> showCampusRoutes());
        findViewById(R.id.route_dock_pause).setOnClickListener(v -> {
            if (mServiceBinder == null) return;
            if (mServiceBinder.getRouteSnapshot().state == RoutePlayer.State.PAUSED) mServiceBinder.resumeRoute();
            else mServiceBinder.pauseRoute();
            refreshRouteMap();
        });
        findViewById(R.id.route_dock_stop).setOnClickListener(v -> {
            if (mServiceBinder != null && (mServiceBinder.getRouteSnapshot().state == RoutePlayer.State.RUNNING
                    || mServiceBinder.getRouteSnapshot().state == RoutePlayer.State.PAUSED)) mServiceBinder.stopRoute();
            else if (isMockServStart) {
                stopGoLocation();
                mButtonStart.setImageResource(R.drawable.ic_position);
            }
            refreshRouteMap();
        });
        mBaiduMap.setMapType(BaiduMap.MAP_TYPE_NORMAL);
        mBaiduMap.setMyLocationEnabled(false); // Real and mock positions use separately labeled markers.
        mBaiduMap.setOnMapTouchListener(event -> {

        });
        mBaiduMap.setOnMapClickListener(new BaiduMap.OnMapClickListener() {
            /**
             * 单击地图
             */
            @Override
            public void onMapClick(LatLng point) {
                mMarkLatLngMap = point;
                markMap();
            }
            /**
             * 单击地图中的POI点
             */
            @Override
            public void onMapPoiClick(MapPoi poi) {
                mMarkLatLngMap = poi.getPosition();
                markMap();
            }
        });
        mBaiduMap.setOnMapLongClickListener(new BaiduMap.OnMapLongClickListener() {
            /**
             * 长按地图
             */
            @Override
            public void onMapLongClick(LatLng point) {
                mMarkLatLngMap = point;
                markMap();
                mGeoCoder.reverseGeoCode(new ReverseGeoCodeOption().location(point));
            }
        });
        mBaiduMap.setOnMapDoubleClickListener(new BaiduMap.OnMapDoubleClickListener() {
            /**
             * 双击地图
             */
            @Override
            public void onMapDoubleClick(LatLng point) {
                mBaiduMap.animateMapStatus(MapStatusUpdateFactory.zoomIn());
            }
        });

        View poiView = View.inflate(MainActivity.this, R.layout.location_poi_info, null);
        TextView poiAddress = poiView.findViewById(R.id.poi_address);
        TextView poiLongitude = poiView.findViewById(R.id.poi_longitude);
        TextView poiLatitude = poiView.findViewById(R.id.poi_latitude);
        ImageButton ibSave = poiView.findViewById(R.id.poi_save);
        ibSave.setOnClickListener(v -> {
            recordCurrentLocation(mMarkLatLngMap.longitude, mMarkLatLngMap.latitude);
            GoUtils.DisplayToast(this, getResources().getString(R.string.app_location_save));
        });
        ImageButton ibCopy = poiView.findViewById(R.id.poi_copy);
        ibCopy.setOnClickListener(v -> {
            //获取剪贴板管理器：
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            // 创建普通字符型ClipData
            ClipData mClipData = ClipData.newPlainText("Label", mMarkLatLngMap.toString());
            // 将 ClipData内容放到系统剪贴板里。
            cm.setPrimaryClip(mClipData);

            GoUtils.DisplayToast(this,  getResources().getString(R.string.app_location_copy));
        });
        ImageButton ibShare = poiView.findViewById(R.id.poi_share);
        ibShare.setOnClickListener(v -> ShareUtils.shareText(MainActivity.this, "分享位置", poiLongitude.getText()+","+poiLatitude.getText()));
        ImageButton ibFly = poiView.findViewById(R.id.poi_fly);
        ibFly.setOnClickListener(this::doGoLocation);
        mGeoCoder = GeoCoder.newInstance();
        mGeoCoder.setOnGetGeoCodeResultListener(new OnGetGeoCoderResultListener() {
            @Override
            public void onGetGeoCodeResult(GeoCodeResult geoCodeResult) {
                XLog.i(geoCodeResult.getLocation());
            }

            @Override
            public void onGetReverseGeoCodeResult(ReverseGeoCodeResult reverseGeoCodeResult) {
                if (reverseGeoCodeResult == null || reverseGeoCodeResult.error != SearchResult.ERRORNO.NO_ERROR) {
                    XLog.i("逆地理位置失败!");
                } else {
                    mMarkName = String.valueOf(reverseGeoCodeResult.getAddress());
                    poiLatitude.setText(String.valueOf(reverseGeoCodeResult.getLocation().latitude));
                    poiLongitude.setText(String.valueOf(reverseGeoCodeResult.getLocation().longitude));
                    poiAddress.setText(reverseGeoCodeResult.getAddress());
                    final InfoWindow mInfoWindow = new InfoWindow(poiView, reverseGeoCodeResult.getLocation(), -100);
                    mBaiduMap.showInfoWindow(mInfoWindow);
                }
            }
        });

        mSensorManager = (SensorManager) getSystemService(SENSOR_SERVICE);// 获取传感器管理服务
        if (mSensorManager != null) {
            mSensorAccelerometer = mSensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
            if (mSensorAccelerometer != null) {
                mSensorManager.registerListener(this, mSensorAccelerometer, SensorManager.SENSOR_DELAY_UI);
            }
            mSensorMagnetic = mSensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD);
            if (mSensorMagnetic != null) {
                mSensorManager.registerListener(this, mSensorMagnetic, SensorManager.SENSOR_DELAY_UI);
            }
        }
    }

    //开启地图的定位图层
    private void initMapLocation() {
        try {
            // 定位初始化
            mLocClient = new LocationClient(this);
            mLocClient.registerLocationListener(new BDAbstractLocationListener() {
                @Override
                public void onReceiveLocation(BDLocation bdLocation) {
                    if (mServiceBinder != null && !mServiceBinder.getDisplayRoute().isEmpty()) return;
                    if (bdLocation == null || mMapView == null || mRealLocationMode) {// 忽略返回真实位置期间的SDK缓存坐标
                        return;
                    }

                    mCurrentCity = bdLocation.getCity();
                    if (!isMockServStart && (bdLocation.getLocType() == BDLocation.TypeGpsLocation
                            || bdLocation.getLocType() == BDLocation.TypeNetWorkLocation)
                            && bdLocation.getMockGnssProbability() != BDLocation.MOCK_GNSS_PROBABILITY_HIGH) mHasRealFix = true;
                    mCurrentLat = bdLocation.getLatitude();
                    mCurrentLon = bdLocation.getLongitude();
                    MyLocationData locData = new MyLocationData.Builder()
                            .accuracy(bdLocation.getRadius())
                            .direction(mCurrentDirection)// 此处设置开发者获取到的方向信息，顺时针0-360
                            .latitude(bdLocation.getLatitude())
                            .longitude(bdLocation.getLongitude()).build();
                    mBaiduMap.setMyLocationData(locData);
                    MyLocationConfiguration configuration = new MyLocationConfiguration(MyLocationConfiguration.LocationMode.NORMAL, true, null);
                    mBaiduMap.setMyLocationConfiguration(configuration);

                    /* 如果出现错误，则需要重新请求位置 */
                    int err = bdLocation.getLocType();
                    if (err == BDLocation.TypeCriteriaException || err == BDLocation.TypeNetWorkException) {
                        mLocClient.requestLocation();   /* 请求位置 */
                    } else {
                        if (isFirstLoc) {
                            isFirstLoc = false;
                            // 这里记录百度地图返回的位置
                            mMarkLatLngMap = new LatLng(bdLocation.getLatitude(), bdLocation.getLongitude());
                            MapStatus.Builder builder = new MapStatus.Builder();
                            builder.target(mMarkLatLngMap).zoom(18.0f);
                            mBaiduMap.animateMapStatus(MapStatusUpdateFactory.newMapStatus(builder.build()));

                            XLog.i("First Baidu LatLng: " + mMarkLatLngMap);
                        }
                    }
                }
                /**
                 * 错误的状态码
                 * <a><a href="http://lbsyun.baidu.com/index.php?title=android-locsdk/guide/addition-func/error-code">...</a></a>
                 * <p>
                 * 回调定位诊断信息，开发者可以根据相关信息解决定位遇到的一些问题
                 *
                 * @param locType      当前定位类型
                 * @param diagnosticType  诊断类型（1~9）
                 * @param diagnosticMessage 具体的诊断信息释义
                 */
                @Override
                public void onLocDiagnosticMessage(int locType, int diagnosticType, String diagnosticMessage) {
                    XLog.i("Baidu ERROR: " + locType + "-" + diagnosticType + "-" + diagnosticMessage);
                }
            });
            LocationClientOption locationOption = getLocationClientOption();
            //需将配置好的LocationClientOption对象，通过setLocOption方法传递给LocationClient对象使用
            mLocClient.setLocOption(locationOption);
            //开始定位
            mLocClient.start();
        } catch (Exception e) {
            XLog.e("ERROR: initMapLocation");
        }
    }

    @NonNull
    private static LocationClientOption getLocationClientOption() {
        LocationClientOption locationOption = new LocationClientOption();
        //可选，默认高精度，设置定位模式，高精度，低功耗，仅设备
        locationOption.setLocationMode(LocationClientOption.LocationMode.Hight_Accuracy);
        //可选，默认gcj02，设置返回的定位结果坐标系，如果配合百度地图使用，建议设置为bd09ll;
        locationOption.setCoorType("bd09ll");
        //可选，默认0，即仅定位一次，设置发起连续定位请求的间隔需要大于等于1000ms才是有效的
        locationOption.setScanSpan(1000);
        //可选，设置是否需要地址信息，默认不需要
        locationOption.setIsNeedAddress(true);
        //可选，设置是否需要设备方向结果
        locationOption.setNeedDeviceDirect(false);
        //可选，默认false，设置是否当gps有效时按照1S1次频率输出GPS结果
        locationOption.setLocationNotify(true);
        //可选，默认true，定位SDK内部是一个SERVICE，并放到了独立进程，设置是否在stop的时候杀死这个进程，默认不杀死
        locationOption.setIgnoreKillProcess(true);
        //可选，默认false，设置是否需要位置语义化结果，可以在BDLocation.getLocationDescribe里得到，结果类似于“在北京天安门附近”
        locationOption.setIsNeedLocationDescribe(false);
        //可选，默认false，设置是否需要POI结果，可以在BDLocation.getPoiList里得到
        locationOption.setIsNeedLocationPoiList(false);
        //可选，默认false，设置是否收集CRASH信息，默认收集
        locationOption.SetIgnoreCacheException(true);
        //可选，默认false，设置是否开启Gps定位
        //locationOption.setOpenGps(true);
        locationOption.setOpenGnss(true);
        // This app must display its own mock fixes while testing route playback.
        locationOption.setEnableSimulateGnss(true);
        //可选，默认false，设置定位时是否需要海拔信息，默认不需要，除基础定位版本都可用
        locationOption.setIsNeedAltitude(false);
        return locationOption;
    }

    //地图上各按键的监听
    private MapPositionControls positionControls;

    private void initMapButton() {
        positionControls = new MapPositionControls(this, mBaiduMap, findViewById(R.id.map_position_controls));
        Button mapType = findViewById(R.id.map_type_toggle);
        mapType.setOnClickListener(v -> {
            boolean satellite = mBaiduMap.getMapType() != BaiduMap.MAP_TYPE_SATELLITE;
            mBaiduMap.setMapType(satellite ? BaiduMap.MAP_TYPE_SATELLITE : BaiduMap.MAP_TYPE_NORMAL);
            mapType.setText(satellite ? "地图" : "卫星");
            mapType.setContentDescription(satellite ? "切换到普通地图" : "切换到卫星地图");
        });
    }

    private void showCoordinateInput() {
            AlertDialog dialog;
            AlertDialog.Builder builder = new com.google.android.material.dialog.MaterialAlertDialogBuilder(MainActivity.this);
            builder.setTitle("请输入经度和纬度");
            View view = LayoutInflater.from(MainActivity.this).inflate(R.layout.location_input, null);
            builder.setView(view);
            dialog = builder.show();

            EditText dialog_lng = view.findViewById(R.id.joystick_longitude);
            EditText dialog_lat = view.findViewById(R.id.joystick_latitude);
            RadioButton rbBD = view.findViewById(R.id.pos_type_bd);

            Button btnGo = view.findViewById(R.id.input_position_ok);
            btnGo.setOnClickListener(v2 -> {
                String dialog_lng_str = dialog_lng.getText().toString();
                String dialog_lat_str = dialog_lat.getText().toString();

                if (TextUtils.isEmpty(dialog_lng_str) || TextUtils.isEmpty(dialog_lat_str)) {
                    GoUtils.DisplayToast(MainActivity.this,getResources().getString(R.string.app_error_input));
                } else {
                    double dialog_lng_double;
                    double dialog_lat_double;
                    try {
                        dialog_lng_double = Double.parseDouble(dialog_lng_str);
                        dialog_lat_double = Double.parseDouble(dialog_lat_str);
                        if (!Double.isFinite(dialog_lng_double) || !Double.isFinite(dialog_lat_double))
                            throw new NumberFormatException();
                    } catch (NumberFormatException e) {
                        GoUtils.DisplayToast(this, "请输入有效的经纬度数字"); return;
                    }

                    if (dialog_lng_double > 180.0 || dialog_lng_double < -180.0) {
                        GoUtils.DisplayToast(MainActivity.this,  getResources().getString(R.string.app_error_longitude));
                    } else {
                        if (dialog_lat_double > 90.0 || dialog_lat_double < -90.0) {
                            GoUtils.DisplayToast(MainActivity.this,  getResources().getString(R.string.app_error_latitude));
                        } else {
                            if (rbBD.isChecked()) {
                                mMarkLatLngMap = new LatLng(dialog_lat_double, dialog_lng_double);
                            } else {
                                double[] bdLonLat = MapUtils.wgs2bd09(dialog_lng_double, dialog_lat_double);
                                mMarkLatLngMap = new LatLng(bdLonLat[1], bdLonLat[0]);
                            }
                            mMarkName = "手动输入的坐标";

                            markMap();

                            MapStatusUpdate mapstatusupdate = MapStatusUpdateFactory.newLatLng(mMarkLatLngMap);
                            mBaiduMap.setMapStatus(mapstatusupdate);

                            dialog.dismiss();
                        }
                    }
                }
            });

            Button btnCancel = view.findViewById(R.id.input_position_cancel);
            btnCancel.setOnClickListener(v1 -> dialog.dismiss());
    }

    //标定选择的位置
    private void markMap() {
        if (mMarkLatLngMap != null) {
            MarkerOptions ooA = new MarkerOptions().position(mMarkLatLngMap).icon(mMapIndicator);
            mBaiduMap.clear();
            if (positionControls != null) positionControls.mapCleared();
            mBaiduMap.addOverlay(ooA);
        }
    }

    private void resetMap() {
        mBaiduMap.clear();
        if (positionControls != null) positionControls.mapCleared();
        mMarkLatLngMap = null;

        MyLocationData locData = new MyLocationData.Builder()
                .latitude(mCurrentLat)
                .longitude(mCurrentLon)
                .direction(mCurrentDirection)
                .build();
        mBaiduMap.setMyLocationData(locData);

        MapStatus.Builder builder = new MapStatus.Builder();
        builder.target(new LatLng(mCurrentLat, mCurrentLon)).zoom(18.0f);
        mBaiduMap.animateMapStatus(MapStatusUpdateFactory.newMapStatus(builder.build()));
    }

    // 在地图上显示位置
    public static boolean showLocation(String name, String bd09Longitude, String bd09Latitude) {
        boolean ret = true;

        try {
            if (!bd09Longitude.isEmpty() && !bd09Latitude.isEmpty()) {
                mMarkName = name;
                mMarkLatLngMap = new LatLng(Double.parseDouble(bd09Latitude), Double.parseDouble(bd09Longitude));
                MarkerOptions ooA = new MarkerOptions().position(mMarkLatLngMap).icon(mMapIndicator);
                mBaiduMap.clear();
                mBaiduMap.addOverlay(ooA);
                MapStatusUpdate mapstatusupdate = MapStatusUpdateFactory.newLatLng(mMarkLatLngMap);
                mBaiduMap.setMapStatus(mapstatusupdate);
            }
        } catch (Exception e) {
            ret = false;
            XLog.e("ERROR: showHistoryLocation");
        }

        return ret;
    }

    private void initGoBtn() {
        mButtonStart = findViewById(R.id.faBtnStart);
        mButtonStart.setOnClickListener(this::doGoLocation);
    }

    private void startGoLocation() {
        if (mRealLocationRequest != null) mRealLocationRequest.cancel();
        if (mRealLocationMode) {
            mRealLocationMode = false;
            mBaiduMap.setMyLocationEnabled(false); // Real and mock positions use separately labeled markers.
            mLocClient.start();
        }
        Intent serviceGoIntent = new Intent(MainActivity.this, ServiceGo.class);
        double[] latLng = MapUtils.bd2wgs(mMarkLatLngMap.longitude, mMarkLatLngMap.latitude);
        serviceGoIntent.putExtra(LNG_MSG_ID, latLng[0]);
        serviceGoIntent.putExtra(LAT_MSG_ID, latLng[1]);
        double alt = Double.parseDouble(sharedPreferences.getString("setting_altitude", "55.0"));
        serviceGoIntent.putExtra(ALT_MSG_ID, alt);

        startForegroundService(serviceGoIntent);
        mServiceBound = bindService(serviceGoIntent, mConnection, BIND_AUTO_CREATE);
        XLog.d("startForegroundService: ServiceGo");

        isMockServStart = true;
    }

    private void stopGoLocation() {
        if (mServiceBinder != null) mServiceBinder.stopMockLocation();
        mPendingRoutePlan = null;
        mHasRealFix = false;
        mRealState = "模拟已停止 · 等待真实位置";
        mPendingRoute = null;
        if (mServiceBound) { unbindService(mConnection); mServiceBound = false; }
        Intent serviceGoIntent = new Intent(MainActivity.this, ServiceGo.class);
        stopService(serviceGoIntent);
        isMockServStart = false;
        mServiceBinder = null;
    }

    private void doGoLocation(View v) {
        if (!isMockServStart && !PermissionSetupActivity.isReady(this)) {
            startActivity(new Intent(this, PermissionSetupActivity.class));
            return;
        }
        if (!GoUtils.isNetworkAvailable(this)) {
            GoUtils.DisplayToast(this, getResources().getString(R.string.app_error_network));
            return;
        }

        if (!GoUtils.isGpsOpened(this)) {
            GoUtils.showEnableGpsDialog(this);
            return;
        }

        if (isMockServStart) {
            if (mMarkLatLngMap == null) {
                stopGoLocation();
                Snackbar.make(v, "模拟位置已终止", Snackbar.LENGTH_LONG)
                        .setAction("Action", null).show();
                mButtonStart.setImageResource(R.drawable.ic_position);
            } else {
                double[] latLng = MapUtils.bd2wgs(mMarkLatLngMap.longitude, mMarkLatLngMap.latitude);
                double alt = Double.parseDouble(sharedPreferences.getString("setting_altitude", "55.0"));
                mServiceBinder.setPosition(latLng[0], latLng[1], alt);
                Snackbar.make(v, "已传送到新位置", Snackbar.LENGTH_LONG)
                        .setAction("Action", null).show();

                recordCurrentLocation(mMarkLatLngMap.longitude, mMarkLatLngMap.latitude);

                mBaiduMap.clear();

                if (positionControls != null) positionControls.mapCleared();
                mMarkLatLngMap = null;

                if (GoUtils.isWifiEnabled(MainActivity.this)) {
                    GoUtils.showDisableWifiDialog(MainActivity.this);
                }
            }
        } else if (mMarkLatLngMap == null) {
            Snackbar.make(v, "请先点击地图位置或者搜索位置", Snackbar.LENGTH_LONG).show();
        } else {
            startGoLocation();
            mButtonStart.setImageResource(R.drawable.ic_fly);
            Snackbar.make(v, "模拟位置已启动", Snackbar.LENGTH_LONG).show();

            recordCurrentLocation(mMarkLatLngMap.longitude, mMarkLatLngMap.latitude);
            mBaiduMap.clear();
            if (positionControls != null) positionControls.mapCleared();
            mMarkLatLngMap = null;

            if (GoUtils.isWifiEnabled(this)) GoUtils.showDisableWifiDialog(this);
        }
    }

    /*============================== 历史记录 相关 ==============================*/
    private void initStoreHistory() {
        try {
            // 定位历史
            DataBaseHistoryLocation dbLocation = new DataBaseHistoryLocation(getApplicationContext());
            mLocationHistoryDB = dbLocation.getWritableDatabase();
            // 搜索历史
            DataBaseHistorySearch dbHistory = new DataBaseHistorySearch(getApplicationContext());
            mSearchHistoryDB = dbHistory.getWritableDatabase();
        } catch (Exception e) {
            XLog.e("ERROR: sqlite init error");
        }
    }

    //获取查询历史
    private List<Map<String, Object>> getSearchHistory() {
        List<Map<String, Object>> data = new ArrayList<>();

        try {
            Cursor cursor = mSearchHistoryDB.query(DataBaseHistorySearch.TABLE_NAME, null,
                    DataBaseHistorySearch.DB_COLUMN_ID + " > ?", new String[] {"0"},
                    null, null, DataBaseHistorySearch.DB_COLUMN_TIMESTAMP + " DESC", null);

            while (cursor.moveToNext()) {
                Map<String, Object> searchHistoryItem = new HashMap<>();
                searchHistoryItem.put(DataBaseHistorySearch.DB_COLUMN_KEY, cursor.getString(1));
                searchHistoryItem.put(DataBaseHistorySearch.DB_COLUMN_DESCRIPTION, cursor.getString(2));
                searchHistoryItem.put(DataBaseHistorySearch.DB_COLUMN_TIMESTAMP, "" + cursor.getInt(3));
                searchHistoryItem.put(DataBaseHistorySearch.DB_COLUMN_IS_LOCATION, "" + cursor.getInt(4));
                searchHistoryItem.put(DataBaseHistorySearch.DB_COLUMN_LONGITUDE_CUSTOM, cursor.getString(7));
                searchHistoryItem.put(DataBaseHistorySearch.DB_COLUMN_LATITUDE_CUSTOM, cursor.getString(8));
                data.add(searchHistoryItem);
            }
            cursor.close();
        } catch (Exception e) {
            XLog.e("ERROR: getSearchHistory");
        }

        return data;
    }

    // Save coordinates immediately; resolve the optional address with the same Android SDK AK.
    private void recordCurrentLocation(double lng, double lat) {
        double[] wgs = MapUtils.bd2wgs(lng, lat);
        String fallbackName = TextUtils.isEmpty(mMarkName)
                ? getString(R.string.history_location_default_name) : mMarkName;
        ContentValues values = new ContentValues();
        values.put(DataBaseHistoryLocation.DB_COLUMN_LOCATION, fallbackName);
        values.put(DataBaseHistoryLocation.DB_COLUMN_LONGITUDE_WGS84, String.valueOf(wgs[0]));
        values.put(DataBaseHistoryLocation.DB_COLUMN_LATITUDE_WGS84, String.valueOf(wgs[1]));
        values.put(DataBaseHistoryLocation.DB_COLUMN_TIMESTAMP, System.currentTimeMillis() / 1000);
        values.put(DataBaseHistoryLocation.DB_COLUMN_LONGITUDE_CUSTOM, Double.toString(lng));
        values.put(DataBaseHistoryLocation.DB_COLUMN_LATITUDE_CUSTOM, Double.toString(lat));
        long rowId = DataBaseHistoryLocation.saveHistoryLocation(mLocationHistoryDB, values);
        if (rowId < 0) return;

        GeoCoder lookup = GeoCoder.newInstance();
        mHistoryGeocoders.add(lookup);
        lookup.setOnGetGeoCodeResultListener(new OnGetGeoCoderResultListener() {
            @Override
            public void onGetGeoCodeResult(GeoCodeResult result) {
                // This lookup only issues reverse-geocoding requests.
            }

            @Override
            public void onGetReverseGeoCodeResult(ReverseGeoCodeResult result) {
                try {
                    if (result != null && result.error == SearchResult.ERRORNO.NO_ERROR
                            && !TextUtils.isEmpty(result.getAddress()) && mLocationHistoryDB.isOpen()) {
                        DataBaseHistoryLocation.updateHistoryLocation(
                                mLocationHistoryDB, Long.toString(rowId), result.getAddress());
                        XLog.i("HISTORY: address resolved with Android SDK");
                    }
                } finally {
                    mHistoryGeocoders.remove(lookup);
                    lookup.destroy();
                }
            }
        });
        if (!lookup.reverseGeoCode(new ReverseGeoCodeOption().location(new LatLng(lat, lng)))) {
            mHistoryGeocoders.remove(lookup);
            lookup.destroy();
        }
    }

    /*============================== SearchView 相关 ==============================*/
    private void initSearchView() {
        mSearchLayout = findViewById(R.id.search_linear);
        mHistoryLayout = findViewById(R.id.search_history_linear);

        mSearchList = findViewById(R.id.search_list_view);
        mSearchList.setOnItemClickListener((parent, view, position, id) -> {
            String lng = ((TextView) view.findViewById(R.id.poi_longitude)).getText().toString();
            String lat = ((TextView) view.findViewById(R.id.poi_latitude)).getText().toString();
            mMarkName = ((TextView) view.findViewById(R.id.poi_name)).getText().toString();
            mMarkLatLngMap = new LatLng(Double.parseDouble(lat), Double.parseDouble(lng));
            MapStatusUpdate mapstatusupdate = MapStatusUpdateFactory.newLatLng(mMarkLatLngMap);
            mBaiduMap.setMapStatus(mapstatusupdate);

            markMap();

            double[] latLng = MapUtils.bd2wgs(mMarkLatLngMap.longitude, mMarkLatLngMap.latitude);

            // mSearchList.setVisibility(View.GONE);
            //搜索历史 插表参数
            ContentValues contentValues = new ContentValues();
            contentValues.put(DataBaseHistorySearch.DB_COLUMN_KEY, mMarkName);
            contentValues.put(DataBaseHistorySearch.DB_COLUMN_DESCRIPTION, ((TextView) view.findViewById(R.id.poi_address)).getText().toString());
            contentValues.put(DataBaseHistorySearch.DB_COLUMN_IS_LOCATION, DataBaseHistorySearch.DB_SEARCH_TYPE_RESULT);
            contentValues.put(DataBaseHistorySearch.DB_COLUMN_LONGITUDE_CUSTOM, lng);
            contentValues.put(DataBaseHistorySearch.DB_COLUMN_LATITUDE_CUSTOM, lat);
            contentValues.put(DataBaseHistorySearch.DB_COLUMN_LONGITUDE_WGS84, String.valueOf(latLng[0]));
            contentValues.put(DataBaseHistorySearch.DB_COLUMN_LATITUDE_WGS84, String.valueOf(latLng[1]));
            contentValues.put(DataBaseHistorySearch.DB_COLUMN_TIMESTAMP, System.currentTimeMillis() / 1000);

            DataBaseHistorySearch.saveHistorySearch(mSearchHistoryDB, contentValues);
            mSearchLayout.setVisibility(View.INVISIBLE);
            searchItem.collapseActionView();
        });
        //搜索历史列表的点击监听
        mSearchHistoryList = findViewById(R.id.search_history_list_view);
        mSearchHistoryList.setOnItemClickListener((parent, view, position, id) -> {
            String searchDescription = ((TextView) view.findViewById(R.id.search_description)).getText().toString();
            String searchKey = ((TextView) view.findViewById(R.id.search_key)).getText().toString();
            String searchIsLoc = ((TextView) view.findViewById(R.id.search_isLoc)).getText().toString();

            //如果是定位搜索
            if (searchIsLoc.equals("1")) {
                String lng = ((TextView) view.findViewById(R.id.search_longitude)).getText().toString();
                String lat = ((TextView) view.findViewById(R.id.search_latitude)).getText().toString();
                // mMarkName = ((TextView) view.findViewById(R.id.poi_name)).getText().toString();
                mMarkLatLngMap = new LatLng(Double.parseDouble(lat), Double.parseDouble(lng));
                MapStatusUpdate mapstatusupdate = MapStatusUpdateFactory.newLatLng(mMarkLatLngMap);
                mBaiduMap.setMapStatus(mapstatusupdate);

                markMap();

                double[] latLng = MapUtils.bd2wgs(mMarkLatLngMap.longitude, mMarkLatLngMap.latitude);

                //设置列表不可见
                mHistoryLayout.setVisibility(View.INVISIBLE);
                searchItem.collapseActionView();
                //更新表
                ContentValues contentValues = new ContentValues();
                contentValues.put(DataBaseHistorySearch.DB_COLUMN_KEY, searchKey);
                contentValues.put(DataBaseHistorySearch.DB_COLUMN_DESCRIPTION, searchDescription);
                contentValues.put(DataBaseHistorySearch.DB_COLUMN_IS_LOCATION, DataBaseHistorySearch.DB_SEARCH_TYPE_RESULT);
                contentValues.put(DataBaseHistorySearch.DB_COLUMN_LONGITUDE_CUSTOM, lng);
                contentValues.put(DataBaseHistorySearch.DB_COLUMN_LATITUDE_CUSTOM, lat);
                contentValues.put(DataBaseHistorySearch.DB_COLUMN_LONGITUDE_WGS84, String.valueOf(latLng[0]));
                contentValues.put(DataBaseHistorySearch.DB_COLUMN_LATITUDE_WGS84, String.valueOf(latLng[1]));
                contentValues.put(DataBaseHistorySearch.DB_COLUMN_TIMESTAMP, System.currentTimeMillis() / 1000);

                DataBaseHistorySearch.saveHistorySearch(mSearchHistoryDB, contentValues);
            } else if (searchIsLoc.equals("0")) { //如果仅仅是搜索
                try {
                    searchView.setQuery(searchKey, true);
                } catch (Exception e) {
                    GoUtils.DisplayToast(this, getResources().getString(R.string.app_error_search));
                    XLog.e(getResources().getString(R.string.app_error_search));
                }
            } else {
                XLog.e(getResources().getString(R.string.app_error_param));
            }
        });
        mSearchHistoryList.setOnItemLongClickListener((parent, view, position, id) -> {
            new com.google.android.material.dialog.MaterialAlertDialogBuilder(MainActivity.this)
                    .setTitle("警告")//这里是表头的内容
                    .setMessage("确定要删除该项搜索记录吗?")//这里是中间显示的具体信息
                    .setPositiveButton("确定",(dialog, which) -> {
                        String searchKey = ((TextView) view.findViewById(R.id.search_key)).getText().toString();

                        try {
                            mSearchHistoryDB.delete(DataBaseHistorySearch.TABLE_NAME, DataBaseHistorySearch.DB_COLUMN_KEY + " = ?", new String[] {searchKey});
                            //删除成功
                            //展示搜索历史
                            List<Map<String, Object>> data = getSearchHistory();

                            if (!data.isEmpty()) {
                                SimpleAdapter simAdapt = new SimpleAdapter(
                                        MainActivity.this,
                                        data,
                                        R.layout.search_item,
                                        new String[] {DataBaseHistorySearch.DB_COLUMN_KEY,
                                                DataBaseHistorySearch.DB_COLUMN_DESCRIPTION,
                                                DataBaseHistorySearch.DB_COLUMN_TIMESTAMP,
                                                DataBaseHistorySearch.DB_COLUMN_IS_LOCATION,
                                                DataBaseHistorySearch.DB_COLUMN_LONGITUDE_CUSTOM,
                                                DataBaseHistorySearch.DB_COLUMN_LATITUDE_CUSTOM}, // 与下面数组元素要一一对应
                                        new int[] {R.id.search_key, R.id.search_description, R.id.search_timestamp, R.id.search_isLoc, R.id.search_longitude, R.id.search_latitude});
                                mSearchHistoryList.setAdapter(simAdapt);
                                mHistoryLayout.setVisibility(View.VISIBLE);
                            }
                        } catch (Exception e) {
                            XLog.e("ERROR: delete database error");
                            GoUtils.DisplayToast(MainActivity.this,getResources().getString(R.string.history_delete_error));
                        }
                    })
                    .setNegativeButton("取消",
                            (dialog, which) -> {
                            })
                    .show();
            return true;
        });
        //设置搜索建议返回值监听
        mSuggestionSearch = SuggestionSearch.newInstance();
        mSuggestionSearch.setOnGetSuggestionResultListener(suggestionResult -> {
            if (suggestionResult == null || suggestionResult.getAllSuggestions() == null) {
                GoUtils.DisplayToast(this,getResources().getString(R.string.app_search_null));
            } else {
                List<Map<String, Object>> data = getMapList(suggestionResult);

                SimpleAdapter simAdapt = new SimpleAdapter(
                        MainActivity.this,
                        data,
                        R.layout.search_poi_item,
                        new String[] {POI_NAME, POI_ADDRESS, POI_LONGITUDE, POI_LATITUDE}, // 与下面数组元素要一一对应
                        new int[] {R.id.poi_name, R.id.poi_address, R.id.poi_longitude, R.id.poi_latitude});
                mSearchList.setAdapter(simAdapt);
                // mSearchList.setVisibility(View.VISIBLE);
                mSearchLayout.setVisibility(View.VISIBLE);
            }
        });
    }

    @NonNull
    private static List<Map<String, Object>> getMapList(SuggestionResult suggestionResult) {
        List<Map<String, Object>> data = new ArrayList<>();
        int retCnt = suggestionResult.getAllSuggestions().size();

        for (int i = 0; i < retCnt; i++) {
            if (suggestionResult.getAllSuggestions().get(i).pt == null) {
                continue;
            }

            Map<String, Object> poiItem = new HashMap<>();
            poiItem.put(POI_NAME, suggestionResult.getAllSuggestions().get(i).key);
            poiItem.put(POI_ADDRESS, suggestionResult.getAllSuggestions().get(i).city + " " + suggestionResult.getAllSuggestions().get(i).district);
            poiItem.put(POI_LONGITUDE, "" + suggestionResult.getAllSuggestions().get(i).pt.longitude);
            poiItem.put(POI_LATITUDE, "" + suggestionResult.getAllSuggestions().get(i).pt.latitude);
            data.add(poiItem);
        }
        return data;
    }

    /*============================== 更新 相关 ==============================*/
    private void initUpdateVersion() {
        mDownloadManager =(DownloadManager) MainActivity.this.getSystemService(DOWNLOAD_SERVICE);

        // 用于监听下载完成后，转到安装界面
        mDownloadBdRcv = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                installNewVersion();
            }
        };
        registerReceiver(mDownloadBdRcv, new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE));
    }

    private void checkUpdateVersion(boolean result) {
        String mapApiUrl = "https://api.github.com/repos/zcshou/gogogo/releases/latest";

        okhttp3.Request request = new okhttp3.Request.Builder().url(mapApiUrl).get().build();
        final Call call = mOkHttpClient.newCall(request);
        call.enqueue(new Callback() {
            @Override
            public void onFailure(@NonNull Call call, @NonNull IOException e) {
                XLog.i("更新检测失败");
            }

            @Override
            public void onResponse(@NonNull Call call, @NonNull okhttp3.Response response) throws IOException {
                ResponseBody responseBody = response.body();
                if (responseBody != null) {
                    String resp = responseBody.string();
                    // 注意，该请求在子线程，不能直接操作界面
                    runOnUiThread(() -> {
                        try {
                            JSONObject getRetJson = new JSONObject(resp);
                            String curVersion = GoUtils.getVersionName(MainActivity.this);

                            if (curVersion != null
                                    && (!getRetJson.getString("name").contains(curVersion)
                                    || !getRetJson.getString("tag_name").contains(curVersion))) {
                                final android.app.AlertDialog alertDialog = new android.app.AlertDialog.Builder(MainActivity.this).create();
                                alertDialog.show();
                                alertDialog.setCancelable(false);
                                Window window = alertDialog.getWindow();
                                if (window != null) {
                                    window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);      // 防止出现闪屏
                                    window.setContentView(R.layout.update);
                                    window.setGravity(Gravity.CENTER);
                                    window.setWindowAnimations(R.style.DialogAnimFadeInFadeOut);

                                    TextView updateTitle = window.findViewById(R.id.update_title);
                                    updateTitle.setText(getRetJson.getString("name"));
                                    TextView updateTime = window.findViewById(R.id.update_time);
                                    updateTime.setText(getRetJson.getString("created_at"));
                                    TextView updateCommit = window.findViewById(R.id.update_commit);
                                    updateCommit.setText(getRetJson.getString("target_commitish"));

                                    TextView updateContent = window.findViewById(R.id.update_content);
                                    final Markwon markwon = Markwon.create(MainActivity.this);
                                    markwon.setMarkdown(updateContent, getRetJson.getString("body"));

                                    Button updateCancel = window.findViewById(R.id.update_ignore);
                                    updateCancel.setOnClickListener(v -> alertDialog.cancel());

                                    /* 这里用来保存下载地址 */
                                    JSONArray jsonArray = new JSONArray(getRetJson.getString("assets"));
                                    JSONObject jsonObject = jsonArray.getJSONObject(0);
                                    String download_url = jsonObject.getString("browser_download_url");
                                    mUpdateFilename = jsonObject.getString("name");

                                    Button updateAgree = window.findViewById(R.id.update_agree);
                                    updateAgree.setOnClickListener(v -> {
                                        alertDialog.cancel();
                                        GoUtils.DisplayToast(MainActivity.this, getResources().getString(R.string.update_downloading));
                                        downloadNewVersion(download_url);
                                    });
                                }
                            } else {
                                if (result) {
                                    GoUtils.DisplayToast(MainActivity.this, getResources().getString(R.string.update_last));
                                }
                            }
                        } catch (JSONException e) {
                            XLog.e("ERROR: resolve json");
                        }
                    });
                }
            }
        });
    }

    private void downloadNewVersion(String url) {
        if (mDownloadManager == null) {
            return;
        }

        DownloadManager.Request request = new DownloadManager.Request(Uri.parse(url));
        request.setAllowedOverRoaming(false);
        request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
        request.setTitle(GoUtils.getAppName(this));
        request.setDescription("正在下载新版本...");
        request.setMimeType("application/vnd.android.package-archive");

        // DownloadManager不会覆盖已有的同名文件，需要自己来删除已存在的文件
        File file = new File(getExternalFilesDir("Updates"), mUpdateFilename);
        if (file.exists()) {
            if(!file.delete()) {
                return;
            }
        }
        request.setDestinationUri(Uri.fromFile(file));

        mDownloadId = mDownloadManager.enqueue(request);
    }

    private void installNewVersion() {
        Intent install = new Intent(Intent.ACTION_VIEW);
        Uri downloadFileUri = mDownloadManager.getUriForDownloadedFile(mDownloadId);
        File file = new File(getExternalFilesDir("Updates"), mUpdateFilename);
        if (downloadFileUri != null) {
            install.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            // 在Broadcast中启动活动需要添加Intent.FLAG_ACTIVITY_NEW_TASK
            install.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            install.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);    //添加这一句表示对目标应用临时授权该Uri所代表的文件
            install.addCategory("android.intent.category.DEFAULT");
            install.setDataAndType(ShareUtils.getUriFromFile(MainActivity.this, file), "application/vnd.android.package-archive");
            startActivity(install);
        } else {
            Intent intent = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName()));
            intent.addCategory("android.intent.category.DEFAULT");
            startActivity(intent);
        }
    }
}
