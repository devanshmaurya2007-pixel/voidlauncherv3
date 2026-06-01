# VoidLauncher v2

Pure black. B&W icons. One-time study app picker. Custom swipe-down shade.
Root-locked. No escape without factory reset.

---

## What's new in v2

  ✦ App icons shown in black & white (auto-converted)
  ✦ Study apps picked via a GUI grid — no package names to type
  ✦ "STUDY" label → long press → opens full-screen app picker
  ✦ Confirm once → permanently locked (long press shows "Already locked")
  ✦ Swipe down from top → custom shade with: time, date, battery, WiFi
  ✦ Nav bar (back/home/recents) fully functional, styled black
  ✦ Only phone/call notifications pass through — everything else silenced

---

## How it works

### Home screen
  - Time (large monospace) + date
  - Core apps: Phone, Contacts, Gallery, Camera  (auto-detects Samsung variants)
  - "STUDY" divider (long press = opens picker if not locked)
  - Study apps (empty until you add them)

### Study app picker
  - Long press the "STUDY" label on home screen
  - All installed apps shown as B&W icons in a 4-column grid
  - Tap to select (white dot + brighter icon = selected)
  - "CONFIRM + LOCK" saves forever and runs root freeze
  - "CANCEL" exits without saving
  - After confirming, long pressing "STUDY" shows "Already locked"

### Swipe-down shade
  - Swipe down anywhere on home screen
  - Shows: HH:mm time, full date, battery % (with charging icon), WiFi bars
  - Swipe back up to dismiss
  - No quick-settings tiles, no notification list, no toggles

### Navigation bar
  - Fully functional: Back, Home, Recents all work normally
  - Styled black to blend with the launcher
  - Back on home screen does nothing (standard launcher behavior)

### Root freeze
  - Runs on first launch and every boot
  - Disables every app not in the whitelist via pm disable-user
  - Whitelist = system essentials + core apps + your study apps + Termux
  - Termux kept alive as emergency escape (see "To undo" below)

---

## Build

Requirements: Android Studio Hedgehog+ or Android SDK command line tools

  Option A — Android Studio:
    File → Open → select VoidLauncher2 folder
    Build → Build Bundle(s)/APK(s) → Build APK(s)
    APK: app/build/outputs/apk/debug/app-debug.apk

  Option B — Terminal:
    cd VoidLauncher2
    ./gradlew assembleDebug
    APK: app/build/outputs/apk/debug/app-debug.apk

---

## Install & Setup

  1. Install APK:
       adb install -r app-debug.apk
     Or: copy to phone, tap to install (enable Unknown Sources first)

  2. Lock as default launcher (root, permanent):
       Open Termux → su
       cmd package set-home-activity com.void_launcher/.MainActivity
     This bypasses the "Choose launcher" dialog permanently.

  3. Grant Magisk root to the launcher:
       Magisk app → Superuser → grant "com.void_launcher"

  4. Grant Notification Access (for call notifications):
       Settings → Apps → Special app access → Notification access → Void → ON
     OR via Termux (root):
       cmd notification allow_listener com.void_launcher/.VoidNotificationService

  5. Pick your study apps:
       Long press "STUDY" on home screen → select → CONFIRM + LOCK

  6. Done. Everything else is now frozen.

---

## If apps are missing from core list

The launcher auto-tries both stock Android and Samsung package names.
If your phone uses different packages (e.g. Xiaomi/MIUI), edit
MainActivity.java → CORE_APPS and CORE_APPS_SAMSUNG arrays.

Find correct package name:
  Termux: pm list packages | grep -i <appname>

---

## To undo everything

  Option A — Termux (Termux stays unfrozen by design):
    su
    # Re-enable all frozen apps
    for pkg in $(pm list packages -d | sed 's/package://'); do
      pm enable "$pkg"
    done
    # Restore original launcher
    cmd package set-home-activity com.android.launcher3/.Launcher
    # Clear study lock flag
    # (or just uninstall VoidLauncher)
    pm uninstall com.void_launcher

  Option B — Factory reset (always works, no Termux needed)

---

## File overview

  AndroidManifest.xml           Launcher intent, permissions, services
  MainActivity.java             Home screen, B&W icons, shade, long-press trigger
  AppPickerActivity.java        GUI grid to select study apps (one-time)
  CustomShadeView.java          Swipe-down status panel (time/battery/wifi)
  VoidNotificationService.java  Silences all non-call notifications
  RootManager.java              Reads prefs + runs pm disable-user freeze
  BootReceiver.java             Re-freezes on every restart
  res/layout/activity_main.xml  Home screen layout (FrameLayout + CustomShadeView)
  res/layout/activity_picker.xml  App picker grid layout

---

## Troubleshooting

  Shade doesn't appear on swipe:
    → Swipe slowly from the very top edge of the screen content area
    → The CustomShadeView detects 30dp+ downward movement

  Study picker shows empty grid:
    → Apps need CATEGORY_LAUNCHER intent filter to appear
    → System-only apps are filtered out by design

  Nav bar is white/colored instead of black:
    → Your ROM may override navigation bar color
    → Install Magisk module "NavBar Color" or use a Substratum theme

  Icons not converting to B&W:
    → ColorMatrix filter is applied twice (ColorMatrixColorFilter + matrix)
    → Both are redundant fallbacks — if one fails, the other handles it
