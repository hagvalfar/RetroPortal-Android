package com.portalos.retroportal.ui.screens

import android.os.Build
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.portalos.retroportal.R
import com.portalos.retroportal.data.BgmStyle
import com.portalos.retroportal.overlay.DeviceControls
import com.portalos.retroportal.overlay.Rg477mHardware
import com.portalos.retroportal.ui.theme.PortalThemePalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

// ---------------------------------------------------------------------------------------------
// Shared design pieces (Control Center now, more screens later)
// ---------------------------------------------------------------------------------------------

/** Rectangle with two-step "staircase" corners, the pixel-art version of a rounded corner. */
internal class PixelStepShape(private val step: Dp = 3.dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val s = with(density) { step.toPx() }.coerceAtMost(min(size.width, size.height) / 4f)
        val w = size.width
        val h = size.height
        val p = Path().apply {
            moveTo(2 * s, 0f); lineTo(w - 2 * s, 0f)
            lineTo(w - 2 * s, s); lineTo(w - s, s); lineTo(w - s, 2 * s); lineTo(w, 2 * s)
            lineTo(w, h - 2 * s); lineTo(w - s, h - 2 * s); lineTo(w - s, h - s); lineTo(w - 2 * s, h - s)
            lineTo(w - 2 * s, h); lineTo(2 * s, h)
            lineTo(2 * s, h - s); lineTo(s, h - s); lineTo(s, h - 2 * s); lineTo(0f, h - 2 * s)
            lineTo(0f, 2 * s); lineTo(s, 2 * s); lineTo(s, s); lineTo(2 * s, s)
            close()
        }
        return Outline.Generic(p)
    }
}

/** The theme's card shape: stepped pixel corners for pixel themes, rounded otherwise. */
internal fun PortalThemePalette.cardShape(maxRadius: Dp = 24.dp, step: Dp = 3.dp): Shape =
    if (pixel) PixelStepShape(step) else RoundedCornerShape(radiusDp.dp.coerceAtMost(maxRadius))

private fun contrastRatio(a: Color, b: Color): Float {
    val la = a.luminance() + 0.05f
    val lb = b.luminance() + 0.05f
    return max(la, lb) / min(la, lb)
}

/**
 * Readable text color on [bg]. Prefers the theme's own text/background colors and falls back to
 * black or white, so light accents (e.g. grey in "Mega Black") never get white text.
 */
internal fun PortalThemePalette.onColor(bg: Color): Color {
    if (contrastRatio(text, bg) >= 4.5f) return text
    if (contrastRatio(bgTop, bg) >= 4.5f) return bgTop
    return listOf(text, bgTop, Color.White, Color(0xFF0B0B0B)).maxBy { contrastRatio(it, bg) }
}

/** Focus frame color that stays visible on [bg]. */
internal fun PortalThemePalette.focusRingOn(bg: Color): Color =
    if (contrastRatio(text, bg) >= 2.2f) text else onColor(bg)

/** CRT scanlines drawn over the content, matching the launcher background. */
internal fun Modifier.scanlineOverlay(alpha: Float): Modifier =
    if (alpha <= 0f) this else drawWithContent {
        drawContent()
        val line = Color.Black.copy(alpha = alpha)
        var y = 1f
        while (y < size.height) {
            drawRect(line, topLeft = Offset(0f, y), size = Size(size.width, 1.5f))
            y += 5f
        }
    }

// ---------------------------------------------------------------------------------------------
// Control Center
// ---------------------------------------------------------------------------------------------

private class CcTileSpec(
    @DrawableRes val icon: Int,
    val title: String,
    val value: String,
    val active: Boolean,
    val focusRequester: FocusRequester? = null,
    val onClick: () -> Unit,
)

