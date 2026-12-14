# ScrollShift

**Turn doomscrolling impulses into 2-minute AI micro-learning sessions.**

[![Platform](https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-0F766E)](https://developer.android.com)
[![Language](https://img.shields.io/badge/Kotlin-2.0-7F52FF)](https://kotlinlang.org)
[![Privacy](https://img.shields.io/badge/Internet%20Permission-NONE-14B8A6)](#-privacy--offline-guarantee)
[![License](https://img.shields.io/badge/License-MIT-blue)](LICENSE)

ScrollShift is a lightweight, **100% offline, open-source** Android app that intercepts mindless launches of TikTok, Instagram, YouTube, X, Reddit, or Douyin — pauses you with a calm breathing gate — and **redirects that exact urge into a 1-tap, 2-minute AI micro-learning session** inside ChatGPT, Claude, Gemini, Perplexity, or DeepSeek.

---

## Why I Built ScrollShift

Most screen-time blockers fail for two reasons:
1. **Hard blockers fight willpower.** You get annoyed, disable the blocker, and feel worse.
2. **Pause-only apps leave a vacuum.** You take a deep breath… and still don't know what to do instead, so you open the feed anyway.

Getting started on studying or building is only hard for the **first 2 minutes**. ScrollShift bridges that exact gap:

> **Impulse to open TikTok** → **5-second breathing gate** → **1 tap** → copies a zero-friction AI starter prompt (*3-sentence hook + 1 dead-simple quiz*) and jumps straight into your AI app for a **2-minute micro-start**.

---

## Key Features

- **Calm Breathing Brake Gate**: Intercepts selected distracting apps with a 3s / 5s / 10s breathing countdown overlay (no jarring guilt trips).
- **1-Tap AI Dopamine Redirect**: Auto-copies a personalized starter prompt for your chosen `{topic}` and launches **ChatGPT, Claude, Gemini, Perplexity, DeepSeek**, or any installed AI app.
- **4 Evidence-Backed Starter Templates (+ Custom)**:
  - **Icebreaker**: 3 fascinating sentences + 1 easy warm-up question
  - **2-Min Quiz**: 1 quick multiple-choice question + 2-sentence explanation
  - **Feynman Check**: AI plays a beginner and asks you 1 core question
  - **Tiny Concept**: Breaks a scary topic into a 2-minute real-life analogy
- **Timed Scroll Buffer + High-Friction Extension**: Need a short break? Take a 3 / 5 / 10-min timed scroll buffer. When time expires, the gate snaps back — extending by +3 min requires a **conscious 3-second hold**.
- **Anti-Slip Study Guard**: If muscle memory makes you open TikTok mid-session, ScrollShift gently nudges you right back to finish your 2 minutes.
- **Bilingual (English & 简体中文)**: Automatically adapts UI, app defaults, and AI prompts to your system language.

---

## Privacy & Offline Guarantee

Accessibility permissions should never be a black box.
- **Zero `INTERNET` permission** in [`AndroidManifest.xml`](app/src/main/AndroidManifest.xml) — ScrollShift is **architecturally incapable** of uploading analytics, usage history, or personal data.
- `AppGuardAccessibilityService` only listens to `TYPE_WINDOW_STATE_CHANGED` package names to detect when a blocked app opens. It **never** reads screen text, notifications, keystrokes, or messages.
- Zero ads. Zero accounts. Zero subscriptions.

---

## Download & Install

1. Go to the [**Releases**](../../releases) page and download the latest `ScrollShift-v1.1.0.apk`.
2. Install the APK on Android 8.0+ (enable *Install unknown apps* if prompted).
3. Grant the 3 local permissions directly from the home card:
   - **Display Over Other Apps** (renders the breathing brake gate)
   - **Accessibility Guard** (*ScrollShift · Doomscroll Brake*)
   - **Notifications** (keeps active countdown timers alive)
4. Pick your **Target AI App** and **Apps to Brake**, enter a topic you want to learn, and tap **Preview Breathing Brake Gate** to test it instantly.

> **Tip**: Set Battery Optimization for ScrollShift to **Unrestricted** in Android Settings so OEM battery savers don't kill the guard service.

---

## Architecture

```text
app/src/main/java/com/weiqi/start/
├── core/
│   ├── FocusStateManager.kt        # Pure, unit-tested finite state machine (IDLE / PLAYING_BUFFER / MICRO_STUDYING)
│   └── AppLauncherHelper.kt        # Clipboard prompt copy, app picker, gentle haptics & permission helpers
├── data/
│   ├── PromptTemplates.kt          # Bilingual starter prompts & global/regional app presets
│   └── WeiQiPrefs.kt               # Local SharedPreferences stats, streak & settings
├── service/
│   ├── AppGuardAccessibilityService.kt  # Foreground package detector (no content reading)
│   └── GuardForegroundService.kt        # Countdown tick loop & ongoing notification
└── ui/
    └── GuardOverlayController.kt   # Breathing overlay & 3s long-press friction gate
```

### Build From Source

Requires JDK 17 and Android SDK (API 35):

```bash
./gradlew testDebugUnitTest assembleDebug
```

---

## Roadmap

- [x] Breathing brake gate + 1-tap AI prompt redirect
- [x] Timed scroll buffer + 3-second high-friction hold extension
- [x] Full English & Simplified Chinese localization + global app defaults
- [ ] Direct URL-scheme prefill for supported AI apps (skip manual paste)
- [ ] Weekly impulse-to-learning conversion chart
- [ ] Optional **ESP32 physical desk lamp / buzzer companion** (hardware brake!)

---

## Contributing & Feedback

Built by an 18-year-old freshman in Electrical Engineering & Intelligent Control who got tired of losing hours to short-form videos.
Issues, PRs, and brutal feedback are welcome! If ScrollShift saved you even 10 minutes today, consider leaving a ⭐ on GitHub.

**Need a custom offline Android utility app, MVP, or Python/FFmpeg automation pipeline?**
👉 [Hire me on Fiverr](https://www.fiverr.com/xsyysc)
