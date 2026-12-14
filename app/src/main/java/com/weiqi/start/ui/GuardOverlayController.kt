package com.weiqi.start.ui

import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.os.CountDownTimer
import android.os.Handler
import android.os.Looper
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.TextView
import android.widget.Toast
import com.google.android.material.button.MaterialButton
import com.weiqi.start.R
import com.weiqi.start.core.AppLauncherHelper
import com.weiqi.start.core.FocusStateManager
import com.weiqi.start.data.WeiQiPrefs
import com.weiqi.start.service.AppGuardAccessibilityService
import com.weiqi.start.service.GuardForegroundService

enum class OverlayScenario {
    BRAKE_GATE,
    BUFFER_EXPIRED,
    STUDY_REMINDER,
    STUDY_COMPLETED
}

object GuardOverlayController {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var windowManager: WindowManager? = null
    private var currentView: View? = null
    private var currentScenario: OverlayScenario? = null
    private var activeTimer: CountDownTimer? = null
    private var holdTimer: CountDownTimer? = null
    private var breathAnimator: ObjectAnimator? = null

    fun isShowing(): Boolean = currentView != null

    fun showBrakeGate(context: Context, targetPackage: String, isPreview: Boolean = false) {
        mainHandler.post {
            showInternal(context.applicationContext, OverlayScenario.BRAKE_GATE, targetPackage, isPreview)
        }
    }

    fun showBufferExpired(context: Context, targetPackage: String?) {
        mainHandler.post {
            AppLauncherHelper.vibrateGentle(context, strong = true)
            showInternal(context.applicationContext, OverlayScenario.BUFFER_EXPIRED, targetPackage, false)
        }
    }

    fun showStudyReminder(context: Context, targetPackage: String) {
        mainHandler.post {
            AppLauncherHelper.vibrateGentle(context, strong = false)
            showInternal(context.applicationContext, OverlayScenario.STUDY_REMINDER, targetPackage, false)
        }
    }

    fun showStudyCompleted(context: Context) {
        mainHandler.post {
            AppLauncherHelper.vibrateGentle(context, strong = true)
            showInternal(context.applicationContext, OverlayScenario.STUDY_COMPLETED, null, false)
        }
    }