@Composable
internal fun QuickSettingsOverlay(
    palette: PortalThemePalette,
    fontFamily: FontFamily,
    deviceStatus: DeviceStatus,
    clockText: String,
    swapButtons: Boolean,
    hasRoot: Boolean,
    rgbEnabled: Boolean,
    hapticsEnabled: Boolean,
    bgmEnabled: Boolean,
    bgmStyle: BgmStyle,
    bgmTrackTitle: () -> String?,
    overlayEnabled: Boolean,
    onToggleRgb: () -> Unit,
    onToggleHaptics: () -> Unit,
    onToggleBgm: () -> Unit,
    onNextBgmTrack: () -> Unit,
    onOpenWifi: () -> Unit,
    onOpenBluetooth: () -> Unit,
    onOpenAirplane: () -> Unit,
    onOpenSettings: () -> Unit,
    onCycleCpu: () -> Unit,
    onCycleFan: () -> Unit,
    onRescanRoms: () -> Unit,
    onOpenThemeStore: () -> Unit,
    onOpenOverlay: () -> Unit,
    onTakeScreenshot: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val hasAnbernic = remember { Rg477mHardware.hasAnbernicHardware(context) }
    val wifiLabel = remember { DeviceControls.readWifiLabel(context) }
    val wifiOn = remember { DeviceControls.isWifiOn(context) }
    val btOn = remember { DeviceControls.isBluetoothOn(context) }
    var autoBright by remember { mutableStateOf(DeviceControls.isAutoBrightness(context)) }
    var brightness by remember { mutableIntStateOf(DeviceControls.readBrightnessPercent(context)) }
    var volume by remember { mutableIntStateOf(DeviceControls.readVolumePercent(context)) }
    var fanMode by remember { mutableIntStateOf(Rg477mHardware.readFanMode(context)) }
    var cpuMode by remember { mutableIntStateOf(Rg477mHardware.readCpuMode(context)) }
    var trackTitle by remember { mutableStateOf(bgmTrackTitle()) }
    var tempC by remember { mutableFloatStateOf(-1f) }
    var ramPct by remember { mutableIntStateOf(-1) }
    var refreshHz by remember { mutableIntStateOf(-1) }
    val currentTrackTitle by rememberUpdatedState(bgmTrackTitle)

    // Live values while the Control Center is open: hardware volume keys, track changes, sensors.
    LaunchedEffect(Unit) {
        var n = 0
        while (true) {
            val now = DeviceControls.readVolumePercent(context)
            if (now != volume) volume = now
            trackTitle = currentTrackTitle()
            if (n % 5 == 0) {
                withContext(Dispatchers.IO) {
                    val t = Rg477mHardware.readBatteryTempC(context)
                    val r = Rg477mHardware.readRamUsagePercent(context)
                    val hz = Rg477mHardware.readRefreshRateHz(context)
                    withContext(Dispatchers.Main) { tempC = t; ramPct = r; refreshHz = hz }
                }
            }
            n++
            delay(400L)
        }
    }

    val accConnect = palette.accents[3]
    val accDevice = palette.accents[2]
    val accPortal = palette.accents[1]
    val accMusic = palette.accents[0]
    val panelShape = palette.cardShape(maxRadius = 22.dp, step = 4.dp)
    val firstTileFocus = remember { FocusRequester() }

    val connectTiles = listOf(
        CcTileSpec(R.drawable.ic_ui_wifi, "WI-FI", if (wifiOn) wifiLabel else "OFF", wifiOn, firstTileFocus, onOpenWifi),
        CcTileSpec(R.drawable.ic_ui_bluetooth, "BLUETOOTH", if (btOn) "ON" else "OFF", btOn, onClick = onOpenBluetooth),
        CcTileSpec(R.drawable.ic_ui_airplane, "AIRPLANE", "OPEN", false, onClick = onOpenAirplane),
        CcTileSpec(R.drawable.ic_ui_settings, "ANDROID", "SETTINGS", false, onClick = onOpenSettings),
    )
    val deviceTiles = buildList {
        add(CcTileSpec(
            if (volume > 0) R.drawable.ic_ui_volume_on else R.drawable.ic_ui_volume_off,
            "AUDIO", if (volume > 0) "ON" else "MUTED", volume > 0,
        ) {
            DeviceControls.toggleMute(context)
            volume = DeviceControls.readVolumePercent(context)
        })
        add(CcTileSpec(R.drawable.ic_ui_auto_brightness, "AUTO BRT", if (autoBright) "ON" else "OFF", autoBright) {
            DeviceControls.toggleAutoBrightness(context)
            autoBright = DeviceControls.isAutoBrightness(context)
        })
        add(CcTileSpec(R.drawable.ic_ui_haptics, "HAPTICS", if (hapticsEnabled) "ON" else "OFF", hapticsEnabled, onClick = onToggleHaptics))
        if (hasAnbernic) {
            add(CcTileSpec(R.drawable.ic_ui_fan, "FAN", Rg477mHardware.fanLabel(fanMode).uppercase(), fanMode > 0) {
                onCycleFan()
                fanMode = Rg477mHardware.readFanMode(context)
            })
            add(CcTileSpec(R.drawable.ic_ui_power, "POWER", Rg477mHardware.cpuLabel(cpuMode).uppercase(), cpuMode >= 2) {
                onCycleCpu()
                cpuMode = Rg477mHardware.readCpuMode(context)
            })
        }
        if (hasRoot) {
            add(CcTileSpec(R.drawable.ic_ui_rgb, "RGB", if (rgbEnabled) "ON" else "OFF", rgbEnabled, onClick = onToggleRgb))
        }
    }
    val portalTiles = listOf(
        CcTileSpec(R.drawable.ic_ui_rescan, "LIBRARY", "RESCAN", false, onClick = onRescanRoms),
        CcTileSpec(R.drawable.ic_ui_themes, "THEMES", "STORE", false, onClick = onOpenThemeStore),
        CcTileSpec(R.drawable.ic_ui_overlay, "OVERLAY", if (overlayEnabled) "OPEN" else "OFF", overlayEnabled, onClick = onOpenOverlay),
        CcTileSpec(R.drawable.ic_ui_camera, "CAPTURE", "SHOT", false, onClick = onTakeScreenshot),
    )

    // Enter animation: scrim fades in, panel drops in from the top.
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, tween(220, easing = FastOutSlowInEasing)) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind { drawRect(Color.Black.copy(alpha = 0.62f * appear.value)) }
            .focusProperties { canFocus = false }
            .clickable(onClick = onDismiss)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    alpha = appear.value
                    translationY = -(1f - appear.value) * 48.dp.toPx()
                }
                .drawBehind {
                    // Pixel themes get a hard drop shadow like a sprite; others a soft one.
                    if (palette.pixel) {
                        val o = 5.dp.toPx()
                        drawRect(Color.Black.copy(alpha = 0.55f), topLeft = Offset(o, o), size = size)
                    } else {
                        drawRoundRect(
                            Color.Black.copy(alpha = 0.35f),
                            topLeft = Offset(0f, 6.dp.toPx()),
                            size = size,
                            cornerRadius = CornerRadius(palette.radiusDp.dp.toPx()),
                        )
                    }
                }
                .clip(panelShape)
                .background(Brush.verticalGradient(listOf(palette.bgTop, palette.bgBottom)))
                .border(if (palette.pixel) 3.dp else 2.dp, accConnect, panelShape)
                .scanlineOverlay(palette.scanlines)
                .overlayFocusTrap(firstTileFocus)
                .focusProperties { canFocus = false }
                .clickable {}
        ) {
            CcHeader(palette, fontFamily, deviceStatus, clockText)
            // Classic 4-color PortalRetro stripe
            Row(modifier = Modifier.fillMaxWidth().height(3.dp)) {
                palette.accents.forEach { c -> Box(Modifier.weight(1f).fillMaxHeight().background(c)) }
            }

            BoxWithConstraints(modifier = Modifier.fillMaxWidth().weight(1f, fill = false)) {
                val twoColumns = maxWidth >= 600.dp
                val left: @Composable ColumnScope.() -> Unit = {
                    CcGroupLabel(palette, fontFamily, "CONNECT", accConnect)
                    CcTileGrid(palette, fontFamily, connectTiles, accConnect)
                    CcGroupLabel(palette, fontFamily, "DEVICE", accDevice)
                    CcTileGrid(palette, fontFamily, deviceTiles, accDevice)
                    CcGroupLabel(palette, fontFamily, "PORTAL", accPortal)
                    CcTileGrid(palette, fontFamily, portalTiles, accPortal)
                }
                val right: @Composable ColumnScope.() -> Unit = {
                    CcGroupLabel(palette, fontFamily, "DISPLAY & SOUND", accPortal)
                    CcSlider(
                        palette, fontFamily, R.drawable.ic_ui_brightness, "BRIGHTNESS",
                        percent = brightness, minPercent = 5, accent = accPortal,
                    ) { pct ->
                        brightness = pct
                        DeviceControls.writeBrightnessPercent(context, pct)
                    }
                    CcSlider(
                        palette, fontFamily,
                        if (volume > 0) R.drawable.ic_ui_volume_on else R.drawable.ic_ui_volume_off,
                        "VOLUME", percent = volume, minPercent = 0, accent = accConnect,
                        zeroLabel = "MUTE",
                    ) { pct ->
                        volume = pct
                        DeviceControls.writeVolumePercent(context, pct)
                    }
                    CcGroupLabel(palette, fontFamily, "MUSIC", accMusic)
                    CcMusicCard(
                        palette, fontFamily, accMusic,
                        playing = bgmEnabled,
                        styleLabel = bgmStyle.label,
                        trackTitle = trackTitle,
                        onPlayPause = onToggleBgm,
                        onNext = onNextBgmTrack,
                    )
                    CcGroupLabel(palette, fontFamily, "SYSTEM", accDevice)
                    CcInfoCard(palette, fontFamily, accDevice, deviceStatus, tempC, ramPct, refreshHz)
                }
                if (twoColumns) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Column(
                            modifier = Modifier.weight(1.2f).verticalScroll(rememberScrollState()).padding(bottom = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp),
                            content = left,
                        )
                        Column(
                            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp),
                            content = right,
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                            .padding(start = 14.dp, end = 14.dp, bottom = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        left()
                        right()
                    }
                }
            }

            CcFooter(palette, fontFamily, swapButtons, onDismiss)
        }
    }
}

