package com.zcshou.gogogo;

import android.os.Bundle;
import android.content.Intent;
import android.provider.Settings;
import android.text.InputType;

import androidx.preference.EditTextPreference;
import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.SwitchPreferenceCompat;

import com.baidu.mapapi.SDKInitializer;
import com.elvishew.xlog.XLog;
import com.zcshou.utils.GoUtils;
import com.zcshou.service.ServiceGo;

import java.util.Objects;

public class FragmentSettings extends PreferenceFragmentCompat {

    @Override
    public void onResume() {
        super.onResume();
        SwitchPreferenceCompat floating = findPreference(ServiceGo.FLOATING_CONTROLS_KEY);
        if (floating != null && floating.isChecked() && !Settings.canDrawOverlays(requireContext())) {
            floating.setChecked(false);
        }
    }

    // Set a non-empty decimal EditTextPreference
    private void setupDecimalEditTextPreference(EditTextPreference preference) {
        if (preference != null) {
            preference.setSummaryProvider((Preference.SummaryProvider<EditTextPreference>) EditTextPreference::getText);
            preference.setOnBindEditTextListener(editText -> {
                editText.setInputType(InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_CLASS_NUMBER);
                editText.setSelection(editText.length());
            });
            preference.setOnPreferenceChangeListener((pref, newValue) -> {
                if (newValue.toString().trim().isEmpty()) {
                    GoUtils.DisplayToast(this.getContext(), getResources().getString(R.string.app_error_input_null));
                    return false;
                }
                return true;
            });
        }
    }

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        // Load the preferences from an XML resource
        addPreferencesFromResource(R.xml.preferences_main);
        findPreference("setting_developer_options").setOnPreferenceClickListener(preference -> {
            try { startActivity(new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)); }
            catch (android.content.ActivityNotFoundException e) { GoUtils.DisplayToast(requireContext(), "未找到开发者选项，请从系统设置打开"); }
            return true;
        });
        findPreference("setting_primary_color").setOnPreferenceClickListener(preference -> {
            startActivity(new Intent(requireContext(), ThemeColorActivity.class));
            return true;
        });

        findPreference("setting_check_update").setOnPreferenceClickListener(preference -> {
            startActivity(new Intent(requireContext(), MainActivity.class).putExtra("settings_check_update", true));
            return true;
        });
        findPreference("setting_feedback").setOnPreferenceClickListener(preference -> {
            com.zcshou.utils.ShareUtils.shareFile(requireContext(), new java.io.File(
                    requireContext().getExternalFilesDir("Logs"), GoApplication.LOG_FILE_NAME), preference.getTitle().toString());
            return true;
        });
        findPreference("setting_contact").setOnPreferenceClickListener(preference -> {
            startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://gitee.com/itexp/gogogo/issues")));
            return true;
        });

        Preference customIcon = findPreference("setting_custom_desktop_icon");
        if (customIcon != null) customIcon.setOnPreferenceClickListener(preference -> {
            startActivity(new Intent(requireContext(), IconCustomizationActivity.class));
            return true;
        });

        SwitchPreferenceCompat floating = findPreference(ServiceGo.FLOATING_CONTROLS_KEY);
        if (floating != null) {
            floating.setOnPreferenceChangeListener((preference, newValue) -> {
                if (Boolean.TRUE.equals(newValue) && !Settings.canDrawOverlays(requireContext())) {
                    GoUtils.showEnableFloatWindowDialog(requireContext());
                    return false;
                }
                return true;
            });
        }

        ListPreference pfJoystick = findPreference("setting_joystick_type");
        if (pfJoystick != null) {
            // 使用自定义 SummaryProvider
            pfJoystick.setSummaryProvider((Preference.SummaryProvider<ListPreference>) preference -> Objects.requireNonNull(preference.getEntry()));
            pfJoystick.setOnPreferenceChangeListener((preference, newValue) -> !newValue.toString().trim().isEmpty());
        }

        EditTextPreference pfWalk = findPreference("setting_walk");
        setupDecimalEditTextPreference(pfWalk);

        EditTextPreference pfRun = findPreference("setting_run");
        setupDecimalEditTextPreference(pfRun);

        EditTextPreference pfBike = findPreference("setting_bike");
        setupDecimalEditTextPreference(pfBike);

        EditTextPreference pfAltitude = findPreference("setting_altitude");
        setupDecimalEditTextPreference(pfAltitude);

        EditTextPreference pfLatOffset = findPreference("setting_lat_max_offset");
        setupDecimalEditTextPreference(pfLatOffset);

        EditTextPreference pfLonOffset = findPreference("setting_lon_max_offset");
        setupDecimalEditTextPreference(pfLonOffset);

        SwitchPreferenceCompat pLog = findPreference("setting_log_off");
        if (pLog != null) {
            pLog.setOnPreferenceChangeListener((preference, newValue) -> {
                if(((SwitchPreferenceCompat) preference).isChecked() != (Boolean) newValue) {
                    XLog.d(preference.getKey() + newValue);

                    if (Boolean.parseBoolean(newValue.toString())) {
                        XLog.d("on");
                    } else {
                        XLog.d("off");
                    }
                    return true;
                } else {
                    return false;
                }
            });
        }

        EditTextPreference pfPosHisValid = findPreference("setting_history_expiration");
        setupDecimalEditTextPreference(pfPosHisValid);

        // 设置版本号
        String verName;
        verName = GoUtils.getVersionName(FragmentSettings.this.getContext());
        Preference pfVersion = findPreference("setting_version");
        if (pfVersion != null) {
            pfVersion.setSummary(verName);
        }
    }
}
