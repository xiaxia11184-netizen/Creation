package com.zcshou.gogogo;

import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.function.Consumer;

/** A single expandable feature area, with groups and their actions beneath it. */
final class FeatureMenu extends LinearLayout {
    enum Action { MAP_PICK, COORDINATES, MOCK_TOGGLE, REAL_LOCATION, HISTORY, JOYSTICK, MOVE_CONTROLS, MOVE_STOP,
        ROUTE_POINTS, ROUTE_FREEHAND, ROUTE_TRACK, CUSTOM_ICON, PRIMARY_COLOR, ROUTE_HISTORY }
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
        LinearLayout movement = group(features, "自动移动", 1, false);
        item(movement, "路线播放与速度设置", Action.MOVE_CONTROLS, action);
        item(movement, "历史路径（最近10条）", Action.ROUTE_HISTORY, action);
        item(movement, "停止自动移动", Action.MOVE_STOP, action);
        LinearLayout custom = group(features, "自定义路线", 1, false);
        item(custom, "取点形成路线", Action.ROUTE_POINTS, action);
        item(custom, "手动画线", Action.ROUTE_FREEHAND, action);
        item(custom, "自动识别操场", Action.ROUTE_TRACK, action);
    }
    private LinearLayout group(LinearLayout parent, String name, int depth, boolean expanded) {
        TextView title = row(name, depth);
        LinearLayout children = new LinearLayout(getContext());
        children.setOrientation(VERTICAL);
        if (depth == 1) {
            LinearLayout.LayoutParams branch = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            branch.setMargins(dp(24), 0, dp(12), dp(8));
            children.setLayoutParams(branch);
            children.setPadding(0, dp(4), 0, dp(4));
            android.graphics.drawable.GradientDrawable background = new android.graphics.drawable.GradientDrawable();
            background.setColor(0xfffafbfc); background.setCornerRadius(dp(12));
            background.setStroke(dp(1), 0xffe5ebf0);
            children.setBackground(background);
        }
        parent.addView(title);
        parent.addView(children);
        children.setVisibility(expanded ? VISIBLE : GONE);
        updateTitle(title, name, expanded);
        title.setOnClickListener(v -> {
            boolean open = children.getVisibility() != VISIBLE;
            android.transition.TransitionSet transition = new android.transition.TransitionSet()
                    .addTransition(new android.transition.ChangeBounds())
                    .addTransition(new android.transition.Fade());
            transition.setDuration(200);
            android.transition.TransitionManager.beginDelayedTransition(this, transition);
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
        TextView view = row("·  " + name, 2);
        view.setContentDescription(name);
        view.setOnClickListener(v -> action.accept(value));
        parent.addView(view);
    }
    private TextView row(String text, int depth) {
        TextView view = new TextView(getContext());
        view.setText(text);
        view.setTextSize(depth == 0 ? 18 : depth == 1 ? 16 : 14);
        if (depth < 2) view.setTypeface(null, android.graphics.Typeface.BOLD);
        view.setTextColor(depth == 0 ? 0xffffffff : depth == 1 ? 0xff172b3a : 0xff4b5d6b);
        view.setGravity(android.view.Gravity.CENTER_VERTICAL);
        view.setMinHeight(dp(depth == 0 ? 52 : 48));
        view.setPadding(dp(depth == 2 ? 24 : 14), dp(8), dp(14), dp(8));
        view.setClickable(true);
        view.setFocusable(true);
        if (depth < 2) {
            LinearLayout.LayoutParams margins = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            margins.setMargins(dp(12), dp(depth == 0 ? 12 : 6), dp(12), dp(6));
            view.setLayoutParams(margins);
            android.graphics.drawable.GradientDrawable background = new android.graphics.drawable.GradientDrawable();
            background.setColor(depth == 0 ? 0xff172b3a : 0xffedf2f6);
            background.setCornerRadius(dp(12));
            view.setBackground(new android.graphics.drawable.RippleDrawable(
                    android.content.res.ColorStateList.valueOf(depth == 0 ? 0x33ffffff : 0x16000000), background, null));
        } else view.setBackgroundResource(android.R.drawable.list_selector_background);
        return view;
    }
    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
}
