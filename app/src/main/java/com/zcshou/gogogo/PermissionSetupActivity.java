package com.zcshou.gogogo;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.MenuItem;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.preference.PreferenceManager;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.zcshou.service.ServiceGo;
import com.zcshou.utils.GoUtils;

/** Moves through the permissions and settings that the user can grant on this device. */
public final class PermissionSetupActivity extends BaseActivity {
    private static final String LOCATION_REQUESTED = "setup_location_requested";
    private static final String OVERLAY_AFTER_LOCATION = "setup_overlay_after_location";

    private Button next;
    private TextView checklist;
    private TextView instruction;
    private boolean locationRequested;
    private boolean overlayAfterLocation;
    private final DeveloperOptionsGuide guide = DeveloperOptionsGuide.current();
    private final ActivityResultLauncher<String[]> locationRequest =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(),
                    result -> finishLocationRequest());
    private final ActivityResultLauncher<Intent> locationSettings =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(),
                    result -> finishLocationRequest());
    private final ActivityResultLauncher<Intent> overlaySettings =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(),
                    result -> finishOverlayRequest());

    static boolean isReady(Context context) {
        return GoUtils.hasLocationPermission(context) && GoUtils.isGpsOpened(context)
                && GoUtils.isAllowMockLocation(context);
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_permission_setup);
        setTitle("一键授权");
        if (getSupportActionBar() != null) getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        next = findViewById(R.id.permission_setup_next);
        checklist = findViewById(R.id.permission_setup_checklist);
        instruction = findViewById(R.id.permission_setup_instruction);
        locationRequested = state != null && state.getBoolean(LOCATION_REQUESTED);
        overlayAfterLocation = state != null && state.getBoolean(OVERLAY_AFTER_LOCATION);
        CheckBox selectLocation = findViewById(R.id.permission_setup_select_location);
        CheckBox selectOverlay = findViewById(R.id.permission_setup_select_overlay);
        findViewById(R.id.permission_setup_apply).setOnClickListener(v ->
                applySelected(selectLocation.isChecked(), selectOverlay.isChecked()));
        findViewById(R.id.permission_setup_tutorial).setOnClickListener(v -> showDeveloperGuide());
    }

    @Override protected void onResume() {
        super.onResume();
        refresh();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putBoolean(LOCATION_REQUESTED, locationRequested);
        state.putBoolean(OVERLAY_AFTER_LOCATION, overlayAfterLocation);
        super.onSaveInstanceState(state);
    }

    @Override public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void refresh() {
        boolean location = GoUtils.hasLocationPermission(this);
        boolean gps = GoUtils.isGpsOpened(this);
        boolean mock = GoUtils.isAllowMockLocation(this);
        boolean overlay = Settings.canDrawOverlays(this) && PreferenceManager.getDefaultSharedPreferences(this)
                .getBoolean(ServiceGo.FLOATING_CONTROLS_KEY, false);
        checklist.setText(status("应用定位权限", location) + "\n"
                + status("手机定位", gps) + "\n" + status("模拟定位应用", mock)
                + "\n悬浮快捷按钮 · " + (overlay ? "已开启" : "未开启（可选）"));

        if (!location) {
            if (needsLocationSettings()) {
                showStep("在应用信息中进入「权限 → 位置」，选择「仅在使用期间允许」。",
                        "打开应用权限设置", () -> requestLocation(false));
            } else {
                showStep("允许使用期间访问位置，用于在地图上查看当前位置。",
                        "允许定位", () -> requestLocation(false));
            }
        } else if (!gps) {
            showStep("在系统设置中打开「使用位置信息」，然后返回本页。",
                    "打开手机定位设置", () -> openSettings(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)));
        } else if (mock) {
            showStep("定位所需权限已就绪。返回后可以选择位置或路线。", "完成", this::finish);
        } else if (!GoUtils.isDeveloperOptionsEnabled(this)) {
            showStep(guide.device + "\n" + guide.enable + "\n开启后返回本页。",
                    "打开关于手机", () -> openSettings(new Intent(Settings.ACTION_DEVICE_INFO_SETTINGS)));
        } else {
            showStep(guide.path + "\n" + mockAppInstruction(),
                    "打开开发者选项", () -> openSettings(new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)));
        }
    }

    private void applySelected(boolean location, boolean overlay) {
        if (location && !GoUtils.hasLocationPermission(this)) {
            requestLocation(overlay);
        } else if (overlay) {
            requestOverlay();
        } else {
            GoUtils.DisplayToast(this, location ? "应用定位权限已就绪" : "请选择要处理的项目");
        }
    }

    private boolean needsLocationSettings() {
        return locationRequested
                && !shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_COARSE_LOCATION)
                && !shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION);
    }

    private void requestLocation(boolean thenOverlay) {
        overlayAfterLocation = thenOverlay;
        if (needsLocationSettings()) {
            if (!launchSettings(locationSettings, new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", getPackageName(), null)))) overlayAfterLocation = false;
            return;
        }
        locationRequested = true;
        locationRequest.launch(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION});
    }

    private void finishLocationRequest() {
        boolean continueWithOverlay = overlayAfterLocation && GoUtils.hasLocationPermission(this);
        overlayAfterLocation = false;
        refresh();
        if (continueWithOverlay) requestOverlay();
    }

    private void requestOverlay() {
        if (Settings.canDrawOverlays(this)) {
            finishOverlayRequest();
            return;
        }
        GoUtils.DisplayToast(this, "在系统列表中选择「" + getString(R.string.app_name) + "」并允许悬浮显示");
        launchSettings(overlaySettings, new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.fromParts("package", getPackageName(), null)));
    }

    private void finishOverlayRequest() {
        if (Settings.canDrawOverlays(this)) {
            PreferenceManager.getDefaultSharedPreferences(this).edit()
                    .putBoolean(ServiceGo.FLOATING_CONTROLS_KEY, true).apply();
            GoUtils.DisplayToast(this, "悬浮快捷按钮已开启");
        }
        refresh();
    }

    private boolean launchSettings(ActivityResultLauncher<Intent> launcher, Intent intent) {
        try {
            launcher.launch(intent);
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            GoUtils.DisplayToast(this, "此手机无法直接打开该页面，请从系统设置进入");
            return false;
        }
    }

    private void showDeveloperGuide() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(guide.device + " · 开发者选项")
                .setMessage(guide.enable + "\n\n" + guide.path + "\n" + mockAppInstruction()
                        + "\n\n系统版本不同，菜单名称可能略有差异。")
                .setNeutralButton("官方说明", (dialog, which) ->
                        openSettings(new Intent(Intent.ACTION_VIEW, Uri.parse(guide.source))))
                .setPositiveButton("知道了", null)
                .show();
    }

    private String mockAppInstruction() {
        return "找到「选择模拟位置信息应用」，选择「" + getString(R.string.app_name) + "」，然后返回本页。";
    }

    private String status(String label, boolean ready) {
        return label + (ready ? " · 已就绪" : " · 待设置");
    }

    private void showStep(String text, String button, Runnable action) {
        instruction.setText(text);
        next.setText(button);
        next.setOnClickListener(v -> action.run());
    }

    private void openSettings(Intent intent) {
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException e) {
            GoUtils.DisplayToast(this, "无法打开对应的设置页，请在系统设置中搜索该选项");
            try {
                startActivity(new Intent(Settings.ACTION_SETTINGS));
            } catch (ActivityNotFoundException | SecurityException ignored) {
                // The instruction remains visible for devices without a settings handler.
            }
        }
    }
}
