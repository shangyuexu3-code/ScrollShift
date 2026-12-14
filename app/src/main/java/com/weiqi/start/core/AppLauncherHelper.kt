package com.weiqi.start.core

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.weiqi.start.R
import com.weiqi.start.data.PromptTemplates
import com.weiqi.start.data.WeiQiPrefs
import com.weiqi.start.service.AppGuardAccessibilityService

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val isRecommended: Boolean
)

object AppLauncherHelper {

    fun canDrawOverlays(context: Context): Boolean = Settings.canDrawOverlays(context)

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun isAccessibilityEnabled(context: Context): Boolean {
        if (AppGuardAccessibilityService.isRunning) return true
        val expectedComponent = ComponentName(context, AppGuardAccessibilityService::class.java)
            .flattenToString()
        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return enabledServices.split(':').any { it.equals(expectedComponent, ignoreCase = true) }
    }

    fun openOverlaySettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    fun openAccessibilitySettings(context: Context) {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    fun getAppLabel(context: Context, packageName: String): String {
        return try {
            val pm = context.packageManager
            val appInfo = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(appInfo).toString()
        } catch (_: Exception) {
            val isZh = PromptTemplates.isChineseLocale()
            when (packageName) {
                "com.zhiliaoapp.musically", "com.ss.android.ugc.trill" -> "TikTok"
                "com.instagram.android" -> "Instagram"
                "com.google.android.youtube" -> "YouTube"
                "com.twitter.android" -> "X"
                "com.reddit.frontpage" -> "Reddit"
                "com.facebook.katana" -> "Facebook"
                "com.snapchat.android" -> "Snapchat"
                "com.instagram.barcelona" -> "Threads"
                "tv.twitch.android.app" -> "Twitch"
                "com.ss.android.ugc.aweme" -> if (isZh) "抖音" else "Douyin"
                "com.ss.android.ugc.aweme.lite" -> if (isZh) "抖音极速版" else "Douyin Lite"
                "com.ss.android.ugc.live" -> if (isZh) "抖音火山版" else "Douyin Live"
                else -> packageName
            }
        }
    }

    fun queryLaunchableApps(
        context: Context,
        preferredPackages: List<String>
    ): List<InstalledAppInfo> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolveInfos = pm.queryIntentActivities(intent, 0)
        val preferredOrder = preferredPackages.withIndex().associate { it.value to it.index }

        val seen = HashSet<String>()
        val result = ArrayList<InstalledAppInfo>()
        for (info in resolveInfos) {
            val pkg = info.activityInfo.packageName ?: continue
            if (pkg == context.packageName || !seen.add(pkg)) continue
            val label = info.loadLabel(pm)?.toString()?.takeIf { it.isNotBlank() } ?: pkg
            result.add(
                InstalledAppInfo(
                    packageName = pkg,
                    label = label,
                    isRecommended = pkg in preferredOrder
                )
            )
        }

        return result.sortedWith(
            compareBy<InstalledAppInfo>(
                { preferredOrder[it.packageName] ?: Int.MAX_VALUE },
                { it.label.lowercase() }
            )
        )
    }

    fun findDefaultInstalledAiApp(context: Context): String? {
        val pm = context.packageManager
        for (pkg in PromptTemplates.knownAiPackages()) {
            if (pm.getLaunchIntentForPackage(pkg) != null) {
                return pkg
            }
        }
        return null
    }

    fun copyPromptAndLaunchAi(context: Context, prefs: WeiQiPrefs): Boolean {
        val prompt = prefs.getRenderedPrompt()
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(
            ClipData.newPlainText(context.getString(R.string.clipboard_prompt_label), prompt)
        )

        val targetPkg = prefs.aiAppPackage ?: findDefaultInstalledAiApp(context)?.also {
            prefs.aiAppPackage = it
        }

        if (targetPkg.isNullOrBlank()) {
            Toast.makeText(
                context,
                context.getString(R.string.toast_copied_pick_ai),
                Toast.LENGTH_LONG
            ).show()
            return false
        }

        val launchIntent = context.packageManager.getLaunchIntentForPackage(targetPkg)
        if (launchIntent == null) {
            Toast.makeText(
                context,
                context.getString(R.string.toast_copied_ai_missing),
                Toast.LENGTH_LONG
            ).show()
            return false
        }

        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        context.startActivity(launchIntent)
        val aiLabel = getAppLabel(context, targetPkg)
        Toast.makeText(
            context,
            context.getString(R.string.toast_copied_launched_ai, aiLabel),
            Toast.LENGTH_LONG
        ).show()
        return true
    }

    fun launchHomeScreen(context: Context) {
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        context.startActivity(homeIntent)
    }

    fun vibrateGentle(context: Context, strong: Boolean = false) {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                manager.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            val pattern = if (strong) longArrayOf(0, 180, 90, 220) else longArrayOf(0, 90)
            vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
        } catch (_: Exception) {
            // Ignore vibration failures on devices without vibrator
        }
    }
}
