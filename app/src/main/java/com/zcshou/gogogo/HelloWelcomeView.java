package com.zcshou.gogogo;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.LinearInterpolator;

/** Original continuous handwriting paths inspired by the activation-screen greeting. */
public final class HelloWelcomeView extends View {
    private static final long DURATION_MS = 2800;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path handwriting = new Path(), visible = new Path();
    private final PathMeasure measure;
    private float progress;
    private ValueAnimator animator;
    private Runnable finished;
    private Shader background, blue, peach;

    public HelloWelcomeView(Context context, AttributeSet attributes) {
        super(context, attributes);
        setContentDescription("hello，欢迎使用身随意动");
        handwriting.moveTo(65, 172);
        handwriting.cubicTo(86, 142, 125, 43, 113, 35);
        handwriting.cubicTo(89, 23, 76, 123, 73, 169);
        handwriting.cubicTo(89, 123, 114, 119, 110, 146);
        handwriting.cubicTo(103, 171, 112, 181, 132, 165);
        handwriting.cubicTo(157, 158, 166, 135, 153, 134);
        handwriting.cubicTo(134, 130, 121, 161, 135, 172);
        handwriting.cubicTo(146, 182, 165, 169, 178, 152);
        handwriting.cubicTo(198, 126, 236, 48, 224, 35);
        handwriting.cubicTo(207, 17, 183, 115, 181, 148);
        handwriting.cubicTo(176, 177, 192, 187, 211, 165);
        handwriting.cubicTo(233, 134, 276, 49, 261, 34);
        handwriting.cubicTo(241, 23, 219, 121, 221, 155);
        handwriting.cubicTo(223, 180, 242, 176, 254, 162);
        handwriting.cubicTo(262, 142, 286, 130, 298, 143);
        handwriting.cubicTo(312, 161, 290, 185, 274, 176);
        handwriting.cubicTo(251, 168, 262, 140, 281, 139);
        handwriting.cubicTo(292, 140, 299, 157, 318, 157);
        handwriting.cubicTo(330, 158, 337, 150, 343, 142);
        measure = new PathMeasure(handwriting, false);
    }

    void setFinished(Runnable callback) { finished = callback; }
    float progress() { return progress; }
    void restore(float value) { progress = Math.max(0, Math.min(1, value)); invalidate(); }
    void play() {
        if (animator != null || progress >= 1) return;
        animator = ValueAnimator.ofFloat(progress, 1);
        animator.setDuration(Math.max(1, Math.round(DURATION_MS * (1 - progress))));
        animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(value -> { progress = (float) value.getAnimatedValue(); invalidate(); });
        animator.addListener(new AnimatorListenerAdapter() {
            private boolean canceled;
            @Override public void onAnimationCancel(Animator animation) { canceled = true; }
            @Override public void onAnimationEnd(Animator animation) {
                animator = null;
                if (!canceled && finished != null) finished.run();
            }
        });
        animator.start();
    }
    void pause() { if (animator != null) animator.cancel(); }
    @Override protected void onDetachedFromWindow() { pause(); super.onDetachedFromWindow(); }
    @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        background = new LinearGradient(0, 0, w * .7f, h,
                new int[]{0xff6b94ce, 0xffb294b9, 0xffeeaf91}, null, Shader.TileMode.CLAMP);
        blue = new RadialGradient(w * .08f, h * .16f, Math.max(w, h) * .7f,
                new int[]{0x994274b8, 0x004274b8}, null, Shader.TileMode.CLAMP);
        peach = new RadialGradient(w * .94f, h * .84f, Math.max(w, h) * .6f,
                new int[]{0x88f58e68, 0x00f58e68}, null, Shader.TileMode.CLAMP);
    }
    @Override protected void onDraw(Canvas canvas) {
        paint.setStyle(Paint.Style.FILL);
        for (Shader shader : new Shader[]{background, blue, peach}) {
            paint.setShader(shader); canvas.drawRect(0, 0, getWidth(), getHeight(), paint);
        }
        paint.setShader(null);
        // Brief lead-in, handwriting, then a quiet hold on the complete word.
        float written = Math.max(0, Math.min(1, (progress - .06f) / .73f));
        visible.rewind(); measure.getSegment(0, measure.getLength() * written, visible, true);
        float scale = Math.min(getWidth() * .78f / 290, getHeight() * .31f / 165);
        canvas.save();
        canvas.translate(getWidth() * .5f - 204 * scale, getHeight() * .46f - 106 * scale);
        canvas.scale(scale, scale);
        paint.setColor(Color.WHITE); paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(5.8f);
        paint.setStrokeCap(Paint.Cap.ROUND); paint.setStrokeJoin(Paint.Join.ROUND);
        canvas.drawPath(visible, paint); canvas.restore();
        paint.setStyle(Paint.Style.FILL); paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(16 * getResources().getDisplayMetrics().scaledDensity);
        paint.setAlpha(Math.round(210 * Math.max(0, Math.min(1, (progress - .7f) / .15f))));
        canvas.drawText("身随意动", getWidth() * .5f, getHeight() * .67f, paint);
        paint.setAlpha(255);
    }
}
