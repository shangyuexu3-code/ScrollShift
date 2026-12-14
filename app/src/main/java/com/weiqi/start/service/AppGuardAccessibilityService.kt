package com.weiqi.start.service

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import com.weiqi.start.core.FocusStateManager
import com.weiqi.start.core.InterceptionAction
import com.weiqi.start.data.WeiQiPrefs
import com.weiqi.start.ui.GuardOverlayController
import java.lang.ref.WeakReference

class AppGuardAccessibilityService : AccessibilityService() {

    private lateinit var prefs: WeiQiPrefs
    private var lastTriggerPackage: String? = null
    private var lastTriggerTimeMs: Long = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        prefs = WeiQiPrefs(this)
        instanceRef = WeakReference(this)
        isRunning = true
        GuardForegroundService.sync(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString()?.takeIf { it.isNotBlank() } ?: return

        // Ignore transient system UI & keyboards so we don't accidentally break state tracking
        if (isIgnoredSystemPackage(pkg)) return

        val action = FocusStateManager.engine.evaluateForegroundApp(
            packageName = pkg,
            guardEnabled = prefs.guardEnabled,
            blockedPackages = prefs.blockedPackages,
            selfPackage = packageName
        )

        if (action == InterceptionAction.NONE) {
            if (pkg !in prefs.blockedPackages) {
                lastTriggerPackage = null
            }
            return
        }

        val now = System.currentTimeMillis()
        if (GuardOverlayController.isShowing()) return
        if (pkg == lastTriggerPackage && now - lastTriggerTimeMs < 1500L) return

        lastTriggerPackage = pkg
        lastTriggerTimeMs = now

        when (action) {
            InterceptionAction.SHOW_BRAKE_GATE -> {
                GuardOverlayController.showBrakeGate(this, pkg, isPreview = false)
            }
            InterceptionAction.SHOW_STUDY_REMINDER -> {
                GuardOverlayController.showStudyReminder(this, pkg)
            }
            InterceptionAction.NONE -> Unit
        }
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        isRunning = false
        instanceRef = null
        super.onDestroy()
    }

    private fun isIgnoredSystemPackage(pkg: String): Boolean {
        return pkg == "com.android.systemui" ||
            pkg.contains("inputmethod", ignoreCase = true) ||
            pkg.contains("keyboard", ignoreCase = true) ||
            pkg == "android"
    }

    companion object {
        @Volatile
        var isRunning: Boolean = false
            private set

        private var instanceRef: WeakReference<AppGuardAccessibilityService>? = null

        fun requestGoHome(): Boolean {
            val service = instanceRef?.get() ?: return false
            return service.performGlobalAction(GLOBAL_ACTION_HOME)
        }
    }
}
