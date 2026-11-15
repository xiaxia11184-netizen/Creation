package com.zcshou.gogogo;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.MotionEvent;
import android.view.View;

/** Draws the live stroke on top of the map without letting the same gesture pan the map. */
final class RouteDrawingView extends View {
    interface Listener {
        void begin(float x, float y);
        void sample(float x, float y);
        void end();
        void cancel();
    }
    private final Path path = new Path();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Listener listener;
    private final float minimumStep;
    private boolean active;
    private float lastX, lastY;

    RouteDrawingView(Context context, Listener listener) {
        super(context);
        this.listener = listener;
        minimumStep = 3 * getResources().getDisplayMetrics().density;
        paint.setColor(0xff008577);
        paint.setStrokeWidth(3 * getResources().getDisplayMetrics().density);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setStrokeCap(Paint.Cap.ROUND);
        setContentDescription("路线画布：单指画线，移动地图请使用下方按钮");
    }

    @Override protected void onDraw(Canvas canvas) { super.onDraw(canvas); canvas.drawPath(path, paint); }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (event.getPointerCount() > 1 || event.getActionMasked() == MotionEvent.ACTION_CANCEL) {
            cancelStroke();
            return true;
        }
        float x = event.getX(), y = event.getY();
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                getParent().requestDisallowInterceptTouchEvent(true);
                path.reset(); path.moveTo(x, y);
                lastX = x; lastY = y; active = true;
                listener.begin(x, y);
                invalidate();
                return true;
            case MotionEvent.ACTION_MOVE:
                if (!active) return true;
                if (Math.hypot(x - lastX, y - lastY) >= minimumStep) {
                    path.lineTo(x, y); lastX = x; lastY = y;
                    listener.sample(x, y); invalidate();
                }
                return true;
            case MotionEvent.ACTION_UP:
                if (active) {
                    listener.sample(x, y);
                    active = false;
                    listener.end();
                    path.reset(); invalidate();
                    getParent().requestDisallowInterceptTouchEvent(false);
                    performClick();
                }
                return true;
            default: return true;
        }
    }
    void cancelStroke() {
        if (active) listener.cancel();
        active = false;
        path.reset(); invalidate();
        getParent().requestDisallowInterceptTouchEvent(false);
    }
    @Override public boolean performClick() { super.performClick(); return true; }
}
