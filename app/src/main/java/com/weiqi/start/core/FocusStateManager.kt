package com.weiqi.start.core

import java.util.concurrent.CopyOnWriteArraySet

enum class GuardMode {
    IDLE,
    PLAYING_BUFFER,
    MICRO_STUDYING
}

data class FocusSnapshot(
    val mode: GuardMode = GuardMode.IDLE,
    val endTimeMillis: Long = 0L,
    val totalDurationMillis: Long = 0L,
    val activePackage: String? = null,
    val lastForegroundPackage: String? = null,
    val extensionUsedInSession: Int = 0
) {
    fun remainingMillis(nowMillis: Long): Long {
        if (mode == GuardMode.IDLE) return 0L
        return (endTimeMillis - nowMillis).coerceAtLeast(0L)
    }

    fun isExpired(nowMillis: Long): Boolean {
        return mode != GuardMode.IDLE && nowMillis >= endTimeMillis
    }
}

enum class InterceptionAction {
    NONE,
    SHOW_BRAKE_GATE,
    SHOW_STUDY_REMINDER
}

class FocusStateEngine(
    private val clock: () -> Long = { System.currentTimeMillis() }
) {
    private var snapshot: FocusSnapshot = FocusSnapshot()
    private val listeners = CopyOnWriteArraySet<(FocusSnapshot) -> Unit>()

    @Synchronized
    fun current(): FocusSnapshot = snapshot

    fun addListener(listener: (FocusSnapshot) -> Unit) {
        listeners.add(listener)
        listener(snapshot)
    }

    fun removeListener(listener: (FocusSnapshot) -> Unit) {
        listeners.remove(listener)
    }

    @Synchronized
    fun updateForegroundPackage(packageName: String) {
        snapshot = snapshot.copy(lastForegroundPackage = packageName)
    }

    @Synchronized
    fun startPlayBuffer(minutes: Int, targetPackage: String?, isExtension: Boolean = false): FocusSnapshot {
        val durationMs = minutes.coerceAtLeast(1) * 60_000L
        val now = clock()
        snapshot = snapshot.copy(
            mode = GuardMode.PLAYING_BUFFER,
            endTimeMillis = now + durationMs,
            totalDurationMillis = durationMs,
            activePackage = targetPackage,
            extensionUsedInSession = if (isExtension) snapshot.extensionUsedInSession + 1 else 0
        )
        notifyListeners()
        return snapshot
    }

    @Synchronized
    fun startMicroStudy(minutes: Int): FocusSnapshot {
        val durationMs = minutes.coerceAtLeast(1) * 60_000L
        val now = clock()
        snapshot = snapshot.copy(
            mode = GuardMode.MICRO_STUDYING,
            endTimeMillis = now + durationMs,
            totalDurationMillis = durationMs,
            activePackage = null,
            extensionUsedInSession = 0
        )
        notifyListeners()
        return snapshot
    }

    @Synchronized
    fun resetToIdle(): FocusSnapshot {
        snapshot = snapshot.copy(
            mode = GuardMode.IDLE,
            endTimeMillis = 0L,
            totalDurationMillis = 0L,
            activePackage = null,
            extensionUsedInSession = 0
        )
        notifyListeners()
        return snapshot
    }

    /**
     * Decides what should happen when a foreground app becomes visible.
     */
    @Synchronized
    fun evaluateForegroundApp(
        packageName: String,
        guardEnabled: Boolean,
        blockedPackages: Set<String>,
        selfPackage: String
    ): InterceptionAction {
        snapshot = snapshot.copy(lastForegroundPackage = packageName)
        if (!guardEnabled) return InterceptionAction.NONE
        if (packageName == selfPackage) return InterceptionAction.NONE
        if (packageName !in blockedPackages) return InterceptionAction.NONE

        val now = clock()
        return when (snapshot.mode) {
            GuardMode.IDLE -> InterceptionAction.SHOW_BRAKE_GATE
            GuardMode.PLAYING_BUFFER -> {
                if (snapshot.isExpired(now)) {
                    InterceptionAction.SHOW_BRAKE_GATE
                } else {
                    InterceptionAction.NONE
                }
            }
            GuardMode.MICRO_STUDYING -> {
                if (snapshot.isExpired(now)) {
                    InterceptionAction.NONE
                } else {
                    InterceptionAction.SHOW_STUDY_REMINDER
                }
            }
        }
    }

    private fun notifyListeners() {
        val current = snapshot
        listeners.forEach { it(current) }
    }
}

object FocusStateManager {
    val engine = FocusStateEngine()

    fun formatMillis(millis: Long): String {
        val totalSeconds = ((millis + 999L) / 1000L).coerceAtLeast(0L)
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return String.format("%02d:%02d", minutes, seconds)
    }
}
