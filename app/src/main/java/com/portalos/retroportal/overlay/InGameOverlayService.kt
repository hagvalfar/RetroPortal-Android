package com.portalos.retroportal.overlay

import android.animation.ValueAnimator
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.os.BatteryManager
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.animation.DecelerateInterpolator
import android.widget.ImageView
import androidx.core.content.res.ResourcesCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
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
        private val HUD_CORNERS = listOf("TOP LEFT", "TOP RIGHT", "BOTTOM LEFT", "BOTTOM RIGHT")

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
    private var hudCorner = 0
    private var hudParams: WindowManager.LayoutParams? = null
    private var edgePill: View? = null
    private var panelVisible = false
    private var panelPalette: PortalThemePalette? = null
    private var panelStats: List<TextView> = emptyList()
    private var panelClock: TextView? = null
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
        hudCorner = prefs.getInt("overlay_hud_corner", 0).coerceIn(0, 3)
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

    // ------------------------------------------------------------------------------------------
    // Theme helpers for the View-based overlay (same rules as the Compose Control Center)
    // ------------------------------------------------------------------------------------------

    private fun panelTypeface(pal: PortalThemePalette): Typeface =
        if (pal.pixel) {
            runCatching { ResourcesCompat.getFont(this, R.font.pixelify_sans) }.getOrNull() ?: Typeface.MONOSPACE
        } else {
            Typeface.SANS_SERIF
        }

    private fun contrast(a: Int, b: Int): Float {
        val la = Color.luminance(a) + 0.05f
        val lb = Color.luminance(b) + 0.05f
        return max(la, lb) / min(la, lb)
    }

    /** Readable text color on [bg]: theme text/background first, black or white as fallback. */
    private fun onColor(pal: PortalThemePalette, bg: Int): Int {
        val text = pal.text.toArgb()
        val dark = pal.bgTop.toArgb()
        if (contrast(text, bg) >= 4.5f) return text
        if (contrast(dark, bg) >= 4.5f) return dark
        return listOf(text, dark, Color.WHITE, Color.rgb(11, 11, 11)).maxBy { contrast(it, bg) }
    }

    private fun focusRingOn(pal: PortalThemePalette, bg: Int): Int {
        val text = pal.text.toArgb()
        return if (contrast(text, bg) >= 2.2f) text else onColor(pal, bg)
    }

    /**
     * Card background: rounded rectangle, or rectangle with two-step pixel corners for pixel
     * themes. [corners] = top-left, top-right, bottom-right, bottom-left. Optional accent bar on top.
     */
    private class CardDrawable(
        private val fill: Int,
        private val stroke: Int,
        private val strokeW: Float,
        private val radius: Float,
        private val pixelStep: Float,
        private val corners: BooleanArray = booleanArrayOf(true, true, true, true),
        private val topBar: Int? = null,
        private val topBarH: Float = 0f,
    ) : Drawable() {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private var fillPath = Path()
        private var strokePath = Path()

        override fun onBoundsChange(bounds: Rect) {
            val r = RectF(bounds)
            fillPath = shapePath(r)
            val half = strokeW / 2f
            strokePath = shapePath(RectF(r.left + half, r.top + half, r.right - half, r.bottom - half))
        }

        private fun shapePath(r: RectF): Path = if (pixelStep > 0f) steppedPath(r, pixelStep) else Path().apply {
            val rad = FloatArray(8) { i -> if (corners[i / 2]) radius else 0f }
            addRoundRect(r, rad, Path.Direction.CW)
        }

        private fun steppedPath(r: RectF, step: Float): Path = Path().apply {
            val s = step.coerceAtMost(min(r.width(), r.height()) / 4f)
            val l = r.left; val t = r.top; val rr = r.right; val b = r.bottom
            if (corners[0]) { moveTo(l, t + 2 * s); lineTo(l + s, t + 2 * s); lineTo(l + s, t + s); lineTo(l + 2 * s, t + s); lineTo(l + 2 * s, t) } else moveTo(l, t)
            if (corners[1]) { lineTo(rr - 2 * s, t); lineTo(rr - 2 * s, t + s); lineTo(rr - s, t + s); lineTo(rr - s, t + 2 * s); lineTo(rr, t + 2 * s) } else lineTo(rr, t)
            if (corners[2]) { lineTo(rr, b - 2 * s); lineTo(rr - s, b - 2 * s); lineTo(rr - s, b - s); lineTo(rr - 2 * s, b - s); lineTo(rr - 2 * s, b) } else lineTo(rr, b)
            if (corners[3]) { lineTo(l + 2 * s, b); lineTo(l + 2 * s, b - s); lineTo(l + s, b - s); lineTo(l + s, b - 2 * s); lineTo(l, b - 2 * s) } else lineTo(l, b)
            close()
        }

        override fun draw(canvas: Canvas) {
            paint.style = Paint.Style.FILL
            paint.color = fill
            canvas.drawPath(fillPath, paint)
            if (topBar != null && topBarH > 0f) {
                canvas.save()
                canvas.clipPath(fillPath)
                paint.color = topBar
                canvas.drawRect(bounds.left.toFloat(), bounds.top.toFloat(), bounds.right.toFloat(), bounds.top + topBarH, paint)
                canvas.restore()
            }
            if (strokeW > 0f) {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = strokeW
                paint.color = stroke
                canvas.drawPath(strokePath, paint)
            }
        }

        override fun setAlpha(alpha: Int) {}
        override fun setColorFilter(colorFilter: ColorFilter?) {}
        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    /** CRT scanlines like the launcher background, drawn as a view foreground. */
    private class ScanlineDrawable(alpha: Float) : Drawable() {
        private val paint = Paint().apply { color = Color.argb((alpha * 255).toInt().coerceIn(0, 255), 0, 0, 0) }
        override fun draw(canvas: Canvas) {
            var y = bounds.top + 1f
            while (y < bounds.bottom) {
                canvas.drawRect(bounds.left.toFloat(), y, bounds.right.toFloat(), y + 1.5f, paint)
                y += 5f
            }
        }
        override fun setAlpha(alpha: Int) {}
        override fun setColorFilter(colorFilter: ColorFilter?) {}
        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    private fun cardRadius(pal: PortalThemePalette, maxDp: Int): Float =
        dp(pal.radiusDp.toInt().coerceIn(0, maxDp)).toFloat()

    private fun pixelStep(pal: PortalThemePalette, stepDp: Int = 3): Float = if (pal.pixel) dp(stepDp).toFloat() else 0f

    // ------------------------------------------------------------------------------------------
    // Edge handle
    // ------------------------------------------------------------------------------------------

    private val fadeHandle = Runnable { edgePill?.animate()?.alpha(0.3f)?.setDuration(450L)?.start() }

    /** Full opacity for a moment, then fade so the handle doesn't distract while playing. */
    private fun wakeHandle() {
        edgePill?.animate()?.cancel()
        edgePill?.alpha = 1f
        mainHandler.removeCallbacks(fadeHandle)
        mainHandler.postDelayed(fadeHandle, 4000L)
    }

    private fun addEdgeHandle() {
        if (edgeHandleView != null) return
        val pal = activePalette()
        val accent = pal.accents[3].toArgb()

        val pill = View(this).apply {
            background = CardDrawable(
                fill = withAlpha(accent, 0.85f),
                stroke = withAlpha(pal.text.toArgb(), 0.35f),
                strokeW = dp(1).toFloat(),
                radius = if (pal.pixel) 0f else dp(8).toFloat(),
                pixelStep = pixelStep(pal, 2),
                corners = booleanArrayOf(true, false, false, true),
            )
        }
        edgePill = pill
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
                        wakeHandle()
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
                        if (!triggered && abs(downX - ev.rawX) < dp(12)) {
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
        runCatching { wm.addView(wrapper, params); edgeHandleView = wrapper; wakeHandle() }
    }

    // ------------------------------------------------------------------------------------------
    // HUD
    // ------------------------------------------------------------------------------------------

    private fun hudGravity(corner: Int): Int = when (corner) {
        1 -> Gravity.TOP or Gravity.END
        2 -> Gravity.BOTTOM or Gravity.START
        3 -> Gravity.BOTTOM or Gravity.END
        else -> Gravity.TOP or Gravity.START
    }

    private fun showHud() {
        if (hudView != null) {
            updateHudText()
            return
        }
        val pal = activePalette().also { hudPalette = it }
        val tv = TextView(this).apply {
            setTextColor(pal.text.toArgb())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.create(panelTypeface(pal), Typeface.BOLD)
            setPadding(dp(10), dp(5), dp(10), dp(5))
            background = CardDrawable(
                fill = withAlpha(pal.bgTop.toArgb(), 0.88f),
                stroke = withAlpha(pal.accents[3].toArgb(), 0.85f),
                strokeW = dp(1).toFloat(),
                radius = cardRadius(pal, 10),
                pixelStep = pixelStep(pal, 2),
            )
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = hudGravity(hudCorner)
            x = dp(12)
            y = dp(12)
        }
        runCatching {
            wm.addView(tv, params)
            hudView = tv
            hudParams = params
            mainHandler.removeCallbacks(hudTick)
            mainHandler.post(hudTick)
        }
    }

    private fun moveHud(corner: Int) {
        val v = hudView ?: return
        val p = hudParams ?: return
        p.gravity = hudGravity(corner)
        runCatching { wm.updateViewLayout(v, p) }
    }

    private fun hideHud() {
        if (!ScreenCaptureHelper.isRecording) {
            mainHandler.removeCallbacks(hudTick)
        }
        removeViewSafe(hudView)
        hudView = null
        hudParams = null
    }

    private fun tempColor(pal: PortalThemePalette, temp: Float): Int = when {
        temp >= 45f -> pal.accents[0].toArgb()
        temp >= 40f -> pal.accents[1].toArgb()
        else -> pal.text.toArgb()
    }

    /** Color-coded HUD line: hot temperature and high RAM use stand out in the theme's warning colors. */
    private fun updateHudText() {
        val tv = hudView ?: return
        val pal = hudPalette ?: activePalette().also { hudPalette = it }
        val text = pal.text.toArgb()
        val dim = pal.dim.toArgb()
        val hz = Rg477mHardware.readRefreshRateHz(this)
        val ram = Rg477mHardware.readRamUsagePercent(this)
        val temp = Rg477mHardware.readBatteryTempC(this)
        val sb = SpannableStringBuilder()
        fun seg(s: String, color: Int) {
            val start = sb.length
            sb.append(s)
            sb.setSpan(ForegroundColorSpan(color), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        fun sep() = seg("  •  ", dim)
        seg("${hz}Hz", text)
        sep()
        seg("RAM $ram%", if (ram >= 85) pal.accents[0].toArgb() else text)
        sep()
        seg(String.format(Locale.US, "%.1f°C", temp), tempColor(pal, temp))
        if (hasAnbernic) {
            sep()
            seg(Rg477mHardware.cpuLabel(Rg477mHardware.readCpuMode(this)), text)
        }
        if (ScreenCaptureHelper.isRecording) seg("   ● REC", pal.accents[0].toArgb())
        tv.text = sb
    }

    // ------------------------------------------------------------------------------------------
    // Panel
    // ------------------------------------------------------------------------------------------

    /** One tile of the panel grid: icon, small title, bold value; colors follow its group accent. */
    private inner class OvTile(
        val view: LinearLayout,
        private val icon: ImageView,
        private val title: TextView,
        private val value: TextView,
        private val pal: PortalThemePalette,
        private val accent: Int,
    ) {
        fun bind(v: String, active: Boolean, @DrawableRes iconRes: Int? = null, activeColor: Int = accent) {
            val bg = if (active) activeColor else pal.surface.toArgb()
            val fg = if (active) onColor(pal, bg) else pal.text.toArgb()
            value.text = v
            value.setTextColor(fg)
            title.setTextColor(if (active) withAlpha(fg, 0.78f) else pal.dim.toArgb())
            if (iconRes != null) icon.setImageResource(iconRes)
            icon.setColorFilter(if (active) fg else activeColor)
            val r = cardRadius(pal, 14)
            val st = pixelStep(pal)
            val bar = if (active) null else activeColor
            fun card(w: Int, stroke: Int) = CardDrawable(bg, stroke, w.toFloat(), r, st, topBar = bar, topBarH = dp(3).toFloat())
            view.background = StateListDrawable().apply {
                addState(intArrayOf(android.R.attr.state_focused), card(dp(3), focusRingOn(pal, bg)))
                addState(intArrayOf(android.R.attr.state_pressed), card(dp(2), focusRingOn(pal, bg)))
                addState(intArrayOf(), card(dp(1), withAlpha(pal.dim.toArgb(), 0.3f)))
            }
        }
    }

    private fun makeTile(
        pal: PortalThemePalette,
        tf: Typeface,
        accent: Int,
        @DrawableRes iconRes: Int,
        titleText: String,
        onClick: (OvTile) -> Unit,
    ): OvTile {
        val icon = ImageView(this).apply { setImageResource(iconRes) }
        val title = TextView(this).apply {
            text = titleText
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 8.5f)
            typeface = Typeface.create(tf, Typeface.BOLD)
            letterSpacing = 0.08f
            maxLines = 1
            gravity = Gravity.CENTER
        }
        val value = TextView(this).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            typeface = Typeface.create(tf, Typeface.BOLD)
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            gravity = Gravity.CENTER
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            minimumHeight = dp(62)
            setPadding(dp(6), dp(7), dp(6), dp(6))
            isFocusable = true
            isClickable = true
            setOnFocusChangeListener { v, hasFocus ->
                val s = if (hasFocus) 1.05f else 1f
                v.animate().scaleX(s).scaleY(s).setDuration(110L).start()
            }
            addView(icon, LinearLayout.LayoutParams(dp(18), dp(18)).apply { bottomMargin = dp(3) })
            addView(title, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            addView(value, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        }
        val tile = OvTile(box, icon, title, value, pal, accent)
        box.setOnClickListener { onClick(tile) }
        return tile
    }

    private fun groupLabel(pal: PortalThemePalette, tf: Typeface, label: String, accent: Int): View =
        LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, dp(6))
            addView(View(context).apply { setBackgroundColor(accent) }, LinearLayout.LayoutParams(dp(10), dp(3)).apply { rightMargin = dp(6) })
            addView(TextView(context).apply {
                text = label
                setTextColor(pal.sub.toArgb())
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
                typeface = Typeface.create(tf, Typeface.BOLD)
                letterSpacing = 0.13f
            }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { rightMargin = dp(6) })
            addView(View(context).apply { setBackgroundColor(withAlpha(pal.dim.toArgb(), 0.22f)) }, LinearLayout.LayoutParams(0, dp(1), 1f))
        }

    private fun tileGrid(tiles: List<OvTile>, columns: Int = 2): View =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            // The focused tile zooms by 5 %; don't cut its frame off at the row edges.
            clipChildren = false
            tiles.chunked(columns).forEachIndexed { rowIdx, row ->
                val r = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    clipChildren = false
                }
                row.forEachIndexed { i, t ->
                    r.addView(t.view, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        if (i > 0) leftMargin = dp(7)
                    })
                }
                repeat(columns - row.size) {
                    r.addView(View(context), LinearLayout.LayoutParams(0, 1, 1f).apply { leftMargin = dp(7) })
                }
                addView(r, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    if (rowIdx > 0) topMargin = dp(7)
                })
            }
        }

    private fun hintPill(pal: PortalThemePalette, tf: Typeface, key: String, action: String, onClick: (() -> Unit)? = null): View =
        LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(TextView(context).apply {
                text = key
                setTextColor(pal.text.toArgb())
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                typeface = Typeface.create(tf, Typeface.BOLD)
                setPadding(dp(6), dp(1), dp(6), dp(1))
                background = CardDrawable(
                    pal.surfaceSelected.toArgb(), withAlpha(pal.dim.toArgb(), 0.4f), dp(1).toFloat(),
                    dp(4).toFloat(), pixelStep(pal, 1),
                )
            })
            addView(TextView(context).apply {
                text = action
                setTextColor(pal.sub.toArgb())
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                typeface = tf
            }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { leftMargin = dp(5) })
            if (onClick != null) setOnClickListener { onClick() }
            isFocusable = false
        }

    private fun readBatteryPercent(): Int = runCatching {
        getSystemService(BatteryManager::class.java).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
    }.getOrDefault(-1)

    /** Refreshes clock and live values in the panel header once per second while it is open. */
    private val panelTick = object : Runnable {
        override fun run() {
            if (!panelVisible) return
            updatePanelStats()
            mainHandler.postDelayed(this, 1000L)
        }
    }

    private fun updatePanelStats() {
        val pal = panelPalette ?: return
        panelClock?.text = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        val hz = Rg477mHardware.readRefreshRateHz(this)
        val ram = Rg477mHardware.readRamUsagePercent(this)
        val temp = Rg477mHardware.readBatteryTempC(this)
        val bat = readBatteryPercent()
        val warn = pal.accents[0].toArgb()
        val values = listOf(
            "${hz}Hz" to pal.accents[3].toArgb(),
            "$ram%" to if (ram >= 85) warn else pal.accents[2].toArgb(),
            String.format(Locale.US, "%.0f°C", temp) to if (temp >= 45f) warn else pal.accents[1].toArgb(),
            (if (bat >= 0) "$bat%" else "–") to if (bat in 0..20) warn else pal.text.toArgb(),
        )
        panelStats.forEachIndexed { i, tv ->
            val (v, c) = values.getOrNull(i) ?: return@forEachIndexed
            tv.text = v
            tv.setTextColor(c)
        }
    }

    private fun showPanel() {
        hidePanel()
        val pal = activePalette()
        panelPalette = pal
        val tf = panelTypeface(pal)
        val textCol = pal.text.toArgb()
        val dimCol = pal.dim.toArgb()
        val accSystem = pal.accents[2].toArgb()
        val accRetro = pal.accents[3].toArgb()
        val accCapture = pal.accents[0].toArgb()

        // Controller support: B (A with Nintendo layout) or Back closes, A (B) activates the focused tile.
        val swap = getSharedPreferences("retroportal", MODE_PRIVATE).getBoolean("swap_buttons", false)
        val backCode = if (swap) KeyEvent.KEYCODE_BUTTON_A else KeyEvent.KEYCODE_BUTTON_B
        val okCode = if (swap) KeyEvent.KEYCODE_BUTTON_B else KeyEvent.KEYCODE_BUTTON_A
        var firstTile: View? = null

        val scrim = ColorDrawable(Color.BLACK).apply { alpha = 0 }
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
                            if (focused != null && focused !== this) focused.performClick() else firstTile?.requestFocus()
                        }
                        return true
                    }
                }
                return super.dispatchKeyEvent(event)
            }
        }.apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
            background = scrim
            setOnClickListener { hidePanel() }
            // Clickable layouts become focusable by default on Android 8+; keep D-pad focus on the tiles.
            isFocusable = false
        }

        val drawer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = CardDrawable(
                fill = pal.bgTop.toArgb(),
                stroke = accRetro,
                strokeW = dp(if (pal.pixel) 3 else 2).toFloat(),
                radius = cardRadius(pal, 22),
                pixelStep = pixelStep(pal, 4),
                corners = booleanArrayOf(true, false, false, true),
            )
            if (pal.scanlines > 0f) foreground = ScanlineDrawable(pal.scanlines)
            setOnClickListener { }
            isFocusable = false
        }

        // Header: accent pips, title, clock; below it live values (Hz, RAM, temperature, battery).
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(4))
        }
        val pips = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        pal.accents.forEach { c ->
            pips.addView(View(this).apply {
                background = CardDrawable(c.toArgb(), 0, 0f, if (pal.pixel) 0f else dp(2).toFloat(), 0f)
            }, LinearLayout.LayoutParams(dp(7), dp(7)).apply { rightMargin = dp(3) })
        }
        header.addView(pips, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { rightMargin = dp(8) })
        header.addView(TextView(this).apply {
            text = "IN-GAME"
            setTextColor(textCol)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            typeface = Typeface.create(tf, Typeface.BOLD)
            letterSpacing = 0.12f
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        val clock = TextView(this).apply {
            setTextColor(textCol)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = Typeface.create(tf, Typeface.BOLD)
        }
        panelClock = clock
        header.addView(clock)
        drawer.addView(header)

        val statsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(10), dp(2), dp(10), dp(10))
        }
        val stats = mutableListOf<TextView>()
        listOf("DISPLAY", "RAM", "TEMP", "BATTERY").forEach { label ->
            val cell = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
            }
            val v = TextView(this).apply {
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                typeface = Typeface.create(tf, Typeface.BOLD)
                gravity = Gravity.CENTER
            }
            stats += v
            cell.addView(v)
            cell.addView(TextView(this).apply {
                text = label
                setTextColor(dimCol)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 7.5f)
                typeface = Typeface.create(tf, Typeface.BOLD)
                letterSpacing = 0.1f
                gravity = Gravity.CENTER
            })
            statsRow.addView(cell, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        }
        panelStats = stats
        drawer.addView(statsRow)

        // Classic 4-color PortalRetro stripe
        val stripe = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        pal.accents.forEach { c ->
            stripe.addView(View(this).apply { setBackgroundColor(c.toArgb()) }, LinearLayout.LayoutParams(0, dp(3), 1f))
        }
        drawer.addView(stripe, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(3)))

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            // Room around the tiles so the zoomed focus frame is never clipped by the scroll view.
            setPadding(dp(14), dp(4), dp(14), dp(12))
            clipToPadding = false
            clipChildren = false
        }

        // --- SYSTEM ---
        val systemTiles = mutableListOf<OvTile>()
        val hudTile = makeTile(pal, tf, accSystem, R.drawable.ic_ui_hud, "HUD") { t ->
            // OFF → top left → top right → bottom left → bottom right → OFF
            when {
                !hudEnabled -> { hudEnabled = true; hudCorner = 0; showHud(); moveHud(hudCorner) }
                hudCorner < 3 -> { hudCorner++; moveHud(hudCorner) }
                else -> { hudEnabled = false; hideHud() }
            }
            getSharedPreferences("retroportal", MODE_PRIVATE).edit().putInt("overlay_hud_corner", hudCorner).apply()
            t.bind(if (hudEnabled) HUD_CORNERS[hudCorner] else "OFF", hudEnabled)
        }
        hudTile.bind(if (hudEnabled) HUD_CORNERS[hudCorner] else "OFF", hudEnabled)
        systemTiles += hudTile

        if (hasAnbernic) {
            val cpuTile = makeTile(pal, tf, accSystem, R.drawable.ic_ui_power, "POWER") { t ->
                val modes = Rg477mHardware.CPU_MODES
                val cur = Rg477mHardware.readCpuMode(this)
                val next = modes[(modes.indexOfFirst { it.first == cur } + 1) % modes.size]
                if (Rg477mHardware.writeCpuMode(this, next.first)) {
                    t.bind(next.second.uppercase(Locale.ROOT), next.first >= 2)
                    updateHudText()
                } else {
                    toast("Grant 'Modify system settings' in Settings")
                }
            }
            val cpu = Rg477mHardware.readCpuMode(this)
            cpuTile.bind(Rg477mHardware.cpuLabel(cpu).uppercase(Locale.ROOT), cpu >= 2)
            systemTiles += cpuTile

            val fanTile = makeTile(pal, tf, accSystem, R.drawable.ic_ui_fan, "FAN") { t ->
                val modes = Rg477mHardware.FAN_MODES
                val cur = Rg477mHardware.readFanMode(this)
                val next = modes[(modes.indexOfFirst { it.first == cur } + 1) % modes.size]
                if (Rg477mHardware.writeFanMode(this, next.first)) {
                    t.bind(next.second.uppercase(Locale.ROOT), next.first > 0)
                } else {
                    toast("Grant 'Modify system settings' in Settings")
                }
            }
            val fan = Rg477mHardware.readFanMode(this)
            fanTile.bind(Rg477mHardware.fanLabel(fan).uppercase(Locale.ROOT), fan > 0)
            systemTiles += fanTile

            val resTile = makeTile(pal, tf, accSystem, R.drawable.ic_ui_scale, "RESOLUTION") { t ->
                val modes = Rg477mHardware.SCALING_MODES
                val cur = Rg477mHardware.readScalingMode(this)
                val next = modes[(modes.indexOf(cur) + 1) % modes.size]
                if (Rg477mHardware.writeScalingMode(this, next)) {
                    t.bind(next.uppercase(Locale.ROOT), next != modes.first())
                } else {
                    toast("Grant 'Modify system settings' in Settings")
                }
            }
            val res = Rg477mHardware.readScalingMode(this)
            resTile.bind(res.uppercase(Locale.ROOT), res != Rg477mHardware.SCALING_MODES.first())
            systemTiles += resTile
        }

        // RGB control only shown when the device is rooted
        if (Rg477mHardware.isDeviceRooted()) {
            val rgbTile = makeTile(pal, tf, accSystem, R.drawable.ic_ui_rgb, "RGB / LED") {
                hidePanel()
                Rg477mHardware.openAnbernicControlCenter(this)
            }
            rgbTile.bind("OPEN", false)
            systemTiles += rgbTile
        }
        content.addView(groupLabel(pal, tf, "SYSTEM", accSystem))
        content.addView(tileGrid(systemTiles))
        firstTile = hudTile.view

        // --- RETROARCH (UDP network commands) ---
        val saveTile = makeTile(pal, tf, accRetro, R.drawable.ic_ui_save, "SAVE STATE") {
            scope.launch { toast(retroArchMessage(RetroArchUdp.saveState(), "Save State")) }
        }
        saveTile.bind("SAVE", false)
        val loadTile = makeTile(pal, tf, accRetro, R.drawable.ic_ui_load, "LOAD STATE") {
            scope.launch { toast(retroArchMessage(RetroArchUdp.loadState(), "Load State")) }
        }
        loadTile.bind("LOAD", false)
        content.addView(groupLabel(pal, tf, "RETROARCH", accRetro))
        content.addView(tileGrid(listOf(saveTile, loadTile)))

        // --- CAPTURE ---
        val shotTile = makeTile(pal, tf, accCapture, R.drawable.ic_ui_camera, "SCREENSHOT") {
            hidePanel()
            if (!ScreenCaptureHelper.hasPermission()) {
                // No consent yet (or the last session ended): ask right here instead of sending the user to Settings.
                CaptureConsentActivity.request(this, CaptureConsentActivity.PENDING_SHOT)
            } else {
                mainHandler.postDelayed({ doScreenshot() }, 220L)
            }
        }
        shotTile.bind("SHOT", false)
        val recTile = makeTile(pal, tf, accCapture, R.drawable.ic_ui_record, "RECORDING") { t ->
            if (ScreenCaptureHelper.isRecording) {
                val (_, msg) = ScreenCaptureHelper.stopRecording()
                toast(msg)
                t.bind("REC", false, R.drawable.ic_ui_record)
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
        if (ScreenCaptureHelper.isRecording) recTile.bind("STOP", true, R.drawable.ic_ui_stop)
        else recTile.bind("REC", false, R.drawable.ic_ui_record)
        content.addView(groupLabel(pal, tf, "CAPTURE", accCapture))
        content.addView(tileGrid(listOf(shotTile, recTile)))

        val scroll = ScrollView(this).apply {
            addView(content)
            isFillViewport = false
            clipToPadding = false
        }
        drawer.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

        // Footer with controller hints; the Close hint is also a touch target.
        val footer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(8), dp(14), dp(10))
            setBackgroundColor(withAlpha(pal.surface.toArgb(), 0.85f))
        }
        footer.addView(hintPill(pal, tf, if (swap) "B" else "A", "Select"))
        footer.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        footer.addView(hintPill(pal, tf, if (swap) "A" else "B", "Close") { hidePanel() })
        drawer.addView(footer, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))

        val drawerWidth = dp(320)
        root.addView(drawer, LinearLayout.LayoutParams(drawerWidth, LinearLayout.LayoutParams.MATCH_PARENT))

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
            updatePanelStats()
            mainHandler.removeCallbacks(panelTick)
            mainHandler.postDelayed(panelTick, 1000L)
            // Slide in from the right while the scrim fades in.
            drawer.translationX = drawerWidth.toFloat()
            drawer.animate().translationX(0f).setDuration(200L).setInterpolator(DecelerateInterpolator()).start()
            ValueAnimator.ofInt(0, 150).apply {
                duration = 200L
                addUpdateListener { scrim.alpha = it.animatedValue as Int }
                start()
            }
            // Works when opened by hotkey (non-touch mode); after a touch swipe the first D-pad press focuses.
            root.post { firstTile?.requestFocus() }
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
        mainHandler.removeCallbacks(panelTick)
        removeViewSafe(panelView)
        panelView = null
        panelVisible = false
        panelStats = emptyList()
        panelClock = null
        wakeHandle()
    }

    private fun removeViewSafe(v: View?) {
        if (v != null) runCatching { wm.removeView(v) }
    }

    private fun toast(msg: String) {
        mainHandler.post { Toast.makeText(this, msg, Toast.LENGTH_SHORT).show() }
    }
}
