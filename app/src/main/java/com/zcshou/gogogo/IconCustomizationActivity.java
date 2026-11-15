package com.zcshou.gogogo;

import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ImageDecoder;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.Icon;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.AtomicFile;
import android.view.MenuItem;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.preference.PreferenceManager;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** User-selected artwork is applied to a standard pinned shortcut, never by hiding the real app. */
public class IconCustomizationActivity extends BaseActivity {
    private static final String SHORTCUT_ID = "custom_desktop_entry";
    private static final String NAME_KEY = "custom_desktop_name";
    private static final String ROTATION_KEY = "custom_desktop_rotation";
    private static final String FIT_KEY = "custom_desktop_fit";
    private static final String ROUNDED_KEY = "custom_desktop_rounded";
    private Bitmap source, preview;
    private ImageView image;
    private EditText name;
    private CheckBox fit;
    private CheckBox rounded;
    private TextView status;
    private int rotation, generation;
    private boolean loading;
    private SharedPreferences preferences;
    private ShortcutManager shortcuts;
    private final ExecutorService images = Executors.newSingleThreadExecutor();
    private final ActivityResultLauncher<String[]> picker = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), uri -> { if (uri != null) loadImage(uri); });

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_icon_customization);
        setTitle("自定义桌面图标");
        if (getSupportActionBar() != null) getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        preferences = PreferenceManager.getDefaultSharedPreferences(this);
        shortcuts = getSystemService(ShortcutManager.class);
        image = findViewById(R.id.custom_icon_preview);
        name = findViewById(R.id.custom_icon_name);
        fit = findViewById(R.id.custom_icon_fit);
        rounded = findViewById(R.id.custom_icon_rounded);
        status = findViewById(R.id.custom_icon_status);
        name.setText(preferences.getString(NAME_KEY, getString(R.string.app_name)));
        rotation = Math.floorMod(preferences.getInt(ROTATION_KEY, 0), 4);
        fit.setChecked(preferences.getBoolean(FIT_KEY, false));
        rounded.setChecked(preferences.getBoolean(ROUNDED_KEY, true));
        fit.setOnCheckedChangeListener((button, checked) -> render());
        rounded.setOnCheckedChangeListener((button, checked) -> render());
        source = defaultImage();
        render();
        findViewById(R.id.custom_icon_choose).setOnClickListener(v -> {
            try { picker.launch(new String[]{"image/*"}); }
            catch (android.content.ActivityNotFoundException e) { status.setText("未找到系统图片选择器，请安装或启用文件应用后重试。"); }
        });
        findViewById(R.id.custom_icon_rotate).setOnClickListener(v -> { rotation = (rotation + 1) % 4; render(); });
        findViewById(R.id.custom_icon_add).setOnClickListener(v -> pinOrUpdate());
        findViewById(R.id.custom_icon_reset).setOnClickListener(v -> {
            generation++;
            new AtomicFile(imageFile()).delete();
            replaceSource(defaultImage());
            rotation = 0; fit.setChecked(false); rounded.setChecked(true);
            name.setText(getString(R.string.app_name));
            loading = false; render(); updateButtons();
            status.setText("预览已恢复默认。若要更新已添加的桌面入口，请点击“更新桌面图标”。");
        });
        if (imageFile().isFile()) restoreImage();
        updateButtons();
    }

    private File imageFile() { return new File(getFilesDir(), "custom_desktop_source.png"); }
    private Bitmap defaultImage() {
        Bitmap photo = BitmapFactory.decodeResource(getResources(), R.drawable.app_icon_photo);
        if (photo != null) return photo;
        Bitmap bitmap = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888);
        Drawable drawable = getApplicationInfo().loadIcon(getPackageManager());
        drawable.setBounds(0, 0, 512, 512); drawable.draw(new Canvas(bitmap));
        return bitmap;
    }
    private void replaceSource(Bitmap bitmap) {
        Bitmap old = source;
        source = bitmap;
        if (old != null && old != preview) old.recycle();
    }
    private void render() {
        if (source == null) return;
        Bitmap rotated = source;
        if (rotation != 0) {
            Matrix matrix = new Matrix(); matrix.postRotate(rotation * 90);
            rotated = Bitmap.createBitmap(source, 0, 0, source.getWidth(), source.getHeight(), matrix, true);
        }
        Bitmap result = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888);
        float scale = fit.isChecked() ? Math.min(512f / rotated.getWidth(), 512f / rotated.getHeight())
                : Math.max(512f / rotated.getWidth(), 512f / rotated.getHeight());
        float width = rotated.getWidth() * scale, height = rotated.getHeight() * scale;
        new Canvas(result).drawBitmap(rotated, null, new RectF((512 - width) / 2,
                (512 - height) / 2, (512 + width) / 2, (512 + height) / 2), new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG));
        if (rounded.isChecked()) {
            Bitmap masked = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(masked);
            RectF bounds = fit.isChecked()
                    ? new RectF((512 - width) / 2, (512 - height) / 2, (512 + width) / 2, (512 + height) / 2)
                    : new RectF(0, 0, 512, 512);
            float radius = Math.min(bounds.width(), bounds.height()) * 0.22f;
            Paint mask = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            mask.setColor(android.graphics.Color.WHITE);
            canvas.drawRoundRect(bounds, radius, radius, mask);
            mask.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_IN));
            canvas.drawBitmap(result, 0, 0, mask);
            mask.setXfermode(null);
            result.recycle();
            result = masked;
        }
        image.setImageBitmap(result);
        Bitmap old = preview; preview = result;
        if (old != null && old != source) old.recycle();
        if (rotated != source) rotated.recycle();
    }

    private void restoreImage() {
        int request = ++generation;
        loading = true; updateButtons();
        images.execute(() -> {
            Bitmap bitmap = BitmapFactory.decodeFile(imageFile().getAbsolutePath());
            runOnUiThread(() -> {
                if (isDestroyed() || request != generation) { if (bitmap != null) bitmap.recycle(); return; }
                loading = false;
                if (bitmap != null) { replaceSource(bitmap); render(); }
                else status.setText("之前的图片无法读取，请重新选择。");
                updateButtons();
            });
        });
    }
    private void loadImage(Uri uri) {
        int request = ++generation;
        loading = true; updateButtons(); status.setText("正在读取图片…");
        images.execute(() -> {
            try {
                Bitmap bitmap = decode(uri);
                AtomicFile file = new AtomicFile(imageFile());
                FileOutputStream output = null;
                try {
                    output = file.startWrite();
                    if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) throw new IOException("无法保存图片");
                    file.finishWrite(output);
                } catch (IOException e) { file.failWrite(output); bitmap.recycle(); throw e; }
                runOnUiThread(() -> {
                    if (isDestroyed() || request != generation) { bitmap.recycle(); return; }
                    loading = false; rotation = 0; fit.setChecked(false);
                    replaceSource(bitmap); render(); updateButtons();
                    status.setText("图片已保存在本机。可选择裁剪方式、旋转或修改桌面名称，再添加到桌面。");
                });
            } catch (IOException | RuntimeException e) {
                runOnUiThread(() -> {
                    if (isDestroyed() || request != generation) return;
                    loading = false; updateButtons(); status.setText("图片无法读取，请选择另一张图片。");
                });
            }
        });
    }
    private Bitmap decode(Uri uri) throws IOException {
        if (Build.VERSION.SDK_INT >= 28) {
            return ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(), uri), (decoder, info, src) -> {
                int width = info.getSize().getWidth(), height = info.getSize().getHeight();
                double factor = Math.min(1, 1024.0 / Math.max(width, height));
                decoder.setTargetSize(Math.max(1, (int) (width * factor)), Math.max(1, (int) (height * factor)));
                decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
            });
        }
        BitmapFactory.Options options = new BitmapFactory.Options(); options.inJustDecodeBounds = true;
        try (InputStream input = getContentResolver().openInputStream(uri)) { BitmapFactory.decodeStream(input, null, options); }
        if (options.outWidth <= 0 || options.outHeight <= 0) throw new IOException("无效的图片");
        options.inSampleSize = 1;
        while (Math.max(options.outWidth, options.outHeight) / options.inSampleSize > 1024) options.inSampleSize *= 2;
        options.inJustDecodeBounds = false;
        Bitmap bitmap;
        try (InputStream input = getContentResolver().openInputStream(uri)) { bitmap = BitmapFactory.decodeStream(input, null, options); }
        if (bitmap == null) throw new IOException("无效的图片");
        try (InputStream input = getContentResolver().openInputStream(uri)) {
            int orientation = new ExifInterface(input).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            Matrix matrix = new Matrix();
            switch (orientation) {
                case ExifInterface.ORIENTATION_FLIP_HORIZONTAL: matrix.setScale(-1, 1); break;
                case ExifInterface.ORIENTATION_ROTATE_180: matrix.setRotate(180); break;
                case ExifInterface.ORIENTATION_FLIP_VERTICAL: matrix.setScale(1, -1); break;
                case ExifInterface.ORIENTATION_TRANSPOSE: matrix.setRotate(90); matrix.postScale(-1, 1); break;
                case ExifInterface.ORIENTATION_ROTATE_90: matrix.setRotate(90); break;
                case ExifInterface.ORIENTATION_TRANSVERSE: matrix.setRotate(-90); matrix.postScale(-1, 1); break;
                case ExifInterface.ORIENTATION_ROTATE_270: matrix.setRotate(-90); break;
                default: return bitmap;
            }
            Bitmap oriented = Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), matrix, true);
            if (oriented != bitmap) bitmap.recycle();
            return oriented;
        } catch (IOException e) { return bitmap; }
    }

    private boolean hasPinnedEntry() {
        if (shortcuts == null) return false;
        for (ShortcutInfo entry : shortcuts.getPinnedShortcuts()) if (SHORTCUT_ID.equals(entry.getId())) return true;
        return false;
    }
    private void updateButtons() {
        boolean supported = shortcuts != null && shortcuts.isRequestPinShortcutSupported();
        findViewById(R.id.custom_icon_choose).setEnabled(!loading);
        findViewById(R.id.custom_icon_rotate).setEnabled(!loading);
        findViewById(R.id.custom_icon_reset).setEnabled(!loading);
        fit.setEnabled(!loading);
        rounded.setEnabled(!loading);
        findViewById(R.id.custom_icon_add).setEnabled(!loading && (supported || hasPinnedEntry()));
        ((Button) findViewById(R.id.custom_icon_add)).setText(hasPinnedEntry() ? "更新桌面图标" : "添加到桌面");
        if (!supported && !hasPinnedEntry()) status.setText("当前桌面不支持应用内添加快捷入口，可更换支持此功能的桌面后使用。");
    }
    private void pinOrUpdate() {
        String title = name.getText().toString().trim();
        if (title.isEmpty()) { name.setError("请输入桌面名称"); name.requestFocus(); return; }
        if (loading || shortcuts == null || preview == null) return;
        persistOptions();
        Intent launch = new Intent(Intent.ACTION_MAIN).setClass(this, WelcomeActivity.class)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        Bitmap shortcutBitmap = Bitmap.createScaledBitmap(preview, 192, 192, true);
        ShortcutInfo entry = new ShortcutInfo.Builder(this, SHORTCUT_ID)
                .setActivity(new ComponentName(this, WelcomeActivity.class)).setShortLabel(title).setLongLabel(title)
                .setIcon(Icon.createWithBitmap(shortcutBitmap)).setIntent(launch).build();
        try {
            if (hasPinnedEntry()) {
                boolean accepted = shortcuts.updateShortcuts(Collections.singletonList(entry));
                status.setText(accepted ? "已提交图标更新，请返回桌面查看；桌面刷新可能稍有延迟。" : "暂时无法更新，请稍后再试。");
            } else if (shortcuts.isRequestPinShortcutSupported()) {
                boolean accepted = shortcuts.requestPinShortcut(entry, null);
                status.setText(accepted ? "已发出添加请求，请在桌面提示中确认。取消确认不会添加图标。" : "桌面未接受添加请求，请检查桌面设置后重试。");
            } else status.setText("当前桌面不支持添加此快捷入口。");
        } catch (IllegalArgumentException | IllegalStateException | SecurityException e) {
            status.setText("桌面暂时无法处理此请求，请稍后重试。");
        } finally { shortcutBitmap.recycle(); }
    }
    private void persistOptions() {
        if (preferences != null && name != null) preferences.edit().putString(NAME_KEY, name.getText().toString())
                .putInt(ROTATION_KEY, rotation).putBoolean(FIT_KEY, fit.isChecked())
                .putBoolean(ROUNDED_KEY, rounded.isChecked()).apply();
    }
    @Override protected void onResume() { super.onResume(); if (shortcuts != null) updateButtons(); }
    @Override protected void onPause() { persistOptions(); super.onPause(); }
    @Override protected void onDestroy() {
        generation++; images.shutdownNow();
        image.setImageDrawable(null);
        if (source != null) source.recycle();
        if (preview != null && preview != source) preview.recycle();
        super.onDestroy();
    }
    @Override public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) { finish(); return true; }
        return super.onOptionsItemSelected(item);
    }
}
