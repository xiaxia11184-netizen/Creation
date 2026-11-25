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
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import com.zcshou.utils.GoUtils;

/** Moves through the permissions and settings that the user can grant on this device. */
public final class PermissionSetupActivity extends BaseActivity {
    private static final String LOCATION_REQUESTED = "setup_location_requested";

    private Button next;
    private TextView checklist;
    private TextView instruction;
    private boolean locationRequested;
    private final ActivityResultLauncher<String[]> locationRequest =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(),
                    result -> refresh());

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
    }

    @Override protected void onResume() {
        super.onResume();
        refresh();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putBoolean(LOCATION_REQUESTED, locationRequested);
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
        checklist.setText(status("应用定位权限", location) + "\n"
                + status("手机定位", gps) + "\n" + status("模拟定位应用", mock));

        if (!location) {
            boolean needsSettings = locationRequested
                    && !shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_COARSE_LOCATION)
                    && !shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION);
            if (needsSettings) {
                showStep("在应用信息中进入「权限 → 位置」，选择「仅在使用期间允许」。",
                        "打开应用权限设置", () -> openSettings(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", getPackageName(), null))));
            } else {
                showStep("允许使用期间访问位置，用于在地图上查看当前位置。",
                        "允许定位", () -> {
                            locationRequested = true;
                            locationRequest.launch(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION});
                        });
            }
        } else if (!gps) {
            showStep("在系统设置中打开「使用位置信息」，然后返回本页。",
                    "打开手机定位设置", () -> openSettings(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)));
        } else if (mock) {
            showStep("所需权限已就绪。返回后可以选择位置或路线。", "完成", this::finish);
        } else if (!GoUtils.isDeveloperOptionsEnabled(this)) {
            showStep("在「关于手机」中连续点击版本号，直到系统提示已打开开发者选项。"
                            + "小米手机通常显示为「OS 版本」。完成后返回本页。",
                    "打开关于手机", () -> openSettings(new Intent(Settings.ACTION_DEVICE_INFO_SETTINGS)));
        } else {
            showStep("在开发者选项中找到「选择模拟位置信息应用」，选择「"
                            + getString(R.string.app_name) + "」，然后返回本页。",
                    "打开开发者选项", () -> openSettings(new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)));
        }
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
