package com.zcshou.gogogo;

import android.content.Intent;
import android.os.Bundle;
import android.view.MenuItem;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.zcshou.route.RoutePlan;
import java.util.List;
import java.util.Locale;

public class RouteHistoryActivity extends BaseActivity {
    static final String EXTRA_ROUTE = "selected_history_route";
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state); setTitle("历史路径 · 最近10条");
        if (getSupportActionBar() != null) getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this); list.setOrientation(LinearLayout.VERTICAL);
        int unit = Math.round(12 * getResources().getDisplayMetrics().density);
        list.setPadding(unit, unit, unit, unit); scroll.addView(list); setContentView(scroll);
        TextView hint = new TextView(this);
        hint.setText("按最近播放排序，相同路径再次播放会移到最前；超过10条自动移除最早的一条。");
        hint.setPadding(unit, unit, unit, unit); list.addView(hint);
        List<RoutePlan> routes = RouteHistoryStore.load(this);
        if (routes.isEmpty()) { hint.setText("暂无历史路径。开始播放路线后会自动记录，最多保留10条。"); return; }
        for (int i = 0; i < routes.size(); i++) {
            RoutePlan route = routes.get(i);
            TextView row = new TextView(this);
            row.setText(String.format(Locale.CHINA, "%02d  %s\n单程/单圈 %.0f 米 · %d 圈 · 共 %.2f 公里",
                    i + 1, route.name, route.lengthMeters, route.laps, route.lengthMeters * route.laps / 1000));
            row.setTextSize(15); row.setTextColor(0xff172b3a); row.setPadding(unit, unit, unit, unit);
            row.setMinHeight(unit * 6); row.setBackgroundResource(R.drawable.ui_surface);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2); params.bottomMargin = unit;
            row.setLayoutParams(params); row.setClickable(true); row.setFocusable(true); list.addView(row);
            row.setOnClickListener(v -> new MaterialAlertDialogBuilder(this).setTitle(route.name)
                    .setMessage("使用此路径及已保存圈数，速度沿用当前设置。进入参数面板后点击开始移动。")
                    .setNegativeButton("取消", null).setPositiveButton("使用路径", (d, which) -> {
                        setResult(RESULT_OK, new Intent().putExtra(EXTRA_ROUTE, route.encode())); finish();
                    }).show());
        }
    }
    @Override public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) { finish(); return true; }
        return super.onOptionsItemSelected(item);
    }
}
