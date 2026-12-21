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
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Floating RetroPortal In-Game Overlay (right-edge swipe handle + live HUD pill + quick panel).
 * Works over any emulator without root once SYSTEM_ALERT_WINDOW is granted.
 */
class InGameOverlayService : Service() {
    companion object {
        const val ACTION_START = "com.portalos.retroportal.overlay.START"
        const val ACTION_STOP = "com.portalos.retroportal.overlay.STOP"
        const val ACTION_TOGGLE_PANEL = "com.portalos.retroportal.overlay.TOGGLE"
        const val ACTION_SHOW_PANEL = "com.portalos.retroportal.overlay.SHOW"
        const val ACTION_TOGGLE_HUD = "com.portalos.retroportal.overlay.TOGGLE_HUD"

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

    private val hudTick = object : Runnable {
        override fun run() {
            updateHudText()
            if (hudEnabled || ScreenCaptureHelper.isRecording) {
                mainHandler.postDelayed(this, 1000L)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        isRunning = true
        val prefs = getSharedPreferences("retroportal", MODE_PRIVATE)
        hudEnabled = prefs.getBoolean("overlay_hud_default", false)
        startForegroundSafe()
        addEdgeHandle()
        if (hudEnabled) showHud()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForegroundSafe()
        when (intent?.action) {
            ACTION_STOP -> {
                if (ScreenCaptureHelper.isRecording) ScreenCaptureHelper.stopRecording()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_SHOW_PANEL -> if (!panelVisible) showPanel()
            ACTION_TOGGLE_PANEL -> if (panelVisible) hidePanel() else showPanel()
            ACTION_TOGGLE_HUD -> {
                hudEnabled = !hudEnabled
                if (hudEnabled) showHud() else hideHud()
            }
            ACTION_START, null -> {
                if (edgeHandleView == null) addEdgeHandle()
                if (hudEnabled && hudView == null) showHud()
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        isRunning = false
        mainHandler.removeCallbacksAndMessages(null)
        scope.cancel()
        if (ScreenCaptureHelper.isRecording) ScreenCaptureHelper.stopRecording()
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
        val pill = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadii = floatArrayOf(dp(8).toFloat(), dp(8).toFloat(), 0f, 0f, 0f, 0f, dp(8).toFloat(), dp(8).toFloat())
                setColor(Color.parseColor("#B338BDF8"))
            }
        }
        val wrapper = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL or Gravity.END
            addView(pill, LinearLayout.LayoutParams(dp(7), dp(84)))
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
        val tv = TextView(this).apply {
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setPadding(dp(10), dp(5), dp(10), dp(5))
            background = GradientDrawable().apply {
                cornerRadius = dp(8).toFloat()
                setColor(Color.parseColor("#CC111827"))
                setStroke(dp(1), Color.parseColor("#8838BDF8"))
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
        val hz = Rg477mHardware.readRefreshRateHz(this)
        val ram = Rg477mHardware.readRamUsagePercent(this)
        val temp = Rg477mHardware.readBatteryTempC(this)
        val cpu = Rg477mHardware.cpuLabel(Rg477mHardware.readCpuMode(this))
        val rec = if (ScreenCaptureHelper.isRecording) "  ● REC" else ""
        tv.text = "${hz}Hz • RAM ${ram}% • ${String.format("%.1f", temp)}°C • $cpu$rec"
        tv.setTextColor(if (ScreenCaptureHelper.isRecording) Color.parseColor("#FF6B6B") else Color.WHITE)
    }

    private fun showPanel() {
        hidePanel()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
            setBackgroundColor(Color.parseColor("#66000000"))
            setOnClickListener { hidePanel() }
        }

        val drawer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(14), dp(14), dp(14))
            background = GradientDrawable().apply {
                cornerRadii = floatArrayOf(dp(14).toFloat(), dp(14).toFloat(), 0f, 0f, 0f, 0f, dp(14).toFloat(), dp(14).toFloat())
                setColor(Color.parseColor("#F0111827"))
                setStroke(dp(2), Color.parseColor("#FF38BDF8"))
            }
            setOnClickListener { /* consume backdrop taps */ }
        }

        // Header + PortalRetro 4-color accent bar
        drawer.addView(TextView(this).apply {
            text = "PORTAL IN-GAME"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding(0, 0, 0, dp(6))
        })
        val stripe = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("#EF4444", "#F59E0B", "#10B981", "#38BDF8").forEach { hex ->
            stripe.addView(
                View(this).apply { setBackgroundColor(Color.parseColor(hex)) },
                LinearLayout.LayoutParams(0, dp(3), 1f),
            )
        }
        drawer.addView(stripe, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(3)).apply {
            bottomMargin = dp(10)
        })

        val buttonsCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        // HUD Toggle
        val hudBtn = makeActionBtn("HUD: ${if (hudEnabled) "ON" else "OFF"}", if (hudEnabled) "#0284C7" else "#1F2937") {}
        hudBtn.setOnClickListener {
            hudEnabled = !hudEnabled
            if (hudEnabled) showHud() else hideHud()
            hudBtn.text = "HUD: ${if (hudEnabled) "ON" else "OFF"}"
            styleBtn(hudBtn, if (hudEnabled) "#0284C7" else "#1F2937")
        }
        buttonsCol.addView(hudBtn, btnLp())

        // Performance Profile (RG477M cpu_mode)
        val cpuBtn = makeActionBtn("Power: ${Rg477mHardware.cpuLabel(Rg477mHardware.readCpuMode(this))}", "#1F2937") {}
        cpuBtn.setOnClickListener {
            val modes = Rg477mHardware.CPU_MODES
            val cur = Rg477mHardware.readCpuMode(this)
            val idx = modes.indexOfFirst { it.first == cur }
            val next = modes[(idx + 1) % modes.size]
            if (Rg477mHardware.writeCpuMode(this, next.first)) {
                cpuBtn.text = "Power: ${next.second}"
                toast("Performance: ${next.second}")
                updateHudText()
            } else {
                toast("Grant 'Modify System Settings' in Portal Retro")
            }
        }
        buttonsCol.addView(cpuBtn, btnLp())

        // Fan Speed (RG477M fan_mode)
        val fanBtn = makeActionBtn("Fan: ${Rg477mHardware.fanLabel(Rg477mHardware.readFanMode(this))}", "#1F2937") {}
        fanBtn.setOnClickListener {
            val modes = Rg477mHardware.FAN_MODES
            val cur = Rg477mHardware.readFanMode(this)
            val idx = modes.indexOfFirst { it.first == cur }
            val next = modes[(idx + 1) % modes.size]
            if (Rg477mHardware.writeFanMode(this, next.first)) {
                fanBtn.text = "Fan: ${next.second}"
                toast("Fan: ${next.second}")
            } else {
                toast("Grant 'Modify System Settings' in Portal Retro")
            }
        }
        buttonsCol.addView(fanBtn, btnLp())

        // Scaling / Resolution Mode (switch_resolution_by_mode)
        val scaleBtn = makeActionBtn("Scaling: ${Rg477mHardware.readScalingMode(this)}", "#1F2937") {}
        scaleBtn.setOnClickListener {
            val modes = Rg477mHardware.SCALING_MODES
            val cur = Rg477mHardware.readScalingMode(this)
            val idx = modes.indexOf(cur)
            val next = modes[(idx + 1) % modes.size]
            if (Rg477mHardware.writeScalingMode(this, next)) {
                scaleBtn.text = "Scaling: $next"
                toast("Scaling: $next")
            } else {
                toast("Grant 'Modify System Settings' in Portal Retro")
            }
        }
        buttonsCol.addView(scaleBtn, btnLp())

        // RGB Joystick LEDs Quick Toggle (RG477M led_enable / KEY_LIGHT_SWITCH)
        val rgbOnInit = Rg477mHardware.readRgbEnabled(this)
        val rgbBtn = makeActionBtn("RGB LEDs: ${if (rgbOnInit) "ON" else "OFF"}", if (rgbOnInit) "#6D28D9" else "#1F2937") {}
        rgbBtn.setOnClickListener {
            val next = !Rg477mHardware.readRgbEnabled(this)
            if (Rg477mHardware.writeRgbEnabled(this, next)) {
                rgbBtn.text = "RGB LEDs: ${if (next) "ON" else "OFF"}"
                styleBtn(rgbBtn, if (next) "#6D28D9" else "#1F2937")
                toast("RGB LEDs: ${if (next) "ON" else "OFF"}")
            } else {
                toast("Grant 'Modify System Settings' in Portal Retro")
            }
        }
        buttonsCol.addView(rgbBtn, btnLp())

        // Save State / Load State (RetroArch UDP)
        val stateRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val saveBtn = makeActionBtn("Save State", "#065F46") {
            scope.launch {
                val ok = RetroArchUdp.saveState()
                toast(if (ok) "Save State sent (RetroArch)" else "RetroArch UDP unreachable")
            }
        }
        val loadBtn = makeActionBtn("Load State", "#1E40AF") {
            scope.launch {
                val ok = RetroArchUdp.loadState()
                toast(if (ok) "Load State sent (RetroArch)" else "RetroArch UDP unreachable")
            }
        }
        stateRow.addView(saveBtn, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(4) })
        stateRow.addView(loadBtn, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = dp(4) })
        buttonsCol.addView(stateRow, btnLp())

        // Screenshot (MediaProjection)
        val shotBtn = makeActionBtn("Screenshot (PNG)", "#374151") {
            hidePanel()
            mainHandler.postDelayed({
                ScreenCaptureHelper.takeScreenshot(this) { _, msg ->
                    toast(msg)
                }
            }, 220L)
        }
        buttonsCol.addView(shotBtn, btnLp())

        // Screen Recording (MediaProjection + MediaRecorder)
        val recBtn = makeActionBtn(
            if (ScreenCaptureHelper.isRecording) "■ Stop Recording" else "● Record Video (MP4)",
            if (ScreenCaptureHelper.isRecording) "#991B1B" else "#374151",
        ) {}
        recBtn.setOnClickListener {
            if (ScreenCaptureHelper.isRecording) {
                val (_, msg) = ScreenCaptureHelper.stopRecording()
                toast(msg)
                recBtn.text = "● Record Video (MP4)"
                styleBtn(recBtn, "#374151")
                updateHudText()
            } else {
                hidePanel()
                mainHandler.postDelayed({
                    val (ok, msg) = ScreenCaptureHelper.startRecording(this)
                    toast(msg)
                    if (ok && hudView == null) showHud()
                    updateHudText()
                }, 200L)
            }
        }
        buttonsCol.addView(recBtn, btnLp())

        // Close button
        val closeBtn = makeActionBtn("Close", "#111827") { hidePanel() }
        buttonsCol.addView(closeBtn, btnLp())

        val scroll = ScrollView(this).apply { addView(buttonsCol) }
        drawer.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))

        root.addView(drawer, LinearLayout.LayoutParams(dp(260), LinearLayout.LayoutParams.MATCH_PARENT))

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
        }
    }

    private fun hidePanel() {
        removeViewSafe(panelView)
        panelView = null
        panelVisible = false
    }

    private fun makeActionBtn(label: String, bgHex: String, onClick: () -> Unit): TextView =
        TextView(this).apply {
            text = label
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(9), dp(12), dp(9))
            styleBtn(this, bgHex)
            setOnClickListener { onClick() }
        }

    private fun styleBtn(tv: TextView, bgHex: String) {
        tv.background = GradientDrawable().apply {
            cornerRadius = dp(9).toFloat()
            setColor(Color.parseColor(bgHex))
            setStroke(dp(1), Color.parseColor("#44FFFFFF"))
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
