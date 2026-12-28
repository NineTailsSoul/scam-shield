package com.scamshield.app.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import com.scamshield.app.service.audio.AudioTestState

class CallAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        AudioTestState.setAccessibilityEnabled(true)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // No UI scraping needed; service keeps foreground-service mic start allowed during calls.
    }

    override fun onInterrupt() {
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        AudioTestState.setAccessibilityEnabled(false)
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        AudioTestState.setAccessibilityEnabled(false)
        super.onDestroy()
    }

    companion object {
        fun isEnabled(ctx: Context): Boolean {
            val expected = ComponentName(ctx, CallAccessibilityService::class.java).flattenToString()
            val enabledServices = Settings.Secure.getString(
                ctx.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            return enabledServices.split(':').any { it.equals(expected, ignoreCase = true) }
        }

        /**
         * True only when Android has genuinely bound and connected this service
         * (some OEMs like MIUI leave it toggled ON in settings without binding).
         */
        fun isRunning(ctx: Context): Boolean {
            if (AudioTestState.accessibilityEnabled.value) return true
            return try {
                val am = ctx.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
                    ?: return false
                am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
                    .any {
                        val si = it.resolveInfo?.serviceInfo
                        si?.packageName == ctx.packageName &&
                            si.name == CallAccessibilityService::class.java.name
                    }
            } catch (_: Exception) {
                false
            }
        }
    }
}
