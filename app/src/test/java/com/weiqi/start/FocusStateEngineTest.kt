package com.weiqi.start

import com.weiqi.start.core.FocusStateEngine
import com.weiqi.start.core.FocusStateManager
import com.weiqi.start.core.GuardMode
import com.weiqi.start.core.InterceptionAction
import com.weiqi.start.data.PromptTemplates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusStateEngineTest {

    private val tiktok = "com.zhiliaoapp.musically"
    private val douyin = "com.ss.android.ugc.aweme"
    private val aiApp = "com.openai.chatgpt"
    private val selfApp = "com.weiqi.start"
    private val blocked = setOf(tiktok, douyin)

    @Test
    fun openingBlockedAppInIdleTriggersBrakeGate() {
        var now = 1_000_000L
        val engine = FocusStateEngine(clock = { now })

        val action = engine.evaluateForegroundApp(
            packageName = tiktok,
            guardEnabled = true,
            blockedPackages = blocked,
            selfPackage = selfApp
        )
        assertEquals(InterceptionAction.SHOW_BRAKE_GATE, action)
    }

    @Test
    fun playBufferAllowsBlockedAppUntilExpired() {
        var now = 1_000_000L
        val engine = FocusStateEngine(clock = { now })

        engine.startPlayBuffer(minutes = 5, targetPackage = tiktok)
        assertEquals(GuardMode.PLAYING_BUFFER, engine.current().mode)

        now += 2 * 60_000L
        assertFalse(engine.current().isExpired(now))
        assertEquals(
            InterceptionAction.NONE,
            engine.evaluateForegroundApp(tiktok, true, blocked, selfApp)
        )

        now += 3 * 60_000L
        assertTrue(engine.current().isExpired(now))
        assertEquals(
            InterceptionAction.SHOW_BRAKE_GATE,
            engine.evaluateForegroundApp(tiktok, true, blocked, selfApp)
        )
    }

    @Test
    fun microStudyRedirectsWhenUserSwitchesBackToBlockedApp() {
        var now = 2_000_000L
        val engine = FocusStateEngine(clock = { now })

        engine.startMicroStudy(minutes = 2)
        assertEquals(GuardMode.MICRO_STUDYING, engine.current().mode)

        assertEquals(
            InterceptionAction.NONE,
            engine.evaluateForegroundApp(aiApp, true, blocked, selfApp)
        )

        now += 30_000L
        assertEquals(
            InterceptionAction.SHOW_STUDY_REMINDER,
            engine.evaluateForegroundApp(douyin, true, blocked, selfApp)
        )
    }

    @Test
    fun promptTemplatesRenderBilingualTopicsCleanly() {
        val en = PromptTemplates.render("icebreaker", "Linear Algebra", isChinese = false)
        assertTrue(en.contains("Linear Algebra"))
        assertFalse(en.contains("{topic}"))

        val enFallback = PromptTemplates.render("quiz", "   ", isChinese = false)
        assertTrue(enFallback.contains("what I want to learn today"))

        val zh = PromptTemplates.render("icebreaker", "高数微积分", isChinese = true)
        assertTrue(zh.contains("高数微积分"))
        assertFalse(zh.contains("【主题】"))

        val customEn = PromptTemplates.render(
            PromptTemplates.CUSTOM_ID,
            "Embedded C",
            "Quiz me on {topic}",
            isChinese = false
        )
        assertEquals("Quiz me on Embedded C", customEn)

        val customZh = PromptTemplates.render(
            PromptTemplates.CUSTOM_ID,
            "雅思口语",
            "帮我练【主题】",
            isChinese = true
        )
        assertEquals("帮我练雅思口语", customZh)
    }

    @Test
    fun defaultBlockedPackagesAdaptToLocale() {
        assertTrue("com.zhiliaoapp.musically" in PromptTemplates.defaultBlockedPackages(isChinese = false))
        assertTrue("com.ss.android.ugc.aweme" in PromptTemplates.defaultBlockedPackages(isChinese = true))
    }

    @Test
    fun timerFormattingRoundsUpNicely() {
        assertEquals("02:00", FocusStateManager.formatMillis(120_000L))
        assertEquals("00:05", FocusStateManager.formatMillis(4_200L))
        assertEquals("00:00", FocusStateManager.formatMillis(0L))
    }
}
