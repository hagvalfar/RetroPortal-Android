package com.portalos.retroportal.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import com.portalos.retroportal.R
import com.portalos.retroportal.ui.theme.PortalThemePalette
import com.portalos.retroportal.ui.theme.PortalThemes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Theme-adaptive RetroPortal In-Game Overlay (right-edge swipe handle + live HUD pill + drawer).
 * Dynamically reads the active PortalThemePalette so it looks 100% cohesive with the launcher.
 */
class InGameOverlayService : Service() {
    companion object {
        const val ACTION_START = "com.portalos.retroportal.overlay.START"
        const val ACTION_STOP = "com.portalos.retroportal.overlay.STOP"
        const val ACTION_TOGGLE_PANEL = "com.portalos.retroportal.overlay.TOGGLE"
        const val ACTION_SHOW_PANEL = "com.portalos.retroportal.overlay.SHOW"
        const val ACTION_TOGGLE_HUD = "com.portalos.retroportal.overlay.TOGGLE_HUD"
        const val ACTION_SCREENSHOT = "com.portalos.retroportal.overlay.SCREENSHOT"
        const val ACTION_CAPTURE_GRANTED = "com.portalos.retroportal.overlay.CAPTURE_GRANTED"

        private const val CHANNEL_ID = "retroportal_overlay"
        private const val NOTIF_ID = 7701

        @Volatile
        var isRunning: Boolean = false
            private set

        fun start(context: Context) {
            if (!Settings.canDrawOverlays(context)) return
            val i = Intent(context, InGameOverlayService::class.java).setAction(ACTION_START)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(i)
            } else {
                context.startService(i)
            }
        }

        fun stop(context: Context) {
            context.startService(Intent(context, InGameOverlayService::class.java).setAction(ACTION_STOP))
        }

