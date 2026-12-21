package com.portalos.retroportal.overlay

import android.accessibilityservice.AccessibilityService
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent

/**
 * Listens globally for the user's chosen in-game hotkey combo and toggles InGameOverlayService.
 * Supported presets (stored in SharedPreferences "overlay_hotkey"):
 *   - "l3_r3" (Recommended default: zero conflict with emulators)
 *   - "f10" (Anbernic RG477M Function key)
 *   - "select_start" (SELECT + START)
 */
class OverlayHotkeyService : AccessibilityService() {
    private val pressedKeys = mutableSetOf<Int>()
    private var lastTriggerMs = 0L

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    override fun onKeyEvent(event: KeyEvent?): Boolean {
        if (event == null) return false
        when (event.action) {
            KeyEvent.ACTION_DOWN -> pressedKeys.add(event.keyCode)
            KeyEvent.ACTION_UP -> {
                pressedKeys.remove(event.keyCode)
                return false
            }
            else -> return false
        }

        val prefs = getSharedPreferences("retroportal", MODE_PRIVATE)
        if (!prefs.getBoolean("overlay_enabled", false)) return false
        val mode = prefs.getString("overlay_hotkey", "l3_r3") ?: "l3_r3"

        val matched = when (mode) {
            "f10" -> event.keyCode == KeyEvent.KEYCODE_F10
            "select_start" -> pressedKeys.contains(KeyEvent.KEYCODE_BUTTON_SELECT) &&
                pressedKeys.contains(KeyEvent.KEYCODE_BUTTON_START)
            else -> pressedKeys.contains(KeyEvent.KEYCODE_BUTTON_THUMBL) &&
                pressedKeys.contains(KeyEvent.KEYCODE_BUTTON_THUMBR)
        }

        if (matched) {
            val now = System.currentTimeMillis()
            if (now - lastTriggerMs > 450L) {
                lastTriggerMs = now
                InGameOverlayService.togglePanel(this)
                return mode == "f10"
            }
        }
        return false
    }
}
