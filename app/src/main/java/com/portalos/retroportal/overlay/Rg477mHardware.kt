package com.portalos.retroportal.overlay

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.provider.Settings
import android.view.WindowManager

/**
 * Hardware helper tailored to the Anbernic RG477M (Android 14, Dimensity 8300 / mt6897).
 * Uses the device's verified Settings.System keys (no root required — only WRITE_SETTINGS):
 *   - cpu_mode (0 = Normal/Eco, 1 = High/Balanced, 2 = Max/Turbo)
 *   - fan_mode (0 = Off/Auto, 1 = Low, 2 = High, 3 = Max)
 *   - switch_resolution_by_mode (Default / Performance — the only values found in the device's
 *     mediatek-framework.jar; it switches render resolution by power mode, it is not aspect scaling)
 */
object Rg477mHardware {
    const val KEY_CPU_MODE = "cpu_mode"
    const val KEY_FAN_MODE = "fan_mode"
    const val KEY_SCALING_MODE = "switch_resolution_by_mode"
    const val KEY_LED_ENABLE = "led_enable"
    const val KEY_LED_EFFECT = "led_effect"
    const val KEY_LIGHT_SWITCH = "KEY_LIGHT_SWITCH"
    const val KEY_LIGHT_LEVEL = "KEY_LIGHT_RELEASE_LEVEL"
    const val KEY_LIGHT_MODE = "KEY_LIGHT_RELEASE_MODE"

    val CPU_MODES = listOf(0 to "Eco", 1 to "Balanced", 2 to "Turbo")
    val FAN_MODES = listOf(0 to "Auto", 1 to "Low", 2 to "High", 3 to "Max")
    /**
     * Values for [KEY_SCALING_MODE]. Earlier builds wrote "Fit 4:3"/"Stretch", which the firmware
     * doesn't know; such a value is not in this list, so cycling resets it to "Default".
     */
    val SCALING_MODES = listOf("Default", "Performance")
    val RGB_EFFECTS = listOf(
        0 to "Off / Static",
        1 to "Breathing",
        2 to "Rainbow",
        3 to "Chasing / Pulse",
        4 to "Gradient",
        5 to "Marquee",
    )
    val RGB_BRIGHTNESS_LEVELS = listOf(10, 25, 50, 75, 100)

    fun canWriteSettings(context: Context): Boolean = Settings.System.canWrite(context)

    fun readCpuMode(context: Context): Int =
        runCatching { Settings.System.getInt(context.contentResolver, KEY_CPU_MODE, 1) }.getOrDefault(1)

    fun writeCpuMode(context: Context, mode: Int): Boolean {
        if (!canWriteSettings(context)) return false
        return runCatching {
            Settings.System.putInt(context.contentResolver, KEY_CPU_MODE, mode)
        }.getOrDefault(false)
    }

    fun readFanMode(context: Context): Int =
        runCatching { Settings.System.getInt(context.contentResolver, KEY_FAN_MODE, 1) }.getOrDefault(1)

    fun writeFanMode(context: Context, mode: Int): Boolean {
        if (!canWriteSettings(context)) return false
        return runCatching {
            Settings.System.putInt(context.contentResolver, KEY_FAN_MODE, mode)
        }.getOrDefault(false)
    }

    fun readScalingMode(context: Context): String =
        runCatching { Settings.System.getString(context.contentResolver, KEY_SCALING_MODE) }
            .getOrNull()?.takeIf { it.isNotBlank() } ?: "Default"

    fun writeScalingMode(context: Context, mode: String): Boolean {
        if (!canWriteSettings(context)) return false
        return runCatching {
            Settings.System.putString(context.contentResolver, KEY_SCALING_MODE, mode)
        }.getOrDefault(false)
    }

    fun cpuLabel(mode: Int): String = CPU_MODES.firstOrNull { it.first == mode }?.second ?: "Balanced"
    fun fanLabel(mode: Int): String = FAN_MODES.firstOrNull { it.first == mode }?.second ?: "Auto"
    fun rgbEffectLabel(effect: Int): String = RGB_EFFECTS.firstOrNull { it.first == effect }?.second ?: "Mode $effect"

    fun readRgbEnabled(context: Context): Boolean =
        runCatching { Settings.System.getInt(context.contentResolver, KEY_LED_ENABLE, 1) != 0 }.getOrDefault(true)

    fun writeRgbEnabled(context: Context, enabled: Boolean): Boolean {
        if (!canWriteSettings(context)) return false
        val v = if (enabled) 1 else 0
        return runCatching {
            val a = Settings.System.putInt(context.contentResolver, KEY_LED_ENABLE, v)
            val b = Settings.System.putInt(context.contentResolver, KEY_LIGHT_SWITCH, v)
            a || b
        }.getOrDefault(false)
    }

