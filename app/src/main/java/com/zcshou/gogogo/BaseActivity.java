package com.zcshou.gogogo;

import android.os.Bundle;
import androidx.appcompat.app.AppCompatActivity;

public class BaseActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeColors.applyStyle(this);
        super.onCreate(savedInstanceState);
    }
    public void applyAppColors() { ThemeColors.apply(this); RoundedUi.apply(this); }
    @Override protected void onResume() { super.onResume(); applyAppColors(); }
}