        /**
         * Takes a screenshot from inside this service: on Android 10+ a MediaProjection may only be used
         * while a mediaProjection foreground service runs. Works without the overlay permission; if the
         * overlay itself is off, the service stops again once the screenshot is saved.
         */
        fun screenshot(context: Context) {
            val i = Intent(context, InGameOverlayService::class.java).setAction(ACTION_SCREENSHOT)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(i)
            } else {
                context.startService(i)
            }
        }

        fun togglePanel(context: Context) {
            if (!Settings.canDrawOverlays(context)) return
            val i = Intent(context, InGameOverlayService::class.java).setAction(ACTION_TOGGLE_PANEL)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(i)
            } else {
                context.startService(i)
            }
        }
    }

    private lateinit var wm: WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var edgeHandleView: View? = null
    private var hudView: TextView? = null
    private var panelView: View? = null

    private var hudEnabled = false
    private var panelVisible = false
    private var focusRingColor = Color.WHITE
    // Cached for the once-per-second HUD refresh; updated whenever the HUD is (re)created.
    private var hudPalette: PortalThemePalette? = null
    private val hasAnbernic by lazy { Rg477mHardware.hasAnbernicHardware(this) }

    /** The overlay UI (edge handle, HUD) only appears when the user turned the overlay on. */
    private fun overlayUiEnabled(): Boolean =
        getSharedPreferences("retroportal", MODE_PRIVATE).getBoolean("overlay_enabled", false) &&
            Settings.canDrawOverlays(this)

    private val hudTick = object : Runnable {
        override fun run() {
            updateHudText()
            if (hudEnabled || ScreenCaptureHelper.isRecording) {
                mainHandler.postDelayed(this, 1000L)
            }
        }
    }

    private fun activePalette(): PortalThemePalette {
        val prefs = getSharedPreferences("retroportal", MODE_PRIVATE)
        val base = PortalThemes.byId(prefs.getString("theme_id", "portal"))
        val rOverride = prefs.getFloat("radius_override", -1f)
        return if (rOverride >= 0f) base.copy(radiusDp = rOverride) else base
    }

    private fun withAlpha(argb: Int, alpha: Float): Int =
        Color.argb((alpha * 255).toInt().coerceIn(0, 255), Color.red(argb), Color.green(argb), Color.blue(argb))

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        isRunning = true
        val prefs = getSharedPreferences("retroportal", MODE_PRIVATE)
        hudEnabled = prefs.getBoolean("overlay_hud_default", false)
        startForegroundSafe()
        if (overlayUiEnabled()) {
            addEdgeHandle()
            if (hudEnabled) showHud()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForegroundSafe()
        when (intent?.action) {
            ACTION_STOP -> {
                if (ScreenCaptureHelper.isRecording) ScreenCaptureHelper.stopRecording()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_CAPTURE_GRANTED -> {
                // Consent was just given from the overlay: run the capture the user asked for.
                // The delay lets the system dialog disappear so it isn't captured.
                when (intent.getStringExtra(CaptureConsentActivity.EXTRA_PENDING)) {
                    CaptureConsentActivity.PENDING_SHOT -> mainHandler.postDelayed({ doScreenshot() }, 600L)
                    CaptureConsentActivity.PENDING_RECORD -> mainHandler.postDelayed({ doStartRecording() }, 600L)
                }
            }
            ACTION_SCREENSHOT -> {
                ScreenCaptureHelper.takeScreenshot(this) { _, msg ->
                    toast(msg)
                    if (!overlayUiEnabled()) stopSelf()
                }
                return if (overlayUiEnabled()) START_STICKY else START_NOT_STICKY
            }
            ACTION_SHOW_PANEL -> if (!panelVisible) showPanel()
            ACTION_TOGGLE_PANEL -> if (panelVisible) hidePanel() else showPanel()
            ACTION_TOGGLE_HUD -> {
                hudEnabled = !hudEnabled
                if (hudEnabled) showHud() else hideHud()
            }
            ACTION_START, null -> {
                removeViewSafe(edgeHandleView); edgeHandleView = null
                if (!overlayUiEnabled()) return START_STICKY
                addEdgeHandle()
                if (hudEnabled) {
                    removeViewSafe(hudView); hudView = null
                    showHud()
                }
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        isRunning = false
        mainHandler.removeCallbacksAndMessages(null)
        scope.cancel()
        // Without this foreground service the projection may not be used any more (Android 10+).
        ScreenCaptureHelper.releaseProjection()
        removeViewSafe(edgeHandleView); edgeHandleView = null
        removeViewSafe(hudView); hudView = null
        removeViewSafe(panelView); panelView = null
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startForegroundSafe() {
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(CHANNEL_ID, "RetroPortal Overlay", NotificationManager.IMPORTANCE_LOW)
            nm.createNotificationChannel(ch)
        }
        val notif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }.setContentTitle("Portal Retro Overlay")
            .setContentText("Swipe right edge or press hotkey to open")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val fgsType = if (ScreenCaptureHelper.hasPermission()) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE or ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            } else {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            }
            runCatching { startForeground(NOTIF_ID, notif, fgsType) }
                .onFailure {
                    runCatching { startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE) }
                }
        } else {
            startForeground(NOTIF_ID, notif)
        }
    }

    private fun overlayType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

    private fun dp(v: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()

    private fun addEdgeHandle() {
        if (edgeHandleView != null) return
        val pal = activePalette()
        val accent = pal.accents[3].toArgb()
        val r = if (pal.pixel) 0f else dp(8).toFloat()

        val pill = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadii = floatArrayOf(r, r, 0f, 0f, 0f, 0f, r, r)
                setColor(withAlpha(accent, 0.78f))
                setStroke(dp(1), withAlpha(pal.text.toArgb(), 0.35f))
            }
        }
        val wrapper = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL or Gravity.END
            addView(pill, LinearLayout.LayoutParams(dp(7), dp(88)))
            var downX = 0f
            var triggered = false
            setOnTouchListener { _, ev ->
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        downX = ev.rawX
                        triggered = false
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        if (!triggered && (downX - ev.rawX) > dp(22)) {
                            triggered = true
                            showPanel()
                        }
                        true
                    }
                    MotionEvent.ACTION_UP -> {
                        if (!triggered && kotlin.math.abs(downX - ev.rawX) < dp(12)) {
                            showPanel()
                        }
                        true
                    }
                    else -> false
                }
            }
        }

        val params = WindowManager.LayoutParams(
            dp(22),
            dp(140),
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
        }
        runCatching { wm.addView(wrapper, params); edgeHandleView = wrapper }
    }

    private fun showHud() {
        if (hudView != null) {
            updateHudText()
            return
        }
        val pal = activePalette().also { hudPalette = it }
        val r = if (pal.pixel) 0f else dp(pal.radiusDp.toInt().coerceIn(4, 10)).toFloat()
        val tv = TextView(this).apply {
            setTextColor(pal.text.toArgb())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.create(if (pal.pixel) Typeface.MONOSPACE else Typeface.SANS_SERIF, Typeface.BOLD)
            setPadding(dp(10), dp(5), dp(10), dp(5))
            background = GradientDrawable().apply {
                cornerRadius = r
                setColor(withAlpha(pal.bgTop.toArgb(), 0.88f))
                setStroke(dp(1), withAlpha(pal.accents[3].toArgb(), 0.85f))
            }
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(12)
            y = dp(12)
        }
        runCatching {
            wm.addView(tv, params)
            hudView = tv
            mainHandler.removeCallbacks(hudTick)
            mainHandler.post(hudTick)
        }
    }

    private fun hideHud() {
        if (!ScreenCaptureHelper.isRecording) {
            mainHandler.removeCallbacks(hudTick)
        }
        removeViewSafe(hudView)
        hudView = null
    }

    private fun updateHudText() {
        val tv = hudView ?: return
        val pal = hudPalette ?: activePalette().also { hudPalette = it }
        val hz = Rg477mHardware.readRefreshRateHz(this)
        val ram = Rg477mHardware.readRamUsagePercent(this)
        val temp = Rg477mHardware.readBatteryTempC(this)
        val cpuPart = if (hasAnbernic) "  •  ${Rg477mHardware.cpuLabel(Rg477mHardware.readCpuMode(this))}" else ""
        val rec = if (ScreenCaptureHelper.isRecording) "  [REC]" else ""
        tv.text = "${hz}Hz  •  RAM ${ram}%  •  ${String.format(java.util.Locale.US, "%.1f", temp)}°C$cpuPart$rec"
        tv.setTextColor(if (ScreenCaptureHelper.isRecording) pal.accents[0].toArgb() else pal.text.toArgb())
    }

    private fun showPanel() {
        hidePanel()
        val pal = activePalette()
        val tf = if (pal.pixel) Typeface.MONOSPACE else Typeface.SANS_SERIF
        val r = if (pal.pixel) 0f else dp(pal.radiusDp.toInt().coerceIn(8, 18)).toFloat()
        val accent = pal.accents[3].toArgb()
        val surface = pal.surface.toArgb()
        val surfaceSel = pal.surfaceSelected.toArgb()
        val textCol = pal.text.toArgb()
        val subCol = pal.sub.toArgb()
        val onAccCol = pal.onAccent.toArgb()
        focusRingColor = textCol

        // Controller support: B (A with Nintendo layout) or Back closes, A (B) activates the focused button.
        val swap = getSharedPreferences("retroportal", MODE_PRIVATE).getBoolean("swap_buttons", false)
        val backCode = if (swap) KeyEvent.KEYCODE_BUTTON_A else KeyEvent.KEYCODE_BUTTON_B
        val okCode = if (swap) KeyEvent.KEYCODE_BUTTON_B else KeyEvent.KEYCODE_BUTTON_A
        var firstButton: View? = null

        val root = object : LinearLayout(this) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                when (event.keyCode) {
                    KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE, backCode -> {
                        if (event.action == KeyEvent.ACTION_UP) hidePanel()
                        return true
                    }
                    okCode -> {
                        if (event.action == KeyEvent.ACTION_UP) {
                            val focused = findFocus()
                            if (focused != null && focused !== this) focused.performClick() else firstButton?.requestFocus()
                        }
                        return true
                    }
                }
                return super.dispatchKeyEvent(event)
            }
        }.apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
            setBackgroundColor(Color.parseColor("#73000000"))
            setOnClickListener { hidePanel() }
            // Clickable layouts become focusable by default on Android 8+; keep D-pad focus on the buttons.
            isFocusable = false
        }

        val drawer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(14), dp(14), dp(14))
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(withAlpha(pal.bgTop.toArgb(), 0.97f), withAlpha(pal.bgBottom.toArgb(), 0.97f)),
            ).apply {
                cornerRadii = floatArrayOf(r, r, 0f, 0f, 0f, 0f, r, r)
                setStroke(dp(2), accent)
            }
            setOnClickListener { }
            isFocusable = false
        }

        // Header matching PortalRetro launcher
        drawer.addView(TextView(this).apply {
            text = "PORTAL IN-GAME"
            setTextColor(textCol)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.create(tf, Typeface.BOLD)
            letterSpacing = 0.08f
            setPadding(0, 0, 0, dp(3))
        })
        drawer.addView(TextView(this).apply {
            text = "Theme: ${pal.nameEn}"
            setTextColor(subCol)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            typeface = tf
            setPadding(0, 0, 0, dp(7))
        })

        // Classic 4-color PortalRetro stripe
        val stripe = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        pal.accents.forEach { c ->
            stripe.addView(
                View(this).apply { setBackgroundColor(c.toArgb()) },
                LinearLayout.LayoutParams(0, dp(3), 1f),
            )
        }
        drawer.addView(stripe, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(3)).apply {
            bottomMargin = dp(10)
        })

        val buttonsCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        // HUD Toggle
        val hudBtn = makeBtn(
            "HUD: ${if (hudEnabled) "ON" else "OFF"}",
            if (hudEnabled) accent else surface,
            if (hudEnabled) onAccCol else textCol,
            accent,
            pal.dim.toArgb(),
            r, tf,
            R.drawable.ic_ui_hud,
        ) {}
        hudBtn.setOnClickListener {
            hudEnabled = !hudEnabled
            if (hudEnabled) showHud() else hideHud()
            hudBtn.text = "HUD: ${if (hudEnabled) "ON" else "OFF"}"
            val nextFg = if (hudEnabled) onAccCol else textCol
            hudBtn.setTextColor(nextFg)
            setBtnIcon(hudBtn, R.drawable.ic_ui_hud, nextFg)
            styleBtn(hudBtn, if (hudEnabled) accent else surface, if (hudEnabled) accent else pal.dim.toArgb(), r)
        }
        buttonsCol.addView(hudBtn, btnLp())
        firstButton = hudBtn

        // Anbernic-specific hardware controls (only shown on supported devices)
        if (Rg477mHardware.hasAnbernicHardware(this)) {
            val cpuBtn = makeBtn(
                "POWER: ${Rg477mHardware.cpuLabel(Rg477mHardware.readCpuMode(this))}",
                surface, textCol, pal.dim.toArgb(), pal.dim.toArgb(), r, tf,
                R.drawable.ic_ui_power,
            ) {}
            cpuBtn.setOnClickListener {
                val modes = Rg477mHardware.CPU_MODES
                val cur = Rg477mHardware.readCpuMode(this)
                val idx = modes.indexOfFirst { it.first == cur }
                val next = modes[(idx + 1) % modes.size]
                if (Rg477mHardware.writeCpuMode(this, next.first)) {
                    cpuBtn.text = "POWER: ${next.second}"
                    toast("Performance: ${next.second}")
                    updateHudText()
                } else {
                    toast("Grant 'Modify system settings' in Settings")
                }
            }
            buttonsCol.addView(cpuBtn, btnLp())

            val fanBtn = makeBtn(
                "FAN: ${Rg477mHardware.fanLabel(Rg477mHardware.readFanMode(this))}",
                surface, textCol, pal.dim.toArgb(), pal.dim.toArgb(), r, tf,
                R.drawable.ic_ui_fan,
            ) {}
            fanBtn.setOnClickListener {
                val modes = Rg477mHardware.FAN_MODES
                val cur = Rg477mHardware.readFanMode(this)
                val idx = modes.indexOfFirst { it.first == cur }
                val next = modes[(idx + 1) % modes.size]
                if (Rg477mHardware.writeFanMode(this, next.first)) {
                    fanBtn.text = "FAN: ${next.second}"
                    toast("Fan: ${next.second}")
                } else {
                    toast("Grant 'Modify system settings' in Settings")
                }
            }
            buttonsCol.addView(fanBtn, btnLp())

            val scaleBtn = makeBtn(
                "RESOLUTION: ${Rg477mHardware.readScalingMode(this)}",
                surface, textCol, pal.dim.toArgb(), pal.dim.toArgb(), r, tf,
                R.drawable.ic_ui_scale,
            ) {}
            scaleBtn.setOnClickListener {
                val modes = Rg477mHardware.SCALING_MODES
                val cur = Rg477mHardware.readScalingMode(this)
                val idx = modes.indexOf(cur)
                val next = modes[(idx + 1) % modes.size]
                if (Rg477mHardware.writeScalingMode(this, next)) {
                    scaleBtn.text = "RESOLUTION: $next"
                    toast("Resolution mode: $next")
                } else {
                    toast("Grant 'Modify system settings' in Settings")
                }
            }
            buttonsCol.addView(scaleBtn, btnLp())
        }

        // RGB control only shown when device is rooted
        if (Rg477mHardware.isDeviceRooted()) {
            val rgbNativeBtn = makeBtn(
                "RGB / LED CONTROL",
                surfaceSel, textCol, pal.accents[1].toArgb(), pal.accents[1].toArgb(), r, tf,
                R.drawable.ic_ui_rgb,
            ) {
                hidePanel()
                Rg477mHardware.openAnbernicControlCenter(this)
            }
            buttonsCol.addView(rgbNativeBtn, btnLp())
        }

        // Save State / Load State (RetroArch UDP)
        val stateRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val saveBtn = makeBtn("SAVE", surface, textCol, pal.accents[2].toArgb(), pal.accents[2].toArgb(), r, tf, R.drawable.ic_ui_save, centered = true) {
            scope.launch {
                toast(retroArchMessage(RetroArchUdp.saveState(), "Save State"))
            }
        }
        val loadBtn = makeBtn("LOAD", surface, textCol, accent, accent, r, tf, R.drawable.ic_ui_load, centered = true) {
            scope.launch {
                toast(retroArchMessage(RetroArchUdp.loadState(), "Load State"))
            }
        }
        stateRow.addView(saveBtn, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(4) })
        stateRow.addView(loadBtn, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = dp(4) })
        buttonsCol.addView(stateRow, btnLp())

        // Screenshot & Record row
        val mediaRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val shotBtn = makeBtn("SHOT", surface, textCol, pal.dim.toArgb(), pal.dim.toArgb(), r, tf, R.drawable.ic_ui_camera, centered = true) {
            hidePanel()
            if (!ScreenCaptureHelper.hasPermission()) {
                // No consent yet (or the last session ended): ask right here instead of sending the user to Settings.
                CaptureConsentActivity.request(this, CaptureConsentActivity.PENDING_SHOT)
            } else {
                mainHandler.postDelayed({ doScreenshot() }, 220L)
            }
        }
        val recActive = ScreenCaptureHelper.isRecording
        val recBtn = makeBtn(
            if (recActive) "STOP" else "REC",
            if (recActive) pal.accents[0].toArgb() else surface,
            if (recActive) onAccCol else textCol,
            if (recActive) pal.accents[0].toArgb() else pal.dim.toArgb(),
            pal.dim.toArgb(), r, tf,
            if (recActive) R.drawable.ic_ui_stop else R.drawable.ic_ui_record,
            centered = true,
        ) {}
        recBtn.setOnClickListener {
            if (ScreenCaptureHelper.isRecording) {
                val (_, msg) = ScreenCaptureHelper.stopRecording()
                toast(msg)
                recBtn.text = "REC"
                recBtn.setTextColor(textCol)
                setBtnIcon(recBtn, R.drawable.ic_ui_record, textCol)
                styleBtn(recBtn, surface, pal.dim.toArgb(), r)
                updateHudText()
            } else {
                hidePanel()
                if (!ScreenCaptureHelper.hasPermission()) {
                    CaptureConsentActivity.request(this, CaptureConsentActivity.PENDING_RECORD)
                } else {
                    mainHandler.postDelayed({ doStartRecording() }, 200L)
                }
            }
        }
        mediaRow.addView(shotBtn, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(4) })
        mediaRow.addView(recBtn, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = dp(4) })
        buttonsCol.addView(mediaRow, btnLp())

        // Close
        buttonsCol.addView(makeBtn("CLOSE", pal.bgTop.toArgb(), subCol, pal.dim.toArgb(), pal.dim.toArgb(), r, tf, R.drawable.ic_ui_close, centered = true) { hidePanel() }, btnLp())

        val scroll = ScrollView(this).apply { addView(buttonsCol) }
        drawer.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        root.addView(drawer, LinearLayout.LayoutParams(dp(258), LinearLayout.LayoutParams.MATCH_PARENT))

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        )
        runCatching {
            wm.addView(root, params)
            panelView = root
            panelVisible = true
            // Works when opened by hotkey (non-touch mode); after a touch swipe the first D-pad press focuses.
            root.post { firstButton?.requestFocus() }
        }
    }

    private fun retroArchMessage(result: RetroArchUdp.Result, action: String): String = when (result) {
        RetroArchUdp.Result.SENT -> "$action sent to RetroArch"
        RetroArchUdp.Result.NO_CONTENT -> "$action: no game running in RetroArch"
        RetroArchUdp.Result.UNREACHABLE ->
            "RetroArch not reachable — enable Settings → Network → Network Commands in RetroArch"
    }

    private fun doScreenshot() {
        ScreenCaptureHelper.takeScreenshot(this) { _, msg -> toast(msg) }
    }

    private fun doStartRecording() {
        val (ok, msg) = ScreenCaptureHelper.startRecording(this)
        toast(msg)
        if (ok && hudView == null) showHud()
        updateHudText()
    }

    private fun hidePanel() {
        removeViewSafe(panelView)
        panelView = null
        panelVisible = false
    }

    private fun setBtnIcon(tv: TextView, @DrawableRes iconRes: Int, tintColor: Int) {
        val d = ContextCompat.getDrawable(this, iconRes)?.mutate() ?: return
        val sz = dp(16)
        d.setBounds(0, 0, sz, sz)
        d.setTint(tintColor)
        tv.setCompoundDrawablesRelative(d, null, null, null)
        tv.compoundDrawablePadding = dp(8)
    }

    private fun makeBtn(
        label: String,
        bgColor: Int,
        textColor: Int,
        strokeColor: Int,
        @Suppress("UNUSED_PARAMETER") fallback: Int,
        radius: Float,
        tf: Typeface,
        @DrawableRes iconRes: Int,
        centered: Boolean = false,
        onClick: () -> Unit,
    ): TextView = TextView(this).apply {
        text = label
        setTextColor(textColor)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
        typeface = Typeface.create(tf, Typeface.BOLD)
        isFocusable = true
        isClickable = true
        setOnFocusChangeListener { v, hasFocus ->
            val s = if (hasFocus) 1.035f else 1f
            v.animate().scaleX(s).scaleY(s).setDuration(100L).start()
        }
        gravity = if (centered) Gravity.CENTER else Gravity.CENTER_VERTICAL or Gravity.START
        setPadding(dp(if (centered) 10 else 12), dp(9), dp(10), dp(9))
        setBtnIcon(this, iconRes, textColor)
        styleBtn(this, bgColor, strokeColor, radius)
        setOnClickListener { onClick() }
    }

    /** Button background with the launcher's focus look: a 3dp text-colored frame when focused. */
    private fun styleBtn(tv: TextView, bgColor: Int, strokeColor: Int, radius: Float) {
        fun frame(width: Int, color: Int) = GradientDrawable().apply {
            cornerRadius = radius
            setColor(bgColor)
            setStroke(width, color)
        }
        tv.background = StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_focused), frame(dp(3), focusRingColor))
            addState(intArrayOf(android.R.attr.state_pressed), frame(dp(2), focusRingColor))
            addState(intArrayOf(), frame(dp(1), withAlpha(strokeColor, 0.55f)))
        }
    }

    private fun btnLp(): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(7)
        }

    private fun removeViewSafe(v: View?) {
        if (v != null) runCatching { wm.removeView(v) }
    }

    private fun toast(msg: String) {
        mainHandler.post { Toast.makeText(this, msg, Toast.LENGTH_SHORT).show() }
    }
}