@Composable
private fun CcHeader(
    palette: PortalThemePalette,
    fontFamily: FontFamily,
    deviceStatus: DeviceStatus,
    clockText: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Four accent pips like the launcher stripe
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            palette.accents.forEach { c ->
                Box(
                    Modifier
                        .size(7.dp)
                        .clip(if (palette.pixel) RoundedCornerShape(0.dp) else RoundedCornerShape(2.dp))
                        .background(c)
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                "CONTROL CENTER",
                color = palette.text,
                fontFamily = fontFamily,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp,
                maxLines = 1,
            )
            Text(
                "${Build.MODEL.uppercase(Locale.ROOT)}  •  ${palette.nameEn.uppercase(Locale.ROOT)}",
                color = palette.dim,
                fontFamily = fontFamily,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 1.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        StatusIndicators(palette, deviceStatus, clockText, fontFamily)
    }
}

@Composable
private fun CcFooter(
    palette: PortalThemePalette,
    fontFamily: FontFamily,
    swapButtons: Boolean,
    onDismiss: () -> Unit,
) {
    val okBtn = if (swapButtons) "B" else "A"
    val backBtn = if (swapButtons) "A" else "B"
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.surface.copy(alpha = 0.85f))
            .padding(horizontal = 14.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HintPill(palette, fontFamily, okBtn, "Select")
        HintPill(palette, fontFamily, "◀ ▶", "Adjust")
        Spacer(Modifier.weight(1f))
        HintPill(palette, fontFamily, backBtn, "Close", onClick = onDismiss)
    }
}

