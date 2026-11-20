package com.pixelquota.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import android.os.Build
import android.util.SizeF
import android.widget.RemoteViews
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit
import kotlin.math.floor
import kotlin.math.roundToInt

open class QuotaWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        WidgetDisplay.refresh(context, ids, force = true)
        QuotaWork.schedule(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context, manager: AppWidgetManager, widgetId: Int, options: Bundle
    ) {
        WidgetDisplay.refresh(context, intArrayOf(widgetId), force = true)
    }

    override fun onDeleted(context: Context, ids: IntArray) {
        WidgetDisplay.forget(ids)
    }

    override fun onDisabled(context: Context) {
        if (WidgetDisplay.ids(context).isEmpty()) {
            WorkManager.getInstance(context).cancelUniqueWork(QuotaWork.PERIODIC)
        }
    }
}

class WideQuotaWidget : QuotaWidget()

internal object WidgetDisplay {
    private val faces = mutableMapOf<Int, WidgetFace>()
    private var spriteAtlas: PixelArt.Sprites? = null

    fun ids(context: Context): IntArray {
        val manager = AppWidgetManager.getInstance(context)
        return manager.getAppWidgetIds(ComponentName(context, QuotaWidget::class.java)) +
            manager.getAppWidgetIds(ComponentName(context, WideQuotaWidget::class.java))
    }

    @Synchronized fun forget(ids: IntArray) {
        ids.forEach { faces.remove(it) }
    }

    @Synchronized fun refresh(context: Context, ids: IntArray = ids(context), force: Boolean = false) {
        if (ids.isEmpty()) return
        val manager = AppWidgetManager.getInstance(context)
        val repo = QuotaRepository(context)
        val face = repo.face(nowSeconds())
        for (id in ids) {
            if (!force && faces[id] == face) continue
            val wide = manager.getAppWidgetInfo(id)?.provider?.className == WideQuotaWidget::class.java.name
            val options = manager.getAppWidgetOptions(id)
            @Suppress("DEPRECATION")
            val sizes = if (Build.VERSION.SDK_INT >= 31) {
                options.getParcelableArrayList<SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES)
                    .orEmpty().filter { it.width > 0 && it.height > 0 }.distinct().take(4)
            } else emptyList()

            val views = if (Build.VERSION.SDK_INT >= 31 && sizes.isNotEmpty()) {
                RemoteViews(sizes.associateWith { view(context, face, it.width, it.height, wide) })
            } else {
                view(context, face,
                    options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, if (wide) 222 else 148).toFloat(),
                    options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 54).toFloat(), wide)
            }
            manager.updateAppWidget(id, views)
            faces[id] = face
        }
    }

    @Synchronized fun image(
        context: Context, face: WidgetFace, pixelWidth: Int, pixelHeight: Int, wide: Boolean = false
    ): Bitmap {
        val sprites = spriteAtlas ?: loadSprites(context).also { spriteAtlas = it }
        val scale = minOf(pixelWidth / PixelArt.MIN_WIDTH, pixelHeight / PixelArt.HEIGHT)
            .coerceIn(1, 5)
        val maxWidth = if (wide) PixelArt.MAX_WIDE_WIDTH else PixelArt.MAX_WIDTH
        val width = (pixelWidth / scale).coerceIn(PixelArt.MIN_WIDTH, maxWidth)
        val drawing = Bitmap.createBitmap(PixelArt.render(width, scale, face, sprites), width * scale,
            PixelArt.HEIGHT * scale, Bitmap.Config.ARGB_8888).apply { density = Bitmap.DENSITY_NONE }
        val fit = minOf(pixelWidth.toFloat() / drawing.width, pixelHeight.toFloat() / drawing.height)
        if (fit >= 1f) return drawing
        val fittedWidth = (drawing.width * fit).toInt().coerceAtLeast(1)
        val fittedHeight = (drawing.height * fit).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(drawing, fittedWidth, fittedHeight, false).also {
            it.density = Bitmap.DENSITY_NONE
            if (it !== drawing) drawing.recycle()
        }
    }

    private fun loadSprites(context: Context): PixelArt.Sprites {
        val bitmap = BitmapFactory.decodeResource(context.resources, R.drawable.season_atlas)
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        bitmap.recycle()
        return PixelArt.Sprites(pixels)
    }

    private fun view(context: Context, face: WidgetFace, width: Float, height: Float, wide: Boolean): RemoteViews {
        val density = context.resources.displayMetrics.density
        val bitmap = image(context, face, floor(width * density).roundToInt(),
            floor(height * density).roundToInt(), wide)
        val click = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val indicator = when (face.indicator) {
            Indicator.DEMO -> "模拟数据"
            Indicator.STALE -> "数据可能过期"
            Indicator.UNAVAILABLE -> "暂无同步数据"
            Indicator.NONE -> "Codex"
        }
        return RemoteViews(context.packageName, R.layout.quota_widget).apply {
            setImageViewBitmap(R.id.quota_art, bitmap)
            setContentDescription(R.id.quota_art,
                "$indicator。5 小时额度 ${face.five}，重置 ${face.fiveReset}。周额度 ${face.week}，重置 ${face.weekReset}。")
            setOnClickPendingIntent(R.id.quota_art, click)
        }
    }
}

class QuotaWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val synced = QuotaRepository(applicationContext).sync()
        WidgetDisplay.refresh(applicationContext)
        return if (!synced && runAttemptCount < 2) Result.retry() else Result.success()
    }
}

internal object QuotaWork {
    const val PERIODIC = "quota-periodic"
    private const val ONCE = "quota-once"
    private val connected = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    fun schedule(context: Context, refreshNow: Boolean = true) {
        val repo = QuotaRepository(context)
        val manager = WorkManager.getInstance(context)
        if (WidgetDisplay.ids(context).isEmpty() || repo.demo || !repo.ready) {
            manager.cancelUniqueWork(PERIODIC)
        } else {
            manager.enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.UPDATE,
                PeriodicWorkRequestBuilder<QuotaWorker>(15, TimeUnit.MINUTES)
                    .setInitialDelay(15, TimeUnit.MINUTES).setConstraints(connected).build())
            if (refreshNow) syncNow(context)
        }
    }

    fun syncNow(context: Context) {
        WorkManager.getInstance(context).enqueueUniqueWork(ONCE, ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<QuotaWorker>().setConstraints(connected).build())
    }
}
