package com.zcshou.joystick;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.preference.PreferenceManager;

/** A visible, optional compact controller. It does not own location publishing. */
public final class AssistiveControls {
    public interface Actions {
        String status();
        boolean moving();
        boolean paused();
        void togglePause();
        void openApp();
        void showJoystick();
        void hideJoystick();
        void stopLocation();
    }

    private final Context context;
    private final Actions actions;
    private final WindowManager windows;
    private final SharedPreferences preferences;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final WindowManager.LayoutParams params = new WindowManager.LayoutParams();
    private View current;
    private TextView state, pause, joystick;
    private boolean expanded, right;
    private float vertical;
    private final Runnable fade = () -> { if (current != null && !expanded) current.animate().alpha(.45f).setDuration(300).start(); };
    private final Runnable refresh = new Runnable() {
        @Override public void run() {
            if (current == null) return;
            if (expanded) {
                state.setText(actions.status());
                pause.setText(actions.paused() ? "▶\n继续" : "Ⅱ\n暂停");
                pause.setContentDescription(actions.paused() ? "继续自动移动" : "暂停自动移动");
                pause.setEnabled(actions.moving());
                pause.setAlpha(actions.moving() ? 1f : .35f);
                joystick.setEnabled(!actions.moving());
                joystick.setAlpha(actions.moving() ? .35f : 1);
            }
            handler.postDelayed(this, 500);
        }
    };

    public AssistiveControls(Context context, Actions actions) {
        this.context = context;
        this.actions = actions;
        windows = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
        preferences = PreferenceManager.getDefaultSharedPreferences(context);
        right = preferences.getBoolean("assistive_right", true);
        vertical = preferences.getFloat("assistive_vertical", .45f);
        params.type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY;
        params.format = PixelFormat.TRANSLUCENT;
        params.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL;
        params.gravity = Gravity.TOP | Gravity.LEFT;
    }

    public void show() { if (current == null && Settings.canDrawOverlays(context)) render(false); }

    public void hide() {
        handler.removeCallbacksAndMessages(null);
        if (current != null) {
            current.animate().cancel();
            windows.removeViewImmediate(current);
            current = null;
        }
        actions.hideJoystick();
    }

    public void configurationChanged() { if (current != null) render(false); }

