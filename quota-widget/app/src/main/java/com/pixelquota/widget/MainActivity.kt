package com.pixelquota.widget

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.view.WindowInsets
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import java.text.DateFormat
import java.util.Date
import java.util.concurrent.Executors
import kotlin.math.roundToInt

class MainActivity : Activity(), SharedPreferences.OnSharedPreferenceChangeListener {
    private lateinit var repo: QuotaRepository
    private lateinit var column: LinearLayout
    private lateinit var preview: ImageView
    private lateinit var weekly: TextView
    private lateinit var five: TextView
    private lateinit var info: TextView
    private lateinit var demo: Switch
    private lateinit var sliders: LinearLayout
    private lateinit var pairing: LinearLayout
    private lateinit var phone: LinearLayout
    private lateinit var changeSource: Button
    private lateinit var connectPhone: Button
    private lateinit var openLogin: Button
    private lateinit var loginTip: TextView
    private lateinit var weekSlider: SeekBar
    private lateinit var fiveSlider: SeekBar
    private var updating = false
    private val loginExecutor = Executors.newSingleThreadExecutor()
    private var connecting = false
    private var deviceCode: String? = null
    private var loginMessage = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        repo = QuotaRepository(this)
        window.statusBarColor = PixelArt.PAPER
        window.navigationBarColor = PixelArt.PAPER
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR

