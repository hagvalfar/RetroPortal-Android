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
 *   - switch_resolution_by_mode (Default / Performance / Native)
 */
object Rg477mHardware {
    const val KEY_CPU_MODE = "cpu_mode"
    const val KEY_FAN_MODE = "fan_mode"
    const val KEY_SCALING_MODE = "switch_resolution_by_mode"

    val CPU_MODES = listOf(0 to "Eco", 1 to "Balanced", 2 to "Turbo")
    val FAN_MODES = listOf(0 to "Auto", 1 to "Low", 2 to "High", 3 to "Max")
    val SCALING_MODES = listOf("Default", "Fit 4:3", "Stretch")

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
