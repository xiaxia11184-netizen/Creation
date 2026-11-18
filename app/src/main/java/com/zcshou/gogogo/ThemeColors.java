package com.zcshou.gogogo;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.RadioButton;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.preference.PreferenceManager;
import com.google.android.material.floatingactionbutton.FloatingActionButton;

/** Apply palette overlays and refresh existing views without recreating a location-owning activity. */
final class ThemeColors {
    static final String KEY = "app_primary_palette";
    static final String[] NAMES = {"青绿（默认）", "海蓝", "鸢紫", "玫粉", "琥珀", "岩灰"};
    static final int[] COLORS = {0xff008577, 0xff1565c0, 0xff7040a0, 0xffad2865, 0xffb85c00, 0xff455a64};
    private static final int[] STYLES = {R.style.PaletteGreen, R.style.PaletteBlue, R.style.PalettePurple,
            R.style.PalettePink, R.style.PaletteOrange, R.style.PaletteSlate};
    static int selected(Context context) {
        int index = PreferenceManager.getDefaultSharedPreferences(context).getInt(KEY, 0);
        return index >= 0 && index < COLORS.length ? index : 0;
    }
    static void applyStyle(Context context) { context.getTheme().applyStyle(STYLES[selected(context)], true); }
    static void apply(AppCompatActivity activity) {
        applyStyle(activity);
        int color = COLORS[selected(activity)];
        activity.getWindow().setStatusBarColor(0xfff4f6f9);
        androidx.core.view.WindowInsetsControllerCompat systemBars =
                androidx.core.view.WindowCompat.getInsetsController(activity.getWindow(), activity.getWindow().getDecorView());
        systemBars.setAppearanceLightStatusBars(true);
        systemBars.show(androidx.core.view.WindowInsetsCompat.Type.statusBars());
        if (activity.getSupportActionBar() != null)
            activity.getSupportActionBar().setBackgroundDrawable(new ColorDrawable(color));
        tint(activity.findViewById(android.R.id.content), color);
    }
    private static void tint(View view, int color) {
        if (view == null) return;
        ColorStateList accent = new ColorStateList(new int[][]{
                {-android.R.attr.state_enabled}, {android.R.attr.state_checked}, {}},
                new int[]{0xffbdbdbd, color, 0xff757575});
        if (view instanceof Toolbar) {
            Toolbar bar = (Toolbar) view;
            android.graphics.drawable.GradientDrawable surface = new android.graphics.drawable.GradientDrawable();
            boolean mapSearch = view.getId() == R.id.toolbar;
            int ink = mapSearch ? 0xff33475a : Color.WHITE;
            surface.setColor(mapSearch ? Color.WHITE : color);
            surface.setCornerRadius(20 * view.getResources().getDisplayMetrics().density);
            bar.setBackground(surface); bar.setTitleTextColor(ink);
            if (bar.getNavigationIcon() != null) bar.getNavigationIcon().mutate().setTint(ink);
            if (bar.getOverflowIcon() != null) bar.getOverflowIcon().mutate().setTint(Color.WHITE);
        } else if (view instanceof FloatingActionButton) {
            ((FloatingActionButton) view).setBackgroundTintList(ColorStateList.valueOf(color));
        } else if (view instanceof CompoundButton) {
            ((CompoundButton) view).setButtonTintList(accent);
            if (view instanceof RadioButton) ((RadioButton) view).setTextColor(color);
            if (view instanceof androidx.appcompat.widget.SwitchCompat) {
                androidx.appcompat.widget.SwitchCompat toggle = (androidx.appcompat.widget.SwitchCompat) view;
                toggle.setThumbTintList(accent);
                toggle.setTrackTintList(new ColorStateList(new int[][]{
                        {android.R.attr.state_checked}, {}}, new int[]{(color & 0x00ffffff) | 0x66000000, 0x44757575}));
            }
        } else if (view instanceof Button) {
            view.setBackgroundTintList(new ColorStateList(new int[][]{{-android.R.attr.state_enabled}, {}},
                    new int[]{0xffdddddd, color}));
            ((Button) view).setTextColor(new ColorStateList(new int[][]{{-android.R.attr.state_enabled}, {}},
                    new int[]{0xff71808d, Color.WHITE}));
        } else if (view instanceof EditText) {
            if (view.getId() == androidx.appcompat.R.id.search_src_text) return;
            android.graphics.drawable.StateListDrawable background = new android.graphics.drawable.StateListDrawable();
            float density = view.getResources().getDisplayMetrics().density;
            for (int state : new int[]{android.R.attr.state_focused, 0}) {
                android.graphics.drawable.GradientDrawable field = new android.graphics.drawable.GradientDrawable();
                field.setColor(Color.WHITE); field.setCornerRadius(12 * density);
                field.setStroke(Math.max(1, (int) density), state == 0 ? 0xffd9e1e8 : color);
                background.addState(state == 0 ? new int[]{} : new int[]{state}, field);
            }
            view.setBackgroundTintList(null);
            view.setBackground(background);
            int padding = (int) (12 * density);
            view.setPadding(padding, (int) (8 * density), padding, (int) (8 * density));
        }
        if (view instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) view).getChildCount(); i++)
            tint(((ViewGroup) view).getChildAt(i), color);
    }
}