        column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(14), dp(22), dp(24))
        }
        val scroll = ScrollView(this).apply {
            setBackgroundColor(PixelArt.PAPER)
            addView(column)
            isFillViewport = true
        }
        if (Build.VERSION.SDK_INT >= 30) {
            scroll.setOnApplyWindowInsetsListener { view, insets ->
                val safe = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                view.setPadding(safe.left, safe.top, safe.right, maxOf(safe.bottom,
                    insets.getInsets(WindowInsets.Type.ime()).bottom))
                insets
            }
        }
        setContentView(scroll)
        column.addView(text("额度草坪", 28))
        preview = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        column.addView(preview, LinearLayout.LayoutParams(-1, dp(100)).apply { topMargin = dp(8) })
        weekly = text("", 17)
        five = text("", 17)
        info = text("", 14)
        column.addView(weekly)
        column.addView(five)
        column.addView(info, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })

        demo = Switch(this).apply {
            text = "模拟数据模式"
            setTextColor(PixelArt.INK)
            setOnCheckedChangeListener { _, checked ->
                if (!updating) {
                    repo.setDemo(checked)
                    updateSource()
                }
            }
        }
        column.addView(demo, LinearLayout.LayoutParams(-1, dp(56)))

        sliders = section()
        weekSlider = slider("周额度", true)
        fiveSlider = slider("5 小时额度", false)

        changeSource = Button(this).apply {
            setOnClickListener {
                repo.setPhoneMode(!repo.phoneMode)
                updateSource()
            }
        }
        column.addView(changeSource)
        phone = section()
        phone.addView(text("在手机上连接 ChatGPT 账号。首次登录后，小组件可以在后台查询智能体额度。", 14))
        loginTip = text("", 14)
        phone.addView(loginTip)
        connectPhone = Button(this).apply {
            setOnClickListener { connectAccount(disconnect = repo.phoneConnected) }
        }
        phone.addView(connectPhone)
        openLogin = Button(this).apply {
            text = "复制代码并打开 OpenAI 验证页"
            setOnClickListener {
                val value = deviceCode ?: return@setOnClickListener
                getSystemService(ClipboardManager::class.java)
                    .setPrimaryClip(ClipData.newPlainText("OpenAI 验证代码", value))
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://auth.openai.com/codex/device"))
                if (runCatching { startActivity(intent) }.isFailure) {
                    loginMessage = "请在浏览器打开 auth.openai.com/codex/device 并粘贴验证代码。"
                    show()
                }
            }
        }
        phone.addView(openLogin)

        pairing = section()
        pairing.addView(text("粘贴电脑程序生成的配对码。电脑和手机需能访问同一局域网。", 14))
        val code = EditText(this).apply {
            hint = "电脑配对码"
            setSingleLine(true)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            isSaveEnabled = false
        }
        pairing.addView(code)
        pairing.addView(Button(this).apply {
            text = "保存配对"
            setOnClickListener {
                val parsed = runCatching { Pairing.parse(code.text.toString()) }.getOrElse {
                    code.error = "配对码格式不正确"
                    return@setOnClickListener
                }
                repo.pair(parsed)
                code.text.clear()
                updateSource()
            }
        })
        preview.addOnLayoutChangeListener { _, left, _, right, _, oldLeft, _, oldRight, _ ->
            if (right - left != oldRight - oldLeft) show()
        }
    }

    override fun onStart() {
        super.onStart()
        repo.prefs.registerOnSharedPreferenceChangeListener(this)
        val lastSync = repo.snapshot().sampledAt
        QuotaWork.schedule(this, refreshNow = lastSync == null || nowSeconds() - lastSync >= 15 * 60)
        show()
    }

    override fun onStop() {
        repo.prefs.unregisterOnSharedPreferenceChangeListener(this)
        super.onStop()
    }

    override fun onDestroy() {
        loginExecutor.shutdownNow()
        super.onDestroy()
    }

    override fun onSharedPreferenceChanged(prefs: SharedPreferences, key: String?) = show()

    private fun show() {
        val snapshot = repo.snapshot()
        val face = snapshot.face(nowSeconds(), repo.demo)
        val date = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
        fun time(seconds: Long?) = seconds?.let { date.format(Date(it * 1000)) } ?: "--"
        weekly.text = getString(R.string.weekly_detail, face.week, time(snapshot.weekly.resetSeconds))
        five.text = getString(R.string.five_detail, face.five, time(snapshot.fiveHours.resetSeconds))
        val source = when {
            repo.demo -> "模拟数据"
            repo.phoneMode -> "手机连接的 ChatGPT 账号"
            else -> "Windows 桥接"
        }
        val status = when {
            repo.demo -> "随滑块即时更新"
            !repo.ready -> if (repo.phoneMode) "请连接 ChatGPT 账号，开启后台同步" else "等待配对"
            repo.status == "failed" -> if (snapshot.sampledAt != null) "同步失败，显示上次数据" else "同步失败"
            snapshot.sampledAt == null -> "等待首次同步"
            face.indicator == Indicator.STALE -> "数据可能过期"
            else -> "已同步"
        }
        info.text = getString(R.string.sync_detail, source, status, time(snapshot.sampledAt))
        updating = true
        demo.isChecked = repo.demo
        sliders.visibility = if (repo.demo) View.VISIBLE else View.GONE
        changeSource.visibility = if (repo.demo) View.GONE else View.VISIBLE
        changeSource.isEnabled = !connecting
        changeSource.text = if (repo.phoneMode) "改用 Windows 桥接" else "改用手机账号"
        pairing.visibility = if (!repo.demo && !repo.phoneMode) View.VISIBLE else View.GONE
        phone.visibility = if (!repo.demo && repo.phoneMode) View.VISIBLE else View.GONE
        connectPhone.isEnabled = !connecting
        connectPhone.text = if (repo.phoneConnected) "断开手机账号" else "连接 ChatGPT 账号"
        openLogin.visibility = if (deviceCode == null) View.GONE else View.VISIBLE
        loginTip.text = deviceCode?.let { "验证代码：$it。完成网页登录后返回此页。" } ?: loginMessage
        loginTip.visibility = if (loginTip.text.isEmpty()) View.GONE else View.VISIBLE
        if (repo.demo) {
            weekSlider.progress = snapshot.weekly.remaining ?: 68
            fiveSlider.progress = snapshot.fiveHours.remaining ?: 42
        }
        updating = false
        if (preview.width > 0) {
            preview.setImageBitmap(WidgetDisplay.image(this, face, preview.width, dp(92)))
        }
    }

    private fun updateSource() {
        WidgetDisplay.refresh(this)
        QuotaWork.schedule(this)
        if (!repo.demo && repo.ready && WidgetDisplay.ids(this).isEmpty()) QuotaWork.syncNow(this)
    }

    private fun connectAccount(disconnect: Boolean) {
        connecting = true
        loginMessage = if (disconnect) "正在断开账号…" else "正在向 OpenAI 请求验证代码…"
        show()
        loginExecutor.execute {
            val result = runCatching {
                if (disconnect) repo.logoutPhone() else repo.loginPhone { value ->
                    runOnUiThread {
                        if (!isDestroyed) {
                            deviceCode = value
                            show()
                        }
                    }
                }
            }
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                connecting = false
                deviceCode = null
                loginMessage = when {
                    result.isSuccess -> ""
                    disconnect -> "断开账号失败，请重试。"
                    else -> "连接失败。请检查网络、账号的设备代码授权设置后重试。"
                }
                if (result.isSuccess) updateSource()
                show()
            }
        }
    }

    private fun section() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        column.addView(this)
    }

    private fun slider(title: String, weekly: Boolean): SeekBar {
        sliders.addView(text(title, 15))
        return SeekBar(this).apply {
            contentDescription = title
            max = 100
            val tint = ColorStateList.valueOf(PixelArt.BLUE)
            thumbTintList = tint
            progressTintList = tint
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onStartTrackingTouch(seekBar: SeekBar) = Unit
                override fun onStopTrackingTouch(seekBar: SeekBar) = Unit
                override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
                    if (fromUser) {
                        repo.setDemoValue(weekly, progress)
                        WidgetDisplay.refresh(this@MainActivity)
                    }
                }
            })
            sliders.addView(this)
        }
    }

    private fun text(value: String, sp: Int) = TextView(this).apply {
        text = value
        textSize = sp.toFloat()
        setTextColor(PixelArt.INK)
        setLineSpacing(dp(4).toFloat(), 1f)
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).roundToInt()
}
