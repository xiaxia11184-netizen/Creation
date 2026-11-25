package com.zcshou.gogogo;

import android.os.Bundle;
import android.content.Intent;
import android.provider.Settings;

import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.SwitchPreferenceCompat;

import com.zcshou.utils.GoUtils;
import com.zcshou.service.ServiceGo;


public class FragmentSettings extends PreferenceFragmentCompat {

    @Override
    public void onResume() {
        super.onResume();
        SwitchPreferenceCompat floating = findPreference(ServiceGo.FLOATING_CONTROLS_KEY);
        if (floating != null && floating.isChecked() && !Settings.canDrawOverlays(requireContext())) {
            floating.setChecked(false);
        }
    }

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        setPreferencesFromResource(R.xml.preferences_user, rootKey);
        findPreference("setting_developer_options").setOnPreferenceClickListener(preference -> {
            try { startActivity(new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)); }
            catch (android.content.ActivityNotFoundException e) { GoUtils.DisplayToast(requireContext(), "未找到开发者选项，请从系统设置打开"); }
            return true;
        });
        findPreference("setting_primary_color").setOnPreferenceClickListener(preference -> {
            startActivity(new Intent(requireContext(), ThemeColorActivity.class));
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

        // 设置版本号
        String verName;
        verName = GoUtils.getVersionName(FragmentSettings.this.getContext());
        Preference pfVersion = findPreference("setting_version");
        if (pfVersion != null) {
            pfVersion.setSummary(verName);
        }
    }
}