    fun readRgbEffect(context: Context): Int =
        runCatching { Settings.System.getInt(context.contentResolver, KEY_LED_EFFECT, 3) }.getOrDefault(3)

    fun writeRgbEffect(context: Context, effect: Int): Boolean {
        if (!canWriteSettings(context)) return false
        return runCatching {
            val a = Settings.System.putInt(context.contentResolver, KEY_LED_EFFECT, effect)
            val b = Settings.System.putInt(context.contentResolver, KEY_LIGHT_MODE, effect)
            a || b
        }.getOrDefault(false)
    }

    fun readRgbBrightness(context: Context): Int =
        runCatching { Settings.System.getInt(context.contentResolver, KEY_LIGHT_LEVEL, 50) }.getOrDefault(50)

    fun writeRgbBrightness(context: Context, level: Int): Boolean {
        if (!canWriteSettings(context)) return false
        return runCatching {
            Settings.System.putInt(context.contentResolver, KEY_LIGHT_LEVEL, level.coerceIn(0, 100))
        }.getOrDefault(false)
    }

    fun readKeyLightSwitch(context: Context): Boolean =
        runCatching { Settings.System.getInt(context.contentResolver, KEY_LIGHT_SWITCH, 1) != 0 }.getOrDefault(true)

    fun writeKeyLightSwitch(context: Context, enabled: Boolean): Boolean {
        if (!canWriteSettings(context)) return false
        return runCatching {
            Settings.System.putInt(context.contentResolver, KEY_LIGHT_SWITCH, if (enabled) 1 else 0)
        }.getOrDefault(false)
    }

    /**
     * Checks if root (su) is available on this device.
     * Direct hardware RGB LED control is only exposed when rooted.
     * The result is cached: the check spawns a process, and the overlay asks on every panel open.
     */
    @Volatile
    private var rootedCache: Boolean? = null

    fun isDeviceRooted(): Boolean = rootedCache ?: detectRoot().also { rootedCache = it }

    private fun detectRoot(): Boolean {
        val paths = listOf(
            "/system/bin/su",
            "/system/xbin/su",
            "/sbin/su",
            "/system/app/Superuser.apk",
            "/data/local/bin/su",
            "/data/local/xbin/su",
        )
        if (paths.any { java.io.File(it).exists() }) return true
        return runCatching {
            val proc = Runtime.getRuntime().exec(arrayOf("which", "su"))
            val out = proc.inputStream.bufferedReader().readText().trim()
            proc.waitFor() == 0 && out.isNotEmpty()
        }.getOrDefault(false)
    }

    fun deviceDisplayName(): String {
        val mfg = Build.MANUFACTURER.orEmpty().trim()
        val model = Build.MODEL.orEmpty().trim()
        if (model.isEmpty()) return mfg.ifEmpty { "Android Device" }
        if (mfg.isEmpty() || model.startsWith(mfg, ignoreCase = true)) return model
        return "${mfg.replaceFirstChar { it.uppercase() }} $model"
    }

    @Volatile
    private var cachedHasAnbernic: Boolean? = null

    fun hasAnbernicHardware(context: Context): Boolean {
        cachedHasAnbernic?.let { return it }
        val result = if (Build.MANUFACTURER.equals("anbernic", ignoreCase = true) ||
            Build.BRAND.equals("anbernic", ignoreCase = true)
        ) {
            true
        } else {
            runCatching {
                Settings.System.getString(context.contentResolver, KEY_CPU_MODE) != null ||
                    Settings.System.getString(context.contentResolver, KEY_FAN_MODE) != null
            }.getOrDefault(false)
        }
        cachedHasAnbernic = result
        return result
    }

    /**
     * Opens Anbernic's built-in Control Center overlay (signed system app on RG477M)
     * which directly drives the privileged joystick RGB LED / fan HAL.
     */
    fun openAnbernicControlCenter(context: Context): Boolean = runCatching {
        context.sendBroadcast(Intent("com.anbernic.control.ACTION_TOGGLE_CONTROL_CENTER"))
        true
    }.getOrDefault(false)

    @Suppress("DEPRECATION")
    fun readRefreshRateHz(context: Context): Int = runCatching {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            wm.defaultDisplay
        } else {
            wm.defaultDisplay
        }
        display.refreshRate.toInt()
    }.getOrDefault(60)

    fun readBatteryTempC(context: Context): Float = runCatching {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val tenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        tenths / 10f
    }.getOrDefault(0f)

    fun readRamUsagePercent(context: Context): Int = runCatching {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        if (mi.totalMem <= 0L) 0
        else (((mi.totalMem - mi.availMem) * 100L) / mi.totalMem).toInt().coerceIn(0, 100)
    }.getOrDefault(0)
}
