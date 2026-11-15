package com.zcshou.gogogo;

import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.function.Consumer;

/** A single expandable feature area, with groups and their actions beneath it. */
final class FeatureMenu extends LinearLayout {
    enum Action { MAP_PICK, COORDINATES, MOCK_TOGGLE, REAL_LOCATION, HISTORY, JOYSTICK, MOVE_CONTROLS, MOVE_STOP,
        ROUTE_POINTS, ROUTE_FREEHAND, ROUTE_TRACK, CUSTOM_ICON, PRIMARY_COLOR }
    FeatureMenu(Context context, Consumer<Action> action) {
        super(context);
        setOrientation(VERTICAL);
        LinearLayout features = group(this, "功能区", 0, true);
        LinearLayout mock = group(features, "虚拟定位", 1, false);
        item(mock, "地图选点", Action.MAP_PICK, action);
        item(mock, "输入经纬度", Action.COORDINATES, action);
        item(mock, "启动／停止定位", Action.MOCK_TOGGLE, action);
        item(mock, "一键回到真实位置", Action.REAL_LOCATION, action);
        item(mock, "位置历史", Action.HISTORY, action);
        item(mock, "悬浮摇杆开关", Action.JOYSTICK, action);
        LinearLayout movement = group(features, "自动移动", 1, false);
        item(movement, "路线播放与速度设置", Action.MOVE_CONTROLS, action);
        item(movement, "停止自动移动", Action.MOVE_STOP, action);
        LinearLayout custom = group(features, "自定义路线", 1, false);
        item(custom, "取点形成路线", Action.ROUTE_POINTS, action);
        item(custom, "手动画线", Action.ROUTE_FREEHAND, action);
        item(custom, "自动识别操场", Action.ROUTE_TRACK, action);
        LinearLayout appearance = group(features, "个性化", 1, false);
        item(appearance, "自定义桌面图标", Action.CUSTOM_ICON, action);
        item(appearance, "更改主色调", Action.PRIMARY_COLOR, action);
    }
    private LinearLayout group(LinearLayout parent, String name, int depth, boolean expanded) {
        TextView title = row(name, depth);
        LinearLayout children = new LinearLayout(getContext());
        children.setOrientation(VERTICAL);
        parent.addView(title);
        parent.addView(children);
        children.setVisibility(expanded ? VISIBLE : GONE);
        updateTitle(title, name, expanded);
        title.setOnClickListener(v -> {
            boolean open = children.getVisibility() != VISIBLE;
            children.setVisibility(open ? VISIBLE : GONE);
            updateTitle(title, name, open);
        });
        return children;
    }
    private void updateTitle(TextView view, String name, boolean expanded) {
        view.setText((expanded ? "▾ " : "▸ ") + name);
        view.setContentDescription(name + (expanded ? "，已展开" : "，已折叠"));
    }
    private void item(LinearLayout parent, String name, Action value, Consumer<Action> action) {
        TextView view = row(name, 2);
        view.setOnClickListener(v -> action.accept(value));
        parent.addView(view);
    }
    private TextView row(String text, int depth) {
        TextView view = new TextView(getContext());
        int unit = (int) (getResources().getDisplayMetrics().density * 16);
        view.setText(text);
        view.setTextSize(16);
        view.setTextColor(0xff263238);
        view.setGravity(android.view.Gravity.CENTER_VERTICAL);
        view.setMinHeight(unit * 3);
        view.setPadding(unit + depth * unit, unit / 2, unit / 2, unit / 2);
        view.setClickable(true);
        view.setFocusable(true);
        view.setBackgroundResource(android.R.drawable.list_selector_background);
        return view;
    }
}