@Composable
private fun CcGroupLabel(palette: PortalThemePalette, fontFamily: FontFamily, label: String, accent: Color) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(width = 10.dp, height = 3.dp).background(accent))
        Text(
            label,
            color = palette.sub,
            fontFamily = fontFamily,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.3.sp,
            maxLines = 1,
        )
        Box(Modifier.weight(1f).height(1.dp).background(palette.dim.copy(alpha = 0.22f)))
    }
}

@Composable
private fun CcTileGrid(
    palette: PortalThemePalette,
    fontFamily: FontFamily,
    tiles: List<CcTileSpec>,
    accent: Color,
    columns: Int = 4,
) {
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        tiles.chunked(columns).forEach { row ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                row.forEach { t ->
                    androidx.compose.runtime.key(t.title) {
                        CcTile(
                            palette, fontFamily, t.icon, t.title, t.value, t.active, accent,
                            modifier = Modifier
                                .weight(1f)
                                .let { m -> t.focusRequester?.let { m.focusRequester(it) } ?: m },
                            onClick = t.onClick,
                        )
                    }
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun CcTile(
    palette: PortalThemePalette,
    fontFamily: FontFamily,
    @DrawableRes iconRes: Int,
    title: String,
    value: String,
    active: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.05f else 1f, tween(110), label = "ccTileScale")
    val shape = palette.cardShape(maxRadius = 14.dp)
    val bg = if (active) accent else palette.surface
    val fg = if (active) palette.onColor(accent) else palette.text
    Column(
        modifier = modifier
            .height(60.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(bg)
            .drawBehind {
                // Accent marker on inactive tiles so each group keeps its color.
                if (!active) drawRect(accent.copy(alpha = 0.85f), size = Size(size.width, 3.dp.toPx()))
            }
            .border(
                width = if (focused) 3.dp else 1.dp,
                color = if (focused) palette.focusRingOn(bg) else palette.dim.copy(alpha = 0.22f),
                shape = shape,
            )
            .onFocusChanged { focused = it.isFocused }
            // clickable is the only focus target, so requestFocus() and the A press hit the same node.
            .clickable(onClick = onClick)
            .padding(horizontal = 5.dp, vertical = 5.dp),
        verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            painter = painterResource(iconRes),
            contentDescription = title,
            colorFilter = ColorFilter.tint(if (active) fg else accent),
            modifier = Modifier.size(18.dp),
        )
        Text(
            title,
            color = if (active) fg.copy(alpha = 0.78f) else palette.dim,
            fontFamily = fontFamily,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp,
            maxLines = 1,
            softWrap = false,
        )
        Text(
            value,
            color = fg,
            fontFamily = fontFamily,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Themed slider. D-pad left/right change the value in 10 % steps (at the end of the range the key
 * moves focus on instead); touch drags or taps anywhere on the bar.
 */
@Composable
private fun CcSlider(
    palette: PortalThemePalette,
    fontFamily: FontFamily,
    @DrawableRes iconRes: Int,
    label: String,
    percent: Int,
    minPercent: Int,
    accent: Color,
    zeroLabel: String? = null,
    onChange: (Int) -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = palette.cardShape(maxRadius = 14.dp)
    val current by rememberUpdatedState(percent)
    val change by rememberUpdatedState(onChange)
    val shown by animateFloatAsState(percent / 100f, tween(90), label = "ccSlider")
    fun set(fraction: Float) {
        val p = (fraction * 100f).roundToInt().coerceIn(minPercent, 100)
        if (p != current) change(p)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(shape)
            .background(palette.surface)
            .border(
                width = if (focused) 3.dp else 1.dp,
                color = if (focused) palette.focusRingOn(palette.surface) else palette.dim.copy(alpha = 0.22f),
                shape = shape,
            )
            .onFocusChanged { focused = it.isFocused }
            .onKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyDown) return@onKeyEvent false
                // Snap to whole 10 % steps: 67 → 70 (right) or 60 (left).
                val raw = when (ev.key) {
                    Key.DirectionLeft -> if (current % 10 == 0) current - 10 else current - current % 10
                    Key.DirectionRight -> (current / 10 + 1) * 10
                    else -> return@onKeyEvent false
                }
                val next = raw.coerceIn(minPercent, 100)
                if (next == current) false else { change(next); true }
            }
            .focusable()
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(palette.cardShape(maxRadius = 8.dp, step = 2.dp))
                .background(accent),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(iconRes),
                contentDescription = label,
                colorFilter = ColorFilter.tint(palette.onColor(accent)),
                modifier = Modifier.size(16.dp),
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    label,
                    color = palette.dim,
                    fontFamily = fontFamily,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                )
                Text(
                    if (percent == 0 && zeroLabel != null) zeroLabel else "$percent%",
                    color = palette.text,
                    fontFamily = fontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    textAlign = TextAlign.End,
                    modifier = Modifier.widthIn(min = 34.dp),
                )
            }
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
                    .pointerInput(Unit) {
                        detectTapGestures { o -> set(o.x / size.width) }
                    }
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures { change, _ -> set(change.position.x / size.width) }
                    }
            ) {
                val track = palette.surfaceSelected
                if (palette.pixel) {
                    // Ten chunky segments, like an old-school volume meter.
                    val gap = 2.dp.toPx()
                    val segW = (size.width - gap * 9) / 10f
                    for (i in 0 until 10) {
                        val on = shown * 10f >= i + 0.5f
                        drawRect(
                            if (on) accent else track,
                            topLeft = Offset(i * (segW + gap), 0f),
                            size = Size(segW, size.height),
                        )
                    }
                } else {
                    val h = 6.dp.toPx()
                    val y = (size.height - h) / 2f
                    val r = CornerRadius(h / 2f)
                    drawRoundRect(track, topLeft = Offset(0f, y), size = Size(size.width, h), cornerRadius = r)
                    val w = size.width * shown.coerceIn(0f, 1f)
                    if (w > 0f) drawRoundRect(accent, topLeft = Offset(0f, y), size = Size(w, h), cornerRadius = r)
                    val thumbX = w.coerceIn(size.height / 2f, size.width - size.height / 2f)
                    drawCircle(palette.text, radius = size.height / 2f, center = Offset(thumbX, size.height / 2f))
                    drawCircle(accent, radius = size.height / 2f - 2.dp.toPx(), center = Offset(thumbX, size.height / 2f))
                }
            }
        }
    }
}

