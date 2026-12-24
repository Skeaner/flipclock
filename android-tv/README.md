# FlipClock for Android TV / Xiaomi TV

English | [简体中文](README.zh-CN.md)

A native Kotlin Android TV screensaver powered by `DreamService`, an optional Xiaomi TV Accessibility takeover service, and hardware-accelerated `Canvas` rendering. It faithfully ports the desktop (C/SDL2) flip card physics, top date & weekday display, and periodic anti-burn-in light wave animation.

## Features

- **1:1 Visual & Animation Parity**: Smooth 300ms cosine folding flip animation, rounded split cards, and low-CPU idle mode (zero redundant redraws while static; 60 FPS during flip and wave animations).
- **Ultra-Lightweight & Zero Heavy Dependencies**: Uses the TV's built-in bold sans-serif typeface with no Leanback or Compose overhead, supporting **Android 5.0 (API 21) through Android 15 (API 35)** in a signed Release APK under 100 KB.
- **Dual Screensaver Modes**: Supports both standard Android TV `DreamService` and a **Xiaomi TV Accessibility Takeover Service** (for MIUI TV / PatchWall / HyperOS TV firmwares that disable Android's native `DreamManagerService`), plus optional fallback idle timeout and optional **Keep ADB Enabled** guard.
- **Anti-Burn-In Light Wave**: Faithful `320×180` additive (`ADD`) monochrome twisted silk light ribbon with configurable interval and duration.
- **TV Remote (D-Pad) Settings UI**: Configure 12/24-hour format, seconds card, top date language & format, 4 dark/night-soft/retro themes, scaling, wave parameters, and takeover options with a live side-by-side mini preview and scrollable ADB command reference.

## Getting the APK

### Option 1: Download from GitHub Releases (Recommended)

Download `flipclock-vX.Y.Z-android-tv.apk` directly from the [Releases page](https://github.com/Skeaner/flipclock/releases).

### Option 2: Build Locally with Android Studio or Gradle

1. Open the `android-tv/` directory directly in **Android Studio**.
2. Add your keystore password in `android-tv/local.properties` (git-ignored):
   ```properties
   sign.Password=your_keystore_password
   ```
3. Let Gradle sync (`Gradle 9.1.0` + `AGP 9.0.1` + `compileSdk 35`).
4. Build the signed APK:
   - In Android Studio: `Build -> Generate App Bundles or APKs -> Generate APKs` (R8 minification and resource shrinking enabled; output at `app/build/outputs/apk/release/app-release.apk`).
   - Or from the terminal:
     ```powershell
     .\gradlew.bat assembleRelease
     ```

## GitHub Actions Automated Release Setup

The root [`.github/workflows/release.yml`](../.github/workflows/release.yml) automatically builds and attaches `flipclock-vX.Y.Z-android-tv.apk` on every release:

1. In your GitHub repository under **Settings -> Secrets and variables -> Actions**, add:
   - `ANDROID_SIGN_PASSWORD` *(required)*: Keystore / key password for `sign.jks`. Written to a temporary `android-tv/local.properties` during CI and removed immediately afterward.
   - `ANDROID_KEYSTORE_BASE64` *(optional, recommended for public repos)*: Base64-encoded contents of `sign.jks` (PowerShell: `[Convert]::ToBase64String([IO.File]::ReadAllBytes("sign.jks"))`). When set, you can keep `sign.jks` out of Git; otherwise the workflow falls back to `android-tv/sign.jks` in the repository.
2. When you trigger the **Release** workflow with a version number (e.g. `2.11.0`):
   - `versionName` is set to the release version and `versionCode` is incremented by `+1`;
   - Unit tests run, the signed Release APK is assembled, and its signature is verified with `apksigner`;
   - Only after all platform builds succeed, the updated `android-tv/app/build.gradle.kts` is committed back to the branch, tagged as `v<version>`, and published alongside the Windows and Linux packages.

## Installation & Activation on Xiaomi TV / Android TV

> Xiaomi TVs (PatchWall / MIUI TV / HyperOS TV) hide third-party screensaver controls from the system UI and often disable Android's native `DreamManagerService`, so activation is performed via **ADB**.

### 1. Enable ADB Debugging on Xiaomi TV
1. Go to **Settings -> About** and click **Product Model** repeatedly until Developer Mode is enabled.
2. Go to **Account & Security** and turn on **ADB Debugging** and **Install from Unknown Sources**.
3. Check the TV's LAN IP address under **Settings -> Network Info** (e.g. `192.168.1.100`).

### 2. Connect and Install the APK
```bash
adb connect 192.168.1.100:5555
adb install -r flipclock-vX.Y.Z-android-tv.apk
```
*(For a local release build, use `app/build/outputs/apk/release/app-release.apk`. Always use `-r` when upgrading so your Accessibility Service configuration and granted permissions are preserved. Accept the debugging authorization prompt on the TV screen on first connection.)*

### 3. Activate FlipClock Screensaver

#### Method A: Xiaomi TV Recommended Mode (Accessibility Takeover)

> Most mainland Xiaomi TV firmwares disable Android's native `DreamManagerService` (`config_dreamsSupported=false`), so `screensaver_components` has no effect. Use FlipClock's built-in **Xiaomi TV Takeover Service** instead:
> - **Keep Xiaomi's built-in screensaver enabled (do NOT disable `com.mitv.screensaver`)** so the TV continues to handle idle timing and video-playback detection (movies and casting are never interrupted);
> - The instant Xiaomi's screensaver launches, FlipClock seamlessly takes over using a fullscreen hardware-accelerated `TYPE_ACCESSIBILITY_OVERLAY`; pressing any remote key dismisses both FlipClock and the underlying Xiaomi screensaver.

Run these commands from your computer:

```bash
# 1. Enable FlipClock Accessibility Takeover (if another accessibility service is already active, join with ':' instead of overwriting)
adb shell settings put secure enabled_accessibility_services io.github.skeaner.flipclock.tv/.FlipClockAccessibilityService
adb shell settings put secure accessibility_enabled 1

# 2. Add to battery/background whitelist so Xiaomi TV does not kill it in standby
adb shell dumpsys deviceidle whitelist +io.github.skeaner.flipclock.tv

# 3. (Optional) Grant permission if you want to use the "Keep ADB Enabled" toggle
adb shell pm grant io.github.skeaner.flipclock.tv android.permission.WRITE_SECURE_SETTINGS
```

Open **FlipClock** on the TV:
- **Xiaomi TV Takeover Service** should display green **`Active · OK to Test`** — press OK to test the overlay and any-key wake immediately;
- If you have disabled Xiaomi's built-in screensaver, you can optionally set **Fallback Idle Timeout** to 3 / 5 / 10 / 15 / 30 minutes;
- If your Xiaomi TV disables ADB on standby, run step 3 above and enable **Keep ADB Enabled** (shows green **`On · Granted`**; off by default for LAN security).

> **Coexisting with third-party launchers (e.g. `aerial-tv`)**: If your launcher also uses an Accessibility Service, inspect existing entries first with `adb shell settings get secure enabled_accessibility_services` and append `:io.github.skeaner.flipclock.tv/.FlipClockAccessibilityService` rather than overwriting, and turn off the launcher's built-in screensaver.

#### Method B: Standard Android TV / Open TV Boxes (`DreamService`)

For Google TV, international Xiaomi TVs, or standard Android TV boxes where `DreamService` is supported:

```bash
# Enable system screensaver
adb shell settings put secure screensaver_enabled 1
adb shell settings put secure screensaver_activate_on_sleep 1

# Point screensaver component to FlipClockDreamService
adb shell settings put secure screensaver_components io.github.skeaner.flipclock.tv/.FlipClockDreamService

# Test immediately
adb shell am start -n com.android.systemui/.Somnambulator
```
*(If a device rejects `settings put`, try inserting `--user 0`, e.g. `adb shell settings put --user 0 secure ...`)*

### 4. Troubleshooting
- **Adjusting screensaver idle delay on Xiaomi TV**: Change the built-in screensaver timeout directly in Xiaomi TV's system settings (Method A follows it automatically).
- **Launching from third-party launchers (`aerial-tv`, Projectivy, etc.)**: `PreviewActivity` is exported for direct fullscreen launch; pass boolean extra `screensaver_mode=true` for any-key exit behavior.
- **Disable Accessibility Takeover**:
  ```bash
  adb shell settings delete secure enabled_accessibility_services
  ```
