package com.zcshou.gogogo;

import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;

/** Clip the actual parent surface, so square child backgrounds cannot cover its rounded corners. */
final class RoundedUi {
    static void apply(BaseActivity activity) {
        float density = activity.getResources().getDisplayMetrics().density;
        if (activity instanceof MainActivity) {
            View drawer = activity.findViewById(R.id.nav_view);
            if (drawer != null) clip(drawer, 24 * density, Color.WHITE);
            return;
        }
        ViewGroup content = activity.findViewById(android.R.id.content);
        if (content == null || content.getChildCount() == 0) return;
        View root = content.getChildAt(0);
        if (root.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
            ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) root.getLayoutParams();
            int margin = Math.round(8 * density);
            params.setMargins(margin, margin, margin, margin);
            root.setLayoutParams(params);
        }
        content.setBackgroundColor(0xffeaf0f5);
        clip(root, 24 * density, Color.WHITE);
        View actionBar = activity.findViewById(androidx.appcompat.R.id.action_bar_container);
        if (actionBar != null) {
            actionBar.setOutlineProvider(new ViewOutlineProvider() {
                @Override public void getOutline(View view, android.graphics.Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), 16 * density);
                }
            });
            actionBar.setClipToOutline(true);
        }
    }
    private static void clip(View view, float radius, int color) {
        GradientDrawable shape = new GradientDrawable(); shape.setColor(color); shape.setCornerRadius(radius);
        view.setBackground(shape); view.setOutlineProvider(ViewOutlineProvider.BACKGROUND); view.setClipToOutline(true);
    }
}