@Composable
private fun CcIconButton(
    palette: PortalThemePalette,
    @DrawableRes iconRes: Int,
    description: String,
    bg: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.08f else 1f, tween(110), label = "ccIconBtn")
    val shape = palette.cardShape(maxRadius = 10.dp, step = 2.dp)
    val fg = palette.onColor(bg)
    Box(
        modifier = modifier
            .size(38.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(bg)
            .border(
                width = if (focused) 3.dp else 1.dp,
                color = if (focused) palette.focusRingOn(bg) else palette.dim.copy(alpha = 0.25f),
                shape = shape,
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(iconRes),
            contentDescription = description,
            colorFilter = ColorFilter.tint(fg),
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun CcMusicCard(
    palette: PortalThemePalette,
    fontFamily: FontFamily,
    accent: Color,
    playing: Boolean,
    styleLabel: String,
    trackTitle: String?,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
) {
    val shape = palette.cardShape(maxRadius = 14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.surface)
            .border(1.dp, palette.dim.copy(alpha = 0.22f), shape)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(palette.cardShape(maxRadius = 8.dp, step = 2.dp))
                .background(accent.copy(alpha = 0.18f))
                .border(1.dp, accent.copy(alpha = 0.7f), palette.cardShape(maxRadius = 8.dp, step = 2.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_ui_music),
                contentDescription = null,
                colorFilter = ColorFilter.tint(accent),
                modifier = Modifier.size(18.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                if (playing) (trackTitle ?: styleLabel) else "Music paused",
                color = palette.text,
                fontFamily = fontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                styleLabel.uppercase(Locale.ROOT),
                color = palette.dim,
                fontFamily = fontFamily,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        CcIconButton(
            palette,
            if (playing) R.drawable.ic_ui_pause else R.drawable.ic_ui_play,
            if (playing) "Pause music" else "Play music",
            bg = accent,
            onClick = onPlayPause,
        )
        if (playing) {
            CcIconButton(palette, R.drawable.ic_ui_next, "Next track", bg = palette.surfaceSelected, onClick = onNext)
        }
    }
}

@Composable
private fun CcInfoCard(
    palette: PortalThemePalette,
    fontFamily: FontFamily,
    accent: Color,
    status: DeviceStatus,
    tempC: Float,
    ramPct: Int,
    refreshHz: Int,
) {
    val shape = palette.cardShape(maxRadius = 14.dp)
    val warn = palette.accents[0]
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(shape)
            .background(palette.surface)
            .border(1.dp, palette.dim.copy(alpha = 0.22f), shape)
            .padding(horizontal = 6.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CcStat(
            palette, fontFamily, "BATTERY",
            "${status.batteryPercent}%" + if (status.charging) " ⚡" else "",
            if (status.batteryPercent <= 20) warn else accent,
        )
        CcStat(
            palette, fontFamily, "TEMP",
            if (tempC > 0f) String.format(Locale.US, "%.0f°C", tempC) else "–",
            if (tempC >= 45f) warn else accent,
        )
        CcStat(palette, fontFamily, "RAM", if (ramPct >= 0) "$ramPct%" else "–", if (ramPct >= 85) warn else accent)
        CcStat(palette, fontFamily, "DISPLAY", if (refreshHz > 0) "${refreshHz}Hz" else "–", accent)
    }
}

@Composable
private fun CcStat(palette: PortalThemePalette, fontFamily: FontFamily, label: String, value: String, valueColor: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            value,
            color = valueColor,
            fontFamily = fontFamily,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
        Text(
            label,
            color = palette.dim,
            fontFamily = fontFamily,
            fontSize = 7.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            maxLines = 1,
        )
    }
}
