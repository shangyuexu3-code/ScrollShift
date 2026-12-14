package com.weiqi.start

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.EditText
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.weiqi.start.core.AppLauncherHelper
import com.weiqi.start.core.FocusSnapshot
import com.weiqi.start.core.FocusStateManager
import com.weiqi.start.core.GuardMode
import com.weiqi.start.data.PromptTemplates
import com.weiqi.start.data.WeiQiPrefs
import com.weiqi.start.databinding.ActivityMainBinding
import com.weiqi.start.service.GuardForegroundService
import com.weiqi.start.ui.GuardOverlayController

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var prefs: WeiQiPrefs
    private val uiHandler = Handler(Looper.getMainLooper())

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            refreshPermissionsUi()
            GuardForegroundService.sync(this)
        }

    private val stateListener: (FocusSnapshot) -> Unit = {
        runOnUiThread {
            refreshActiveBanner()
            refreshStatsUi()
        }
    }

    private val liveTimerRunnable = object : Runnable {
        override fun run() {
            refreshActiveBanner()
            uiHandler.postDelayed(this, 1000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        prefs = WeiQiPrefs(this)
        setupControls()
        bindInitialValues()
    }

    override fun onResume() {
        super.onResume()
        FocusStateManager.engine.addListener(stateListener)
        uiHandler.post(liveTimerRunnable)
        refreshAllUi()
        GuardForegroundService.sync(this)
    }

    override fun onPause() {
        super.onPause()
        FocusStateManager.engine.removeListener(stateListener)
        uiHandler.removeCallbacks(liveTimerRunnable)
    }

    private fun setupControls() {
        binding.switchGuard.setOnCheckedChangeListener { _, isChecked ->
            prefs.guardEnabled = isChecked
            GuardForegroundService.sync(this)
            val msg = getString(
                if (isChecked) R.string.toast_guard_enabled else R.string.toast_guard_paused
            )
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
        }

        binding.btnStopSession.setOnClickListener {
            FocusStateManager.engine.resetToIdle()
            GuardForegroundService.sync(this)
            refreshActiveBanner()
            Toast.makeText(this, getString(R.string.toast_session_stopped), Toast.LENGTH_SHORT).show()
        }

        binding.rowPermOverlay.setOnClickListener {
            AppLauncherHelper.openOverlaySettings(this)
        }

        binding.rowPermAccessibility.setOnClickListener {
            Toast.makeText(
                this,
                getString(R.string.toast_open_accessibility_guide),
                Toast.LENGTH_LONG
            ).show()
            AppLauncherHelper.openAccessibilitySettings(this)
        }

        binding.rowPermNotification.setOnClickListener {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                refreshPermissionsUi()
            }
        }

        binding.btnPreviewOverlay.setOnClickListener {
            if (!AppLauncherHelper.canDrawOverlays(this)) {
                Toast.makeText(this, getString(R.string.toast_enable_overlay_first), Toast.LENGTH_SHORT).show()
                AppLauncherHelper.openOverlaySettings(this)
                return@setOnClickListener
            }
            val previewPkg = prefs.blockedPackages.firstOrNull()
                ?: if (PromptTemplates.isChineseLocale()) "com.ss.android.ugc.aweme" else "com.zhiliaoapp.musically"
            GuardOverlayController.showBrakeGate(this, previewPkg, isPreview = true)
        }

        binding.etStudyTopic.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                prefs.studyTopic = s?.toString() ?: ""
                refreshPromptPreview()
            }
        })

        binding.chipGroupPrompts.setOnCheckedStateChangeListener { _, checkedIds ->
            val id = checkedIds.firstOrNull() ?: return@setOnCheckedStateChangeListener
            val templateId = when (id) {
                R.id.chipPromptIcebreaker -> "icebreaker"
                R.id.chipPromptQuiz -> "quiz"
                R.id.chipPromptFeynman -> "feynman"
                R.id.chipPromptMicroStep -> "micro_step"
                R.id.chipPromptCustom -> PromptTemplates.CUSTOM_ID
                else -> "icebreaker"
            }
            prefs.selectedPromptId = templateId
            if (templateId == PromptTemplates.CUSTOM_ID && prefs.customPrompt.isBlank()) {
                showCustomPromptDialog()
            }
            refreshPromptPreview()
        }

        binding.boxPromptPreview.setOnClickListener {
            if (prefs.selectedPromptId == PromptTemplates.CUSTOM_ID) {
                showCustomPromptDialog()
            } else {
                Toast.makeText(this, getString(R.string.toast_select_custom_prompt), Toast.LENGTH_SHORT).show()
            }
        }

        binding.btnQuickStartStudy.setOnClickListener {
            val minutes = prefs.microStudyMinutes
            FocusStateManager.engine.startMicroStudy(minutes)
            GuardForegroundService.sync(this)
            AppLauncherHelper.copyPromptAndLaunchAi(this, prefs)
        }

        binding.rowPickAiApp.setOnClickListener { showAiAppPickerDialog() }
        binding.rowPickBlockedApps.setOnClickListener { showBlockedAppsPickerDialog() }

        binding.chipGroupPause.setOnCheckedStateChangeListener { _, checkedIds ->
            val sec = when (checkedIds.firstOrNull()) {
                R.id.chipPause3 -> 3
                R.id.chipPause10 -> 10
                else -> 5
            }
            prefs.pauseSeconds = sec
            GuardForegroundService.sync(this)
        }

        binding.chipGroupBuffer.setOnCheckedStateChangeListener { _, checkedIds ->
            val min = when (checkedIds.firstOrNull()) {
                R.id.chipBuffer0 -> 0
                R.id.chipBuffer3 -> 3
                R.id.chipBuffer10 -> 10
                else -> 5
            }
            prefs.bufferMinutes = min
        }

        binding.chipGroupStudy.setOnCheckedStateChangeListener { _, checkedIds ->
            val min = when (checkedIds.firstOrNull()) {
                R.id.chipStudy5 -> 5
                R.id.chipStudy10 -> 10
                else -> 2
            }
            prefs.microStudyMinutes = min
            refreshQuickStartButtonLabel()
        }
    }

    private fun bindInitialValues() {
        binding.switchGuard.isChecked = prefs.guardEnabled
        binding.etStudyTopic.setText(prefs.studyTopic)

        val promptChipId = when (prefs.selectedPromptId) {
            "quiz" -> R.id.chipPromptQuiz
            "feynman" -> R.id.chipPromptFeynman
            "micro_step" -> R.id.chipPromptMicroStep
            PromptTemplates.CUSTOM_ID -> R.id.chipPromptCustom
            else -> R.id.chipPromptIcebreaker
        }
        binding.chipGroupPrompts.check(promptChipId)

        val pauseChipId = when (prefs.pauseSeconds) {
            3 -> R.id.chipPause3
            10 -> R.id.chipPause10
            else -> R.id.chipPause5
        }
        binding.chipGroupPause.check(pauseChipId)

        val bufferChipId = when (prefs.bufferMinutes) {
            0 -> R.id.chipBuffer0
            3 -> R.id.chipBuffer3
            10 -> R.id.chipBuffer10
            else -> R.id.chipBuffer5
        }
        binding.chipGroupBuffer.check(bufferChipId)

        val studyChipId = when (prefs.microStudyMinutes) {
            5 -> R.id.chipStudy5
            10 -> R.id.chipStudy10
            else -> R.id.chipStudy2
        }
        binding.chipGroupStudy.check(studyChipId)
    }

    private fun refreshAllUi() {
        refreshStatsUi()
        refreshPermissionsUi()
        refreshActiveBanner()
        refreshPromptPreview()
        refreshQuickStartButtonLabel()
        refreshAppSelectionSummaries()
    }

    private fun refreshStatsUi() {
        val stats = prefs.getTodayStats()
        binding.tvStatStarts.text = stats.startsCount.toString()
        binding.tvStatBlocked.text = stats.blockedCount.toString()
        binding.tvStatStreak.text = getString(R.string.stat_streak_value, stats.streakDays)
    }

    private fun refreshPermissionsUi() {
        val overlayOk = AppLauncherHelper.canDrawOverlays(this)
        val accOk = AppLauncherHelper.isAccessibilityEnabled(this)
        val notifOk = AppLauncherHelper.hasNotificationPermission(this)

        val okColor = ContextCompat.getColor(this, R.color.brand_primary)
        val warnColor = ContextCompat.getColor(this, R.color.amber_accent)

        binding.tvPermOverlayStatus.text = getString(
            if (overlayOk) R.string.perm_status_enabled else R.string.perm_status_go
        )
        binding.tvPermOverlayStatus.setTextColor(if (overlayOk) okColor else warnColor)

        binding.tvPermAccessibilityStatus.text = getString(
            if (accOk) R.string.perm_status_enabled else R.string.perm_status_go
        )
        binding.tvPermAccessibilityStatus.setTextColor(if (accOk) okColor else warnColor)

        binding.tvPermNotificationStatus.text = getString(
            if (notifOk) R.string.perm_status_enabled else R.string.perm_status_go
        )
        binding.tvPermNotificationStatus.setTextColor(if (notifOk) okColor else warnColor)

        val readyCount = listOf(overlayOk, accOk, notifOk).count { it }
        binding.tvPermSummary.text = if (readyCount == 3) {
            getString(R.string.perm_status_all_ready)
        } else {
            getString(R.string.perm_status_partial, readyCount)
        }
        binding.tvPermSummary.setTextColor(if (readyCount == 3) okColor else warnColor)
    }

    private fun refreshActiveBanner() {
        val snapshot = FocusStateManager.engine.current()
        if (snapshot.mode == GuardMode.IDLE) {
            binding.cardActiveSession.visibility = View.GONE
            return
        }
        binding.cardActiveSession.visibility = View.VISIBLE
        val rem = FocusStateManager.formatMillis(snapshot.remainingMillis(System.currentTimeMillis()))
        binding.tvActiveSessionTimer.text = rem
        binding.tvActiveSessionTitle.text = when (snapshot.mode) {
            GuardMode.MICRO_STUDYING -> getString(R.string.active_session_studying)
            GuardMode.PLAYING_BUFFER -> getString(R.string.active_session_buffer)
            GuardMode.IDLE -> ""
        }
    }

    private fun refreshPromptPreview() {
        val rendered = prefs.getRenderedPrompt()
        val suffix = if (prefs.selectedPromptId == PromptTemplates.CUSTOM_ID) {
            getString(R.string.prompt_custom_tap_hint)
        } else {
            ""
        }
        binding.tvPromptLivePreview.text = rendered + suffix
    }

    private fun refreshQuickStartButtonLabel() {
        val minutes = prefs.microStudyMinutes
        binding.btnQuickStartStudy.text = getString(R.string.btn_quick_start_study, minutes)
    }

    private fun refreshAppSelectionSummaries() {
        val aiPkg = prefs.aiAppPackage
        binding.tvSelectedAiApp.text = if (aiPkg.isNullOrBlank()) {
            getString(R.string.binding_ai_app_empty)
        } else {
            AppLauncherHelper.getAppLabel(this, aiPkg)
        }

        val blocked = prefs.blockedPackages
        if (blocked.isEmpty()) {
            binding.tvBlockedAppsSummary.text = getString(R.string.binding_blocked_empty)
        } else {
            val sep = if (PromptTemplates.isChineseLocale()) "、" else ", "
            val names = blocked.map { AppLauncherHelper.getAppLabel(this, it) }.distinct().sorted()
            binding.tvBlockedAppsSummary.text = if (names.size <= 3) {
                names.joinToString(sep)
            } else {
                getString(R.string.binding_blocked_more, names.take(3).joinToString(sep), names.size)
            }
        }
    }

    private fun showCustomPromptDialog() {
        val input = EditText(this).apply {
            setText(
                prefs.customPrompt.ifBlank {
                    getString(R.string.dialog_custom_prompt_default)
                }
            )
            setPadding(48, 32, 48, 24)
            minLines = 3
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.dialog_custom_prompt_title))
            .setMessage(getString(R.string.dialog_custom_prompt_message))
            .setView(input)
            .setPositiveButton(getString(R.string.btn_save)) { _, _ ->
                prefs.customPrompt = input.text.toString().trim()
                prefs.selectedPromptId = PromptTemplates.CUSTOM_ID
                refreshPromptPreview()
            }
            .setNegativeButton(getString(R.string.btn_cancel), null)
            .show()
    }

    private fun showAiAppPickerDialog() {
        val apps = AppLauncherHelper.queryLaunchableApps(this, PromptTemplates.knownAiPackages())
        if (apps.isEmpty()) {
            Toast.makeText(this, getString(R.string.toast_no_launchable_apps), Toast.LENGTH_SHORT).show()
            return
        }
        val labels = apps.map { app ->
            if (app.isRecommended) getString(R.string.dialog_pick_ai_recommended, app.label) else app.label
        }.toTypedArray()
        val currentIdx = apps.indexOfFirst { it.packageName == prefs.aiAppPackage }

        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.dialog_pick_ai_title))
            .setSingleChoiceItems(labels, currentIdx) { dialog, which ->
                val chosen = apps[which]
                prefs.aiAppPackage = chosen.packageName
                refreshAppSelectionSummaries()
                Toast.makeText(this, getString(R.string.toast_ai_bound, chosen.label), Toast.LENGTH_SHORT).show()
                dialog.dismiss()
            }
            .setNegativeButton(getString(R.string.btn_cancel), null)
            .show()
    }

    private fun showBlockedAppsPickerDialog() {
        val apps = AppLauncherHelper.queryLaunchableApps(this, PromptTemplates.knownEntertainmentPackages)
        if (apps.isEmpty()) {
            Toast.makeText(this, getString(R.string.toast_no_launchable_apps), Toast.LENGTH_SHORT).show()
            return
        }
        val currentBlocked = prefs.blockedPackages.toMutableSet()
        val labels = apps.map { app ->
            if (app.isRecommended) "★ ${app.label}" else app.label
        }.toTypedArray()
        val checked = BooleanArray(apps.size) { idx -> apps[idx].packageName in currentBlocked }

        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.dialog_pick_blocked_title))
            .setMultiChoiceItems(labels, checked) { _, which, isChecked ->
                val pkg = apps[which].packageName
                if (isChecked) currentBlocked.add(pkg) else currentBlocked.remove(pkg)
            }
            .setPositiveButton(getString(R.string.btn_save)) { _, _ ->
                prefs.blockedPackages = currentBlocked
                refreshAppSelectionSummaries()
                Toast.makeText(
                    this,
                    getString(R.string.toast_blocked_updated, currentBlocked.size),
                    Toast.LENGTH_SHORT
                ).show()
            }
            .setNegativeButton(getString(R.string.btn_cancel), null)
            .show()
    }
}
