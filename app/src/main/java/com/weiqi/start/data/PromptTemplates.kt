package com.weiqi.start.data

import java.util.Locale

data class PromptTemplate(
    val id: String,
    val titleEn: String,
    val titleZh: String,
    val tagEn: String,
    val tagZh: String,
    val bodyEn: String,
    val bodyZh: String
)

object PromptTemplates {
    const val CUSTOM_ID = "custom"

    fun isChineseLocale(locale: Locale = Locale.getDefault()): Boolean {
        return locale.language.equals("zh", ignoreCase = true)
    }

    val builtIn: List<PromptTemplate> = listOf(
        PromptTemplate(
            id = "icebreaker",
            titleEn = "Icebreaker",
            titleZh = "极简破冰（推荐）",
            tagEn = "3 lines + 1 quiz",
            tagZh = "3句话+1道题",
            bodyEn = "I'm tempted to doomscroll instead of studying {topic}. Hook me with 3 fascinating sentences about it, then give me 1 super-easy multiple-choice warm-up question.",
            bodyZh = "我现在有点不想开始学【主题】，请先用 3 句话讲一个最有趣的切入点，然后给我出 1 道超简单的选择题热身。"
        ),
        PromptTemplate(
            id = "quiz",
            titleEn = "2-Min Quiz",
            titleZh = "2 分钟微测",
            tagEn = "Instant start",
            tagZh = "立刻上手",
            bodyEn = "Give me 1 beginner multiple-choice question (A/B/C/D) on {topic}. Wait for my answer, then explain it in 2 punchy sentences.",
            bodyZh = "请给我出 1 道关于【主题】的基础选择题（带 A/B/C/D 选项），我回答完后你再给我 2 句话讲解。"
        ),
        PromptTemplate(
            id = "feynman",
            titleEn = "Feynman Check",
            titleZh = "费曼反问",
            tagEn = "Teach to learn",
            tagZh = "以教促学",
            bodyEn = "I have 2 minutes to review {topic}. Pretend you're a complete beginner and ask me 1 core question so I can explain it in plain English.",
            bodyZh = "我想用 2 分钟复习【主题】，请你假装完全不懂的新手，向我提 1 个最核心的问题，等我用大白话回答你。"
        ),
        PromptTemplate(
            id = "micro_step",
            titleEn = "Tiny Concept",
            titleZh = "最小知识点",
            tagEn = "Zero pressure",
            tagZh = "零压力",
            bodyEn = "Break {topic} down into the smallest concept I can understand in 2 minutes, using plain language and 1 everyday analogy.",
            bodyZh = "帮我把【主题】拆成一个现在花 2 分钟就能看懂的最小知识点，用通俗大白话和 1 个生活例子讲给我听。"
        )
    )

    val defaultGlobalBlockedPackages: Set<String> = setOf(
        "com.zhiliaoapp.musically",       // TikTok (Global)
        "com.ss.android.ugc.trill",       // TikTok (Asia)
        "com.instagram.android",          // Instagram
        "com.google.android.youtube"      // YouTube
    )

    val defaultChineseBlockedPackages: Set<String> = setOf(
        "com.ss.android.ugc.aweme",       // 抖音
        "com.ss.android.ugc.aweme.lite",  // 抖音极速版
        "com.ss.android.ugc.live"         // 抖音火山版
    )

    fun defaultBlockedPackages(isChinese: Boolean = isChineseLocale()): Set<String> {
        return if (isChinese) defaultChineseBlockedPackages else defaultGlobalBlockedPackages
    }

    val knownEntertainmentPackages: List<String> = listOf(
        // Global short-video & social
        "com.zhiliaoapp.musically",       // TikTok
        "com.ss.android.ugc.trill",       // TikTok (Asia)
        "com.instagram.android",          // Instagram
        "com.google.android.youtube",     // YouTube
        "com.twitter.android",            // X (Twitter)
        "com.reddit.frontpage",           // Reddit
        "com.facebook.katana",            // Facebook
        "com.snapchat.android",           // Snapchat
        "com.instagram.barcelona",        // Threads
        "tv.twitch.android.app",          // Twitch
        // Chinese short-video, social & games
        "com.ss.android.ugc.aweme",       // 抖音
        "com.ss.android.ugc.aweme.lite",  // 抖音极速版
        "com.ss.android.ugc.live",        // 抖音火山版
        "com.smile.gifmaker",             // 快手
        "com.kuaishou.nebula",            // 快手极速版
        "com.xingin.xhs",                 // 小红书
        "tv.danmaku.bili",                // 哔哩哔哩
        "com.sina.weibo",                 // 微博
        "com.zhihu.android",              // 知乎
        "com.tencent.tmgp.sgame"          // 王者荣耀
    )

    private val globalAiPackages: List<String> = listOf(
        "com.openai.chatgpt",             // ChatGPT
        "com.anthropic.claude",           // Claude
        "com.google.android.apps.bard",   // Gemini
        "ai.perplexity.app.android",      // Perplexity
        "com.deepseek.chat",              // DeepSeek
        "ai.x.grok",                      // Grok
        "com.poe.android",                // Poe
        "com.larus.nova",                 // Doubao
        "com.moonshot.kimichat",          // Kimi
        "com.aliyun.tongyi",              // Tongyi
        "com.tencent.hunyuan.app.chat",   // Yuanbao
        "com.baidu.newapp",               // Wenxiaoyan
        "com.zhipuai.qingyan",            // Zhipu Qingyan
        "com.quark.browser"               // Quark
    )

    private val chineseAiPackages: List<String> = listOf(
        "com.larus.nova",                 // 豆包
        "com.deepseek.chat",              // DeepSeek
        "com.moonshot.kimichat",          // Kimi
        "com.aliyun.tongyi",              // 通义
        "com.tencent.hunyuan.app.chat",   // 腾讯元宝
        "com.baidu.newapp",               // 文小言/文心一言
        "com.openai.chatgpt",             // ChatGPT
        "com.google.android.apps.bard",   // Gemini
        "com.anthropic.claude",           // Claude
        "ai.perplexity.app.android",      // Perplexity
        "com.zhipuai.qingyan",            // 智谱清言
        "com.quark.browser"               // 夸克
    )

    fun knownAiPackages(isChinese: Boolean = isChineseLocale()): List<String> {
        return if (isChinese) chineseAiPackages else globalAiPackages
    }

    fun render(
        templateId: String,
        topic: String,
        customBody: String = "",
        isChinese: Boolean = isChineseLocale()
    ): String {
        val fallbackTopic = if (isChinese) "今天要学的内容" else "what I want to learn today"
        val cleanTopic = topic.trim().ifEmpty { fallbackTopic }
        val template = builtIn.firstOrNull { it.id == templateId } ?: builtIn.first()
        val raw = if (templateId == CUSTOM_ID && customBody.isNotBlank()) {
            customBody.trim()
        } else {
            if (isChinese) template.bodyZh else template.bodyEn
        }
        return raw
            .replace("{topic}", cleanTopic)
            .replace("【主题】", cleanTopic)
    }
}
