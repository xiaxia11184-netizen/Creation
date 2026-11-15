package com.zcshou.gogogo;

import android.os.Bundle;
import android.view.MenuItem;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import androidx.preference.PreferenceManager;

public class ThemeColorActivity extends BaseActivity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setTitle("更改主色调");
        if (getSupportActionBar() != null) getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        LinearLayout layout = new LinearLayout(this); layout.setOrientation(LinearLayout.VERTICAL);
        int padding = (int) (16 * getResources().getDisplayMetrics().density);
        layout.setPadding(padding, padding, padding, padding);
        scroll.addView(layout); setContentView(scroll);
        TextView hint = new TextView(this);
        hint.setText("选择后立即生效，重启后保留。主色调用于标题栏、按钮和选中控件，路线仍保持橙色已走、黑色未走。");
        layout.addView(hint);
        RadioGroup choices = new RadioGroup(this); layout.addView(choices);
        int[] ids = new int[ThemeColors.COLORS.length];
        for (int i = 0; i < ids.length; i++) {
            RadioButton option = new RadioButton(this);
            option.setId(ids[i] = View.generateViewId());
            option.setText(ThemeColors.NAMES[i]); option.setMinHeight(padding * 3);
            choices.addView(option);
        }
        choices.check(ids[ThemeColors.selected(this)]);
        choices.setOnCheckedChangeListener((group, checked) -> {
            for (int i = 0; i < ids.length; i++) if (ids[i] == checked) {
                PreferenceManager.getDefaultSharedPreferences(this).edit().putInt(ThemeColors.KEY, i).apply();
                applyAppColors(); break;
            }
        });
    }
    @Override public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) { finish(); return true; }
        return super.onOptionsItemSelected(item);
    }
}
