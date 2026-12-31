# Habit Calendar Widget (Android 16)

A widget-first Android 16 home screen habit tracker built with **Jetpack Glance 1.2.0** and **Material You** dynamic colors.

## Features
- **Unified All-Habits Summary View**: See and check off all your daily habits right on your home screen without swiping through them one by one.
- **Interactive Monthly Calendar View**: Tap any habit (or **`📅 Cal`**) to toggle past/current days, browse months, and see partial-progress shading and slip markers.
- **Streaks & Monthly Progress**: Live **🔥 current streak**, **🏆 best streak**, and monthly completion counts.
- **Positive (Build) & Negative (Avoid) Habits**:
  - **Build habits** support single check-offs or **multi-count daily targets** (e.g., `8 glasses` of water/day) with `+1` and `−` undo controls directly on the widget.
  - **Avoid habits** cycle `Unlogged` → **`✓ Clean`** (builds streak) → **`✕ Slipped`** (red marker) → `Unlogged`.
- **Flexible Habits**: Add, edit, or delete habits with optional custom emojis from your keyboard and 8 accent colors. Multiple widget instances are supported—each remembers its own view mode and selected habit.

## Install on Your Android 16 Phone
1. Open the **Actions** tab in this repository and select the latest **Build Android 16 Widget APK** run.
2. Download the **`habit-widget-debug-apk`** artifact and unzip `app-debug.apk` on your phone.
3. Install `app-debug.apk` (allow installing from your browser/Files app if prompted).
4. Open **Habit Widget** once and tap **`+ Pin Widget`** (or long-press your home screen → **Widgets** → **Habit Calendar**).

## Build Locally
```bash
./gradlew testDebugUnitTest assembleDebug
```
The compiled APK will be at `app/build/outputs/apk/debug/app-debug.apk`.
