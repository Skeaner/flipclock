# FlipClock

English | [简体中文](README.zh-CN.md)

A flip clock screensaver powered by SDL2, forked from [AlynxZhou/flipclock](https://github.com/AlynxZhou/flipclock) with enhanced date display, built-in Chinese Heiti font support, periodic anti-burn-in background wave animation, and automated multi-platform GitHub Actions releases.

![Screenshot](screenshot.png)

## Features

- **Classic Flip Clock Screensaver**: Smooth 60 FPS flip animation with multi-monitor fullscreen and windowed modes, plus low-CPU idle mode when nothing is animating.
- **Top Date & Weekday Display (No Background)**: Clean, background-free UTF-8 date and weekday display centered above the clock cards, with configurable format (`yyyy-MM-dd EE`, `yyyy/MM/dd EEEE`, etc.), scale (`date_scale`), language (`en` / `zh`), and color.
- **Built-in Chinese Sans-Serif Font**: Bundles **MiSans Semibold** (free for personal & commercial use under the MiSans Font Intellectual Property License), supporting crisp bold clock digits alongside English and Simplified Chinese date formats out of the box.
- **Anti-Burn-In Light Wave**: Periodically sweeps a subtle, monochrome twisted silk light ribbon across the screen (including over the clock cards) to exercise pixels and help reduce OLED/LCD burn-in, with configurable interval and duration.
- **Self-Contained Windows Builds**: Statically linked 64-bit (`x64`) and 32-bit (`x86`) Windows screensaver packages with zero external DLL or VC++ runtime dependencies.
- **Android TV / Xiaomi TV Screensaver**: Native Kotlin APK under [`android-tv/`](android-tv/README.md) with 1:1 flip animation, anti-burn-in light wave, D-Pad remote settings UI, standard `DreamService` + Xiaomi TV Accessibility takeover mode, and optional ADB keep-alive.

## Installation

### Windows (64-bit / 32-bit)

1. Download `flipclock-vX.Y.Z-win-x64.zip` (recommended for 64-bit Windows) or `flipclock-vX.Y.Z-win-x86.zip` (for 32-bit Windows) from the [Releases page](https://github.com/Skeaner/flipclock/releases).
2. Extract the archive to a permanent folder (keep all files together — do not move `flipclock.scr` out alone).
3. Right-click `flipclock.scr` and select **Install** to set it as your Windows screensaver, or double-click `flipclock.scr` to run it directly.

### Linux (x86_64)

Download `flipclock-vX.Y.Z-linux-x86_64.tar.gz` from the [Releases page](https://github.com/Skeaner/flipclock/releases), ensure `SDL2` and `SDL2_ttf` runtime libraries are installed, extract, and run:

```bash
./usr/bin/flipclock -f ./usr/share/fonts/flipclock.ttf
```

### Android TV / Xiaomi TV

Download `flipclock-vX.Y.Z-android-tv.apk` from the [Releases page](https://github.com/Skeaner/flipclock/releases) and follow the installation & Xiaomi TV ADB activation guide in [`android-tv/README.md`](android-tv/README.md).

## Keyboard Shortcuts

When running directly (not triggered as a Windows screensaver):

| Key | Action |
| :--- | :--- |
| `Esc` / `q` | Quit |
| `t` | Toggle 12-hour (AM/PM) / 24-hour format |
| `s` | Toggle seconds card |
| `d` | Toggle top date & weekday display |
| `w` | Preview / stop anti-burn-in light wave immediately |
| `f` | Toggle fullscreen / windowed mode |

## Configuration

- **Windows**: Edit `flipclock.conf` in the same folder as `flipclock.scr`.
- **Linux**: Reads `$XDG_CONFIG_HOME/flipclock.conf`, then `$HOME/.config/flipclock.conf`, then `/etc/flipclock.conf` (or `sysconfdir`).

> **Tip**: If you put Chinese characters inside `date_format` (e.g. `yyyy年MM月dd日 EEEE`), save `flipclock.conf` with **UTF-8** encoding.

### Configuration Options

| Option | Default | Description |
| :--- | :--- | :--- |
| `ampm` | `false` | Set `true` for 12-hour format with AM/PM indicator. |
| `full` | `true` | Set `false` to start in windowed mode (ignored when launched as a Windows screensaver). |
| `show_second` | `false` | Set `true` to show the seconds flip card. |
| `font` | `flipclock.ttf` | Custom `.ttf`/`.otf` font path (shared by clock cards and date text). |
| `text_scale` | `1.0` | Scale factor for card digits relative to card size. |
| `card_scale` | `1.0` | Scale factor for flip cards (also scales digits). |
| `text_color` | `#d0d0d0ff` | Text color in `#rrggbb` or `#rrggbbaa` hex format. |
| `box_color` | `#202020ff` | Flip card background color. |
| `background_color` | `#000000ff` | Screen background color. |
| `show_date` | `true` | Set `false` to hide the top date & weekday display. |
| `date_format` | `yyyy-MM-dd EE` | Date format pattern (see token table below). |
| `date_scale` | `1.0` | Scale factor for the top date text size. |
| `date_lang` | `en` | Language for weekday & month names: `en` (English) or `zh` (Chinese). |
| `date_color` | *(follows `text_color`)* | Override date text color in `#rrggbb[aa]` format. |
| `wave_interval` | `300` | Interval in seconds between anti-burn-in light wave sweeps (`0` disables automatic sweeps). |
| `wave_duration` | `8` | Duration in seconds of each light wave sweep (minimum `2`). |

### Date Format Tokens

| Token | Meaning | `date_lang = en` | `date_lang = zh` |
| :--- | :--- | :--- | :--- |
| `yyyy` / `yy` | 4-digit / 2-digit year | `2026` / `26` | `2026` / `26` |
| `MMMM` / `MMM` | Full / abbreviated month | `December` / `Dec` | `十二月` / `12月` |
| `MM` / `M` | Zero-padded / unpadded month | `12` / `05` / `5` | `12` / `05` / `5` |
| `dd` / `d` | Zero-padded / unpadded day | `22` / `03` / `3` | `22` / `03` / `3` |
| `EEEE` | Full weekday name | `Tuesday` | `星期二` |
| `E` / `EE` / `EEE` | Abbreviated weekday name | `Tue` | `周二` |
| `'...'` | Escaped literal text | `'Week'` -> `Week` | `'第'` -> `第` |

Examples:
- `date_format = yyyy-MM-dd EE` (`date_lang = en`) -> `2026-12-22 Tue`
- `date_format = EEEE, MMMM d, yyyy` (`date_lang = en`) -> `Tuesday, December 22, 2026`
- `date_format = yyyy年MM月dd日 EEEE` (`date_lang = zh`) -> `2026年12月22日 星期二`

### Command-Line Options

Use `-` on Linux/macOS and `/` on Windows (e.g. `flipclock.scr /w /3 /d "yyyy/MM/dd EEEE"`):

- `-h`: Show help and exit.
- `-v`: Show version and exit.
- `-w`: Run in windowed mode.
- `-3`: Show seconds card.
- `-t <12|24>`: Use 12-hour or 24-hour clock format.
- `-f <font>`: Load a custom font file.
- `-d <format>`: Set custom top date format string.
- `/s`, `/c`, `/p <HWND>`: Windows screensaver standard arguments.

## Build From Source

### Linux

```bash
# Install C compiler, meson, ninja, SDL2, and SDL2_ttf development packages
meson setup build --prefix=/usr --buildtype=release
meson compile -C build
./build/flipclock -f ./dists/flipclock.ttf
# Optional system-wide install:
sudo meson install -C build
```

If running on Wayland, you can set `SDL_VIDEODRIVER=wayland`.

### Windows (MSVC + vcpkg Static Build)

1. Install Visual Studio 2022 (C++ Desktop workload), Python, Meson, Ninja, `pkgconf`, and `vcpkg`.
2. Install static dependencies via `vcpkg` (`x64-windows-static` for 64-bit, or `x86-windows-static` for 32-bit):
   ```powershell
   vcpkg install sdl2:x64-windows-static sdl2-ttf:x64-windows-static
   ```
3. Open **x64 Native Tools Command Prompt for VS 2022** (or **x86 Native Tools Command Prompt** for 32-bit), set `PKG_CONFIG_PATH` to `<vcpkg>/installed/x64-windows-static/lib/pkgconfig`, and build:
   ```powershell
   meson setup build --prefix=D:/flipclock-prefix --buildtype=release -Ddefault_library=static -Db_vscrt=mt
   meson compile -C build
   meson install -C build
   ```
4. Find `flipclock.scr` and accompanying files under `D:/flipclock-prefix/flipclock/`.

## Automated Release via GitHub Actions

This repository includes [`.github/workflows/release.yml`](.github/workflows/release.yml) for one-click versioned releases:

1. Configure repository secrets under **Settings -> Secrets and variables -> Actions**:
   - `ANDROID_SIGN_PASSWORD` *(required)*: Signing password written to a temporary `android-tv/local.properties` (`sign.Password`) during CI.
   - `ANDROID_KEYSTORE_BASE64` *(optional)*: Base64-encoded `sign.jks` keystore; if omitted, the workflow falls back to `android-tv/sign.jks` in the repository.
2. Go to the **Actions** tab on GitHub and select **Release**.
3. Click **Run workflow**, enter the version number (e.g. `2.11.0` or `v2.11.0`), and optionally check **Mark as prerelease**.
4. The workflow validates the version, sets the Android `versionName` to the release version and increments `versionCode` by `+1`, builds **Windows x64**, **Windows x86**, **Linux x86_64**, and **Android TV APK** in parallel, verifies the Windows static linkage and APK signature, and **only after all builds succeed**, commits the updated `android-tv/app/build.gradle.kts` back to the branch, tags that new commit as `v<version>`, and publishes a GitHub Release with all four packages and `SHA256SUMS.txt` attached.

## Credits & License

- Original project: [AlynxZhou/flipclock](https://github.com/AlynxZhou/flipclock)
- Bundled font: **MiSans Semibold** ([MiSans Font License](https://hyperos.mi.com/font/en/))
- Project license: [Apache-2.0](./LICENSE)