    private void render(boolean panel) {
        hide();
        expanded = panel;
        if (!Settings.canDrawOverlays(context)) return;
        current = panel ? panel() : bubble();
        params.width = dp(panel ? 264 : 56);
        params.height = panel ? WindowManager.LayoutParams.WRAP_CONTENT : dp(56);
        current.measure(View.MeasureSpec.makeMeasureSpec(params.width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        place();
        try {
            windows.addView(current, params);
            handler.post(refresh);
            if (!panel) handler.postDelayed(fade, 3000);
        } catch (SecurityException | WindowManager.BadTokenException e) {
            current = null;
            android.util.Log.w("AssistiveControls", "Overlay unavailable", e);
        }
    }

    private int[] area() {
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            android.view.WindowMetrics metrics = windows.getCurrentWindowMetrics();
            android.graphics.Insets insets = metrics.getWindowInsets().getInsetsIgnoringVisibility(
                    WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            return new int[]{metrics.getBounds().width() - insets.left - insets.right,
                    metrics.getBounds().height() - insets.top - insets.bottom};
        }
        android.util.DisplayMetrics metrics = new android.util.DisplayMetrics();
        windows.getDefaultDisplay().getMetrics(metrics);
        return new int[]{metrics.widthPixels, metrics.heightPixels};
    }

    private void place() {
        int[] size = area();
        params.width = Math.min(params.width, size[0] - dp(16));
        params.x = right ? Math.max(dp(8), size[0] - params.width - dp(8)) : dp(8);
        params.y = Math.max(0, Math.min((int) (vertical * size[1]), size[1] - current.getMeasuredHeight()));
    }

    private View bubble() {
        View button = new View(context) {
            final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas canvas) {
                float cx = getWidth() / 2f, cy = getHeight() / 2f;
                paint.setColor(0xff4b4d53); canvas.drawCircle(cx, cy, dp(21), paint);
                paint.setColor(0xffa5a7ac); canvas.drawCircle(cx, cy, dp(17), paint);
                paint.setColor(0xffececef); canvas.drawCircle(cx, cy, dp(12), paint);
                paint.setColor(Color.WHITE); canvas.drawCircle(cx, cy, dp(8), paint);
            }
        };
        button.setBackground(surface(0xe622242a, 18));
        button.setElevation(dp(6));
        button.setContentDescription("定位快捷按钮，点击展开，拖动可移动");
        button.setOnClickListener(v -> render(true));
        button.setOnTouchListener(new View.OnTouchListener() {
            float downX, downY;
            int startX, startY;
            boolean dragged;
            @Override public boolean onTouch(View view, MotionEvent event) {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        view.animate().cancel(); view.setAlpha(1);
                        handler.removeCallbacks(fade);
                        downX = event.getRawX(); downY = event.getRawY();
                        startX = params.x; startY = params.y; dragged = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        float dx = event.getRawX() - downX, dy = event.getRawY() - downY;
                        if (Math.hypot(dx, dy) > ViewConfiguration.get(context).getScaledTouchSlop()) dragged = true;
                        if (dragged) {
                            int[] size = area();
                            params.x = Math.max(0, Math.min(startX + (int) dx, size[0] - view.getWidth()));
                            params.y = Math.max(0, Math.min(startY + (int) dy, size[1] - view.getHeight()));
                            windows.updateViewLayout(view, params);
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        if (!dragged && event.getActionMasked() == MotionEvent.ACTION_UP) view.performClick();
                        else {
                            int[] size = area();
                            right = params.x + view.getWidth() / 2 > size[0] / 2;
                            vertical = (float) params.y / Math.max(1, size[1]);
                            preferences.edit().putBoolean("assistive_right", right).putFloat("assistive_vertical", vertical).apply();
                            place(); windows.updateViewLayout(view, params);
                            handler.postDelayed(fade, 3000);
                        }
                        return true;
                    default: return false;
                }
            }
        });
        return button;
    }

    private View panel() {
        LinearLayout panel = new LinearLayout(context);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(12), dp(16), dp(12), dp(8));
        panel.setBackground(surface(0xf022242a, 28));
        panel.setElevation(dp(10));
        state = label(actions.status(), 13);
        state.setTextColor(0xffd8dae0);
        panel.addView(state, new LinearLayout.LayoutParams(-1, dp(32)));
        LinearLayout row = new LinearLayout(context);
        panel.addView(row);
        add(row, "⌂\n主界面", () -> { render(false); actions.openApp(); });
        pause = add(row, "Ⅱ\n暂停", () -> { actions.togglePause(); refreshState(); });
        joystick = add(row, "⊕\n摇杆", () -> {
            if (!actions.moving()) { render(false); actions.showJoystick(); }
        });
        joystick.setAlpha(actions.moving() ? .35f : 1);
        // Do not let manual movement compete with an active route.
        row.getChildAt(2).setEnabled(!actions.moving());
        LinearLayout bottom = new LinearLayout(context);
        panel.addView(bottom);
        TextView stop = add(bottom, "■\n停止定位", actions::stopLocation);
        stop.setTextColor(0xffffa59d);
        add(bottom, "﹀\n收起", () -> render(false));
        return panel;
    }

    private void refreshState() {
        handler.removeCallbacks(refresh);
        handler.post(refresh);
    }

    private TextView add(LinearLayout row, String text, Runnable action) {
        TextView button = label(text, 15);
        button.setBackground(surface(0x22ffffff, 18));
        LinearLayout.LayoutParams layout = new LinearLayout.LayoutParams(0, dp(76), 1);
        layout.setMargins(dp(4), dp(5), dp(4), dp(5));
        row.addView(button, layout);
        button.setOnClickListener(v -> action.run());
        button.setContentDescription(text.replace('\n', ' '));
        return button;
    }

    private TextView label(String text, int size) {
        TextView label = new TextView(context);
        label.setText(text); label.setTextColor(Color.WHITE); label.setTextSize(size);
        label.setGravity(Gravity.CENTER); label.setLineSpacing(dp(4), 1);
        return label;
    }

    private GradientDrawable surface(int color, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color); drawable.setCornerRadius(dp(radius));
        drawable.setStroke(dp(1), 0x22ffffff);
        return drawable;
    }

    private int dp(float value) { return Math.round(value * context.getResources().getDisplayMetrics().density); }
}
