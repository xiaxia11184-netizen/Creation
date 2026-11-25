package com.zcshou.gogogo;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.text.Spannable;
import android.text.SpannableStringBuilder;
import android.text.TextPaint;
import android.text.method.LinkMovementMethod;
import android.text.method.MovementMethod;
import android.text.style.ClickableSpan;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.preference.PreferenceManager;

import com.zcshou.utils.GoUtils;


public class WelcomeActivity extends AppCompatActivity {
    private SharedPreferences preferences;
    private static final String KEY_ACCEPT_AGREEMENT = "KEY_ACCEPT_AGREEMENT";
    private static final String KEY_ACCEPT_PRIVACY = "KEY_ACCEPT_PRIVACY";

    private static final int SDK_PERMISSION_REQUEST = 127;

    private CheckBox checkBox;
    private Boolean mAgreement;
    private Boolean mPrivacy;

    private HelloWelcomeView hello;
    private boolean resumed, navigating, animationComplete, permissionAsked;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (!isTaskRoot() && Intent.ACTION_MAIN.equals(getIntent().getAction())
                && getIntent().hasCategory(Intent.CATEGORY_LAUNCHER)) {
            finish();
            return;
        }
        navigating = state != null && state.getBoolean("map_opened");
        if (navigating) return;
        setContentView(R.layout.activity_welcome);
        getWindow().setStatusBarColor(0xff6b94ce);
        getWindow().setNavigationBarColor(0xffeeaf91);
        PreferenceManager.setDefaultValues(this, R.xml.preferences_main, false);
        hello = findViewById(R.id.hello_animation);
        hello.restore(state == null ? 0 : state.getFloat("hello_progress", 0));
        animationComplete = hello.progress() >= 1;
        permissionAsked = state != null && state.getBoolean("permission_asked");
        hello.setFinished(() -> { animationComplete = true; maybeEnter(); });
        hello.setOnClickListener(v -> {
            if (animationComplete) return;
            hello.pause();
            hello.restore(1);
            animationComplete = true;
            maybeEnter();
        });
        findViewById(R.id.welcome_status).setOnClickListener(v -> {
            permissionAsked = false;
            maybeEnter();
        });
        checkAgreementAndPrivacy();
        updateConsent();
    }

    @Override protected void onResume() {
        super.onResume(); resumed = true;
        if (isFinishing()) return;
        if (navigating) {
            finish();
            return;
        }
        animationComplete |= hello.progress() >= 1;
        hello.play(); maybeEnter();
    }
    @Override protected void onPause() {
        resumed = false;
        if (hello != null) hello.pause();
        super.onPause();
    }
    @Override protected void onSaveInstanceState(Bundle state) {
        if (hello != null) state.putFloat("hello_progress", hello.progress());
        state.putBoolean("map_opened", navigating);
        state.putBoolean("permission_asked", permissionAsked);
        super.onSaveInstanceState(state);
    }
    @Override protected void onDestroy() {
        if (hello != null) hello.pause();
        super.onDestroy();
    }

    private boolean hasLocationPermission() {
        return checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                || checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }
    private void maybeEnter() {
        if (!resumed || navigating || !animationComplete || isFinishing() || isDestroyed()) return;
        if (!Boolean.TRUE.equals(mAgreement) || !Boolean.TRUE.equals(mPrivacy)) return;
        if (!hasLocationPermission()) {
            if (!permissionAsked) {
                permissionAsked = true;
                requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION}, SDK_PERMISSION_REQUEST);
            } else {
                showStatus("需要定位权限。点击这里重试；若已禁止询问，请到系统设置中允许定位后返回。");
            }
            return;
        }
        navigating = true;
        // Retain the launcher root so reopening the app brings its current screen forward.
        startActivity(new Intent(this, MainActivity.class));
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    }
    @Override public void onRequestPermissionsResult(int code, @NonNull String[] permissions,
                                                     @NonNull int[] results) {
        super.onRequestPermissionsResult(code, permissions, results);
        if (code == SDK_PERMISSION_REQUEST) maybeEnter();
    }
    private void showStatus(String text) {
        findViewById(R.id.welcome_consent).setVisibility(View.VISIBLE);
        TextView status = findViewById(R.id.welcome_status);
        status.setVisibility(View.VISIBLE); status.setText(text);
    }
    private void updateConsent() {
        boolean agreed = Boolean.TRUE.equals(mAgreement) && Boolean.TRUE.equals(mPrivacy);
        checkBox.setVisibility(agreed ? View.GONE : View.VISIBLE);
        findViewById(R.id.welcome_consent).setVisibility(agreed ? View.GONE : View.VISIBLE);
    }
    private void doAcceptation() {
        checkBox.setChecked(Boolean.TRUE.equals(mAgreement) && Boolean.TRUE.equals(mPrivacy));
        preferences.edit().putBoolean(KEY_ACCEPT_AGREEMENT, mAgreement)
                .putBoolean(KEY_ACCEPT_PRIVACY, mPrivacy).apply();
        updateConsent();
        checkBox.post(this::maybeEnter);
    }

    private void showAgreementDialog() {
        final AlertDialog alertDialog = new AlertDialog.Builder(this).create();
        alertDialog.show();
        alertDialog.setCancelable(false);
        Window window = alertDialog.getWindow();
        if (window != null) {
            window.setContentView(R.layout.user_agreement);
            window.setGravity(Gravity.CENTER);
            window.setWindowAnimations(R.style.DialogAnimFadeInFadeOut);

            TextView tvContent = window.findViewById(R.id.tv_content);
            Button tvCancel = window.findViewById(R.id.tv_cancel);
            Button tvAgree = window.findViewById(R.id.tv_agree);
            SpannableStringBuilder ssb = new SpannableStringBuilder();
            ssb.append(getResources().getString(R.string.app_agreement_content));
            tvContent.setMovementMethod(LinkMovementMethod.getInstance());
            tvContent.setText(ssb, TextView.BufferType.SPANNABLE);

            tvCancel.setOnClickListener(v -> {
                mAgreement = false;

                doAcceptation();

                alertDialog.cancel();
            });

            tvAgree.setOnClickListener(v -> {
                mAgreement = true;

                doAcceptation();

                alertDialog.cancel();
            });
        }
    }

    private void showPrivacyDialog() {
        final AlertDialog alertDialog = new AlertDialog.Builder(this).create();
        alertDialog.show();
        alertDialog.setCancelable(false);
        Window window = alertDialog.getWindow();
        if (window != null) {
            window.setContentView(R.layout.user_privacy);
            window.setGravity(Gravity.CENTER);
            window.setWindowAnimations(R.style.DialogAnimFadeInFadeOut);

            TextView tvContent = window.findViewById(R.id.tv_content);
            Button tvCancel = window.findViewById(R.id.tv_cancel);
            Button tvAgree = window.findViewById(R.id.tv_agree);
            SpannableStringBuilder ssb = new SpannableStringBuilder();
            ssb.append(getResources().getString(R.string.app_privacy_content));
            tvContent.setMovementMethod(LinkMovementMethod.getInstance());
            tvContent.setText(ssb, TextView.BufferType.SPANNABLE);

            tvCancel.setOnClickListener(v -> {
                mPrivacy = false;

                doAcceptation();

                alertDialog.cancel();
            });

            tvAgree.setOnClickListener(v -> {
                mPrivacy = true;

                doAcceptation();

                alertDialog.cancel();
            });
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private void checkAgreementAndPrivacy() {
        preferences = getSharedPreferences(KEY_ACCEPT_AGREEMENT, MODE_PRIVATE);
        mPrivacy = preferences.getBoolean(KEY_ACCEPT_PRIVACY, false);
        mAgreement = preferences.getBoolean(KEY_ACCEPT_AGREEMENT, false);

        checkBox = findViewById(R.id.check_agreement);
        // 拦截 CheckBox 的点击事件
        checkBox.setOnTouchListener((v, event) -> {
            if (v instanceof TextView) {
                TextView text = (TextView) v;
                MovementMethod method = text.getMovementMethod();
                if (method != null && text.getText() instanceof Spannable
                        && event.getAction() == MotionEvent.ACTION_UP) {
                    if (method.onTouchEvent(text, (Spannable) text.getText(), event)) {
                        event.setAction(MotionEvent.ACTION_CANCEL);
                    }
                }
            }
            return false;
        });
        checkBox.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isChecked) {
                if (!mPrivacy || !mAgreement) {
                    GoUtils.DisplayToast(this, getResources().getString(R.string.app_error_read));
                    checkBox.setChecked(false);
                }
            } else {
                mPrivacy = false;
                mAgreement = false;
            }
        });

        String str = getString(R.string.app_agreement_privacy);
        SpannableStringBuilder builder = getSpannableStringBuilder(str);

        checkBox.setText(builder);
        checkBox.setMovementMethod(LinkMovementMethod.getInstance());

        if (mPrivacy && mAgreement) {
            checkBox.setChecked(true);
            updateConsent();
        } else {
            checkBox.setChecked(false);
        }
    }

    @NonNull
    private SpannableStringBuilder getSpannableStringBuilder(String str) {
        SpannableStringBuilder builder = new SpannableStringBuilder(str);
        ClickableSpan clickSpanAgreement = new ClickableSpan() {
            @Override
            public void onClick(@NonNull View widget) {
                showAgreementDialog();
            }

            @Override
            public void updateDrawState(TextPaint ds) {
                ds.setColor(getResources().getColor(R.color.colorPrimary, WelcomeActivity.this.getTheme()));
                ds.setUnderlineText(false);
            }
        };
        int agreement_start = str.indexOf("《");
        int agreement_end = str.indexOf("》") + 1;
        builder.setSpan(clickSpanAgreement, agreement_start,agreement_end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        ClickableSpan clickSpanPrivacy = new ClickableSpan() {
            @Override
            public void onClick(@NonNull View widget) {
                showPrivacyDialog();
            }

            @Override
            public void updateDrawState(TextPaint ds) {
                ds.setColor(getResources().getColor(R.color.colorPrimary, WelcomeActivity.this.getTheme()));
                ds.setUnderlineText(false);
            }
        };
        int privacy_start = str.indexOf("《", agreement_end);
        int privacy_end = str.indexOf("》", agreement_end) + 1;
        builder.setSpan(clickSpanPrivacy, privacy_start, privacy_end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        return builder;
    }
}
