package com.metrodialer.app.telecom

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent

/**
 * Optional, privacy-first user-consented Accessibility helper for concurrent voice call audio
 * capture on Android 10+ devices (especially China domestic ROMs: HyperOS, OriginOS, ColorOS,
 * MagicOS).
 *
 * - Reads ZERO screen content (canRetrieveWindowContent=false) and logs nothing.
 * - When explicitly enabled by the user in System Accessibility Settings, Android's audio
 *   concurrency policy allows VOICE_RECOGNITION recording without silencing during active calls.
 */
class MetroRecordingAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        isConnected = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Intentionally no-op: never inspects window content or user input.
    }

    override fun onInterrupt() {
        // No-op.
    }

    override fun onUnbind(intent: Intent?): Boolean {
        isConnected = false
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        isConnected = false
        super.onDestroy()
    }

    companion object {
        @Volatile
        var isConnected: Boolean = false
            private set

        fun isEnabled(context: Context): Boolean {
            if (isConnected) return true
            return try {
                val enabledServices = Settings.Secure.getString(
                    context.contentResolver,
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
                ) ?: return false
                val target = ComponentName(context, MetroRecordingAccessibilityService::class.java)
                val full = target.flattenToString()
                val short = target.flattenToShortString()
                enabledServices.split(':').any { entry ->
                    entry.equals(full, ignoreCase = true) || entry.equals(short, ignoreCase = true)
                }
            } catch (_: Throwable) {
                false
            }
        }

        fun createSettingsIntent(): Intent =
            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
    }
}