    fun dismiss() {
        mainHandler.post {
            dismissInternal()
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun showInternal(
        appContext: Context,
        scenario: OverlayScenario,
        targetPackage: String?,
        isPreview: Boolean
    ) {
        if (!AppLauncherHelper.canDrawOverlays(appContext)) {
            if (isPreview) {
                Toast.makeText(
                    appContext,
                    appContext.getString(R.string.overlay_enable_overlay_preview_toast),
                    Toast.LENGTH_SHORT
                ).show()
            }
            return
        }

        if (currentView != null && currentScenario == scenario && !isPreview) {
            return
        }
        dismissInternal()

        val prefs = WeiQiPrefs(appContext)
        val themedContext = ContextThemeWrapper(appContext, R.style.Theme_WeiQi)
        val view = LayoutInflater.from(themedContext).inflate(R.layout.overlay_guard_gate, null)

        val tvBadge = view.findViewById<TextView>(R.id.tvBadge)
        val breathRing = view.findViewById<View>(R.id.breathRing)
        val tvCenterTimer = view.findViewById<TextView>(R.id.tvCenterTimer)
        val tvHeadline = view.findViewById<TextView>(R.id.tvHeadline)
        val tvSubtitle = view.findViewById<TextView>(R.id.tvSubtitle)
        val promptPreviewCard = view.findViewById<View>(R.id.promptPreviewCard)
        val tvPromptPreview = view.findViewById<TextView>(R.id.tvPromptPreview)
        val btnPrimary = view.findViewById<MaterialButton>(R.id.btnPrimaryAction)
        val btnSecondary = view.findViewById<MaterialButton>(R.id.btnSecondaryAction)
        val tvHoldHint = view.findViewById<TextView>(R.id.tvHoldHint)
        val btnGhost = view.findViewById<MaterialButton>(R.id.btnGhostAction)

        val appLabel = targetPackage?.let { AppLauncherHelper.getAppLabel(appContext, it) }
            ?: appContext.getString(R.string.fallback_distracting_app)
        val aiLabel = prefs.aiAppPackage?.let { AppLauncherHelper.getAppLabel(appContext, it) }
            ?: appContext.getString(R.string.fallback_ai_app)
        val studyMinutes = prefs.microStudyMinutes
        val bufferMinutes = prefs.bufferMinutes
        val pauseSeconds = prefs.pauseSeconds

        tvPromptPreview.text = prefs.getRenderedPrompt()

        breathAnimator = ObjectAnimator.ofPropertyValuesHolder(
            breathRing,
            PropertyValuesHolder.ofFloat(View.SCALE_X, 0.92f, 1.12f),
            PropertyValuesHolder.ofFloat(View.SCALE_Y, 0.92f, 1.12f),
            PropertyValuesHolder.ofFloat(View.ALPHA, 0.65f, 1.0f)
        ).apply {
            duration = 2200L
            repeatCount = ObjectAnimator.INFINITE
            repeatMode = ObjectAnimator.REVERSE
            interpolator = AccelerateDecelerateInterpolator()
            start()
        }

        view.isFocusableInTouchMode = true
        view.setOnKeyListener { _, keyCode, event ->
            if (keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
                if (isPreview || scenario == OverlayScenario.STUDY_COMPLETED) {
                    dismissInternal()
                } else {
                    goHomeAndDismiss(appContext)
                }
                true
            } else {
                false
            }
        }

        when (scenario) {
            OverlayScenario.BRAKE_GATE -> {
                if (!isPreview) prefs.recordBlockedEvent()
                tvBadge.text = appContext.getString(
                    if (isPreview) R.string.overlay_badge_preview else R.string.overlay_badge_brake
                )
                tvBadge.setBackgroundResource(R.drawable.bg_pill_teal)
                tvHeadline.text = appContext.getString(R.string.overlay_headline_brake, appLabel)
                tvSubtitle.text = appContext.getString(R.string.overlay_subtitle_brake, studyMinutes, aiLabel)
                promptPreviewCard.visibility = View.VISIBLE

                btnPrimary.text = appContext.getString(R.string.overlay_primary_brake, studyMinutes, aiLabel)
                btnPrimary.setOnClickListener {
                    dismissInternal()
                    if (!isPreview) {
                        FocusStateManager.engine.startMicroStudy(studyMinutes)
                        GuardForegroundService.sync(appContext)
                        AppLauncherHelper.copyPromptAndLaunchAi(appContext, prefs)
                    } else {
                        Toast.makeText(
                            appContext,
                            appContext.getString(R.string.overlay_preview_study_toast, studyMinutes),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }

                if (bufferMinutes == 0) {
                    tvCenterTimer.text = appContext.getString(R.string.overlay_timer_strict)
                    btnSecondary.isEnabled = false
                    btnSecondary.text = appContext.getString(R.string.overlay_secondary_strict)
                } else {
                    btnSecondary.isEnabled = false
                    btnSecondary.alpha = 0.6f
                    tvCenterTimer.text = "${pauseSeconds}s"
                    btnSecondary.text = appContext.getString(
                        R.string.overlay_secondary_cooling,
                        pauseSeconds,
                        bufferMinutes
                    )

                    activeTimer = object : CountDownTimer(pauseSeconds * 1000L, 250L) {
                        override fun onTick(millisUntilFinished: Long) {
                            val sec = ((millisUntilFinished + 999L) / 1000L).coerceAtLeast(1L).toInt()
                            tvCenterTimer.text = "${sec}s"
                            btnSecondary.text = appContext.getString(
                                R.string.overlay_secondary_cooling,
                                sec,
                                bufferMinutes
                            )
                        }

                        override fun onFinish() {
                            tvCenterTimer.text = appContext.getString(R.string.overlay_timer_ready)
                            btnSecondary.isEnabled = true
                            btnSecondary.alpha = 1.0f
                            btnSecondary.text = appContext.getString(R.string.overlay_secondary_allow, bufferMinutes)
                        }
                    }.start()

                    btnSecondary.setOnClickListener {
                        dismissInternal()
                        if (!isPreview) {
                            FocusStateManager.engine.startPlayBuffer(bufferMinutes, targetPackage, isExtension = false)
                            GuardForegroundService.sync(appContext)
                            Toast.makeText(
                                appContext,
                                appContext.getString(R.string.overlay_buffer_started_toast, bufferMinutes),
                                Toast.LENGTH_SHORT
                            ).show()
                        } else {
                            Toast.makeText(
                                appContext,
                                appContext.getString(R.string.overlay_preview_buffer_toast, bufferMinutes),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }

                btnGhost.text = appContext.getString(
                    if (isPreview) R.string.overlay_ghost_close_preview else R.string.overlay_ghost_go_home
                )
                btnGhost.setOnClickListener {
                    if (isPreview) dismissInternal() else goHomeAndDismiss(appContext)
                }
            }

            OverlayScenario.BUFFER_EXPIRED -> {
                tvBadge.text = appContext.getString(R.string.overlay_badge_expired)
                tvBadge.setBackgroundResource(R.drawable.bg_pill_amber)
                tvCenterTimer.text = "00:00"
                tvHeadline.text = appContext.getString(R.string.overlay_headline_expired)
                tvSubtitle.text = appContext.getString(R.string.overlay_subtitle_expired, studyMinutes, aiLabel)
                promptPreviewCard.visibility = View.VISIBLE

                btnPrimary.text = appContext.getString(R.string.overlay_primary_expired, studyMinutes, aiLabel)
                btnPrimary.setOnClickListener {
                    dismissInternal()
                    FocusStateManager.engine.startMicroStudy(studyMinutes)
                    GuardForegroundService.sync(appContext)
                    AppLauncherHelper.copyPromptAndLaunchAi(appContext, prefs)
                }

                btnSecondary.isEnabled = true
                btnSecondary.text = appContext.getString(R.string.overlay_secondary_hold)
                tvHoldHint.visibility = View.VISIBLE
                tvHoldHint.text = appContext.getString(R.string.overlay_hold_hint)

                btnSecondary.setOnTouchListener { _, event ->
                    when (event.action) {
                        MotionEvent.ACTION_DOWN -> {
                            holdTimer?.cancel()
                            holdTimer = object : CountDownTimer(3000L, 100L) {
                                override fun onTick(millisUntilFinished: Long) {
                                    val sec = ((millisUntilFinished + 999L) / 1000L).coerceAtLeast(1L).toInt()
                                    btnSecondary.text = appContext.getString(R.string.overlay_secondary_holding, sec)
                                }

                                override fun onFinish() {
                                    prefs.recordExtensionEvent()
                                    dismissInternal()
                                    FocusStateManager.engine.startPlayBuffer(3, targetPackage, isExtension = true)
                                    GuardForegroundService.sync(appContext)
                                    Toast.makeText(
                                        appContext,
                                        appContext.getString(R.string.overlay_extended_toast),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }.start()
                            true
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            holdTimer?.cancel()
                            holdTimer = null
                            btnSecondary.text = appContext.getString(R.string.overlay_secondary_hold)
                            true
                        }
                        else -> false
                    }
                }

                btnGhost.text = appContext.getString(R.string.overlay_ghost_put_down)
                btnGhost.setOnClickListener {
                    FocusStateManager.engine.resetToIdle()
                    GuardForegroundService.sync(appContext)
                    goHomeAndDismiss(appContext)
                }
            }

            OverlayScenario.STUDY_REMINDER -> {
                val remaining = FocusStateManager.engine.current().remainingMillis(System.currentTimeMillis())
                tvBadge.text = appContext.getString(R.string.overlay_badge_studying)
                tvBadge.setBackgroundResource(R.drawable.bg_pill_teal)
                tvCenterTimer.text = FocusStateManager.formatMillis(remaining)
                tvHeadline.text = appContext.getString(R.string.overlay_headline_studying)
                tvSubtitle.text = appContext.getString(
                    R.string.overlay_subtitle_studying,
                    appLabel,
                    aiLabel,
                    studyMinutes
                )
                promptPreviewCard.visibility = View.GONE

                activeTimer = object : CountDownTimer(remaining.coerceAtLeast(1000L), 500L) {
                    override fun onTick(millisUntilFinished: Long) {
                        tvCenterTimer.text = FocusStateManager.formatMillis(millisUntilFinished)
                    }

                    override fun onFinish() {
                        tvCenterTimer.text = "00:00"
                    }
                }.start()

                btnPrimary.text = appContext.getString(R.string.overlay_primary_studying, aiLabel)
                btnPrimary.setOnClickListener {
                    dismissInternal()
                    AppLauncherHelper.copyPromptAndLaunchAi(appContext, prefs)
                }

                btnSecondary.text = appContext.getString(R.string.overlay_secondary_home)
                btnSecondary.setOnClickListener {
                    goHomeAndDismiss(appContext)
                }

                btnGhost.text = appContext.getString(R.string.overlay_ghost_end_study)
                btnGhost.setOnClickListener {
                    FocusStateManager.engine.resetToIdle()
                    GuardForegroundService.sync(appContext)
                    goHomeAndDismiss(appContext)
                }
            }

            OverlayScenario.STUDY_COMPLETED -> {
                val stats = prefs.getTodayStats()
                tvBadge.text = appContext.getString(R.string.overlay_badge_completed)
                tvBadge.setBackgroundResource(R.drawable.bg_pill_teal)
                tvCenterTimer.text = appContext.getString(R.string.overlay_timer_done)
                tvHeadline.text = appContext.getString(R.string.overlay_headline_completed, studyMinutes)
                tvSubtitle.text = appContext.getString(
                    R.string.overlay_subtitle_completed,
                    stats.startsCount,
                    stats.streakDays
                )
                promptPreviewCard.visibility = View.GONE

                btnPrimary.text = appContext.getString(R.string.overlay_primary_completed)
                btnPrimary.setOnClickListener {
                    dismissInternal()
                }

                btnSecondary.text = appContext.getString(R.string.overlay_secondary_completed)
                btnSecondary.setOnClickListener {
                    dismissInternal()
                }

                btnGhost.visibility = View.GONE
            }
        }

        val wm = appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
        }

        try {
            wm.addView(view, params)
            windowManager = wm
            currentView = view
            currentScenario = scenario
            view.requestFocus()
        } catch (e: Exception) {
            Toast.makeText(
                appContext,
                appContext.getString(R.string.overlay_show_failed_toast, e.message ?: ""),
                Toast.LENGTH_SHORT
            ).show()
            dismissInternal()
        }
    }

    private fun goHomeAndDismiss(appContext: Context) {
        dismissInternal()
        val wentHome = AppGuardAccessibilityService.requestGoHome()
        if (!wentHome) {
            AppLauncherHelper.launchHomeScreen(appContext)
        }
    }

    private fun dismissInternal() {
        activeTimer?.cancel()
        activeTimer = null
        holdTimer?.cancel()
        holdTimer = null
        breathAnimator?.cancel()
        breathAnimator = null

        val view = currentView
        val wm = windowManager
        currentView = null
        currentScenario = null
        if (view != null && wm != null) {
            try {
                wm.removeViewImmediate(view)
            } catch (_: Exception) {
                try {
                    wm.removeView(view)
                } catch (_: Exception) {
                    // Already detached
                }
            }
        }
    }
}
