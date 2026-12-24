# FlipClock

[English](README.md) | 简体中文

基于 SDL2 开发的翻页时钟屏幕保护程序，Fork 自 [AlynxZhou/flipclock](https://github.com/AlynxZhou/flipclock)，在此基础上新增了**顶部日期与星期显示**、**内置 MiSans Semibold 免费可商用字体**、**定期防烧屏背景波浪效果**以及 **GitHub Actions 一键输入版本号多平台自动发版**。

![Screenshot](screenshot.png)

## 主要特性

- **经典翻页时钟屏保**：流畅的 60 FPS 翻页动画，支持多显示器全屏与窗口模式；静止时自动进入低功耗空闲模式，几乎不占用 CPU。
- **顶部日期与星期显示（无背景）**：在翻页卡片上方居中渲染清晰无背景的日期与星期，支持自定义格式（如 `yyyy-MM-dd EE`、`yyyy年MM月dd日 EEEE`）、缩放比例（`date_scale`）、中英文星期/月份（`date_lang`）与文字颜色。
- **内置免费可商用中文黑体**：默认字体采用 **MiSans Semibold（小米官方免费可商用字体）**，原生支持中文汉字与醒目清晰的数字显示，无需额外找字体即可直接显示中文日期与星期。
- **定期防烧屏丝绸光波**：每隔设定时间自动触发一条柔和的单色半透明丝绸光带，从左向右平缓掠过整个屏幕与翻页卡片表面并自然淡出，帮助刷新 OLED/LCD 像素、降低长期静止导致的烧屏风险；支持自定义触发间隔与持续时长。
- **独立静态 Windows 发布包**：同时提供 64 位（`x64`）与 32 位（`x86`）静态链接版本，无需额外 DLL 文件，也无需预先安装 VC++ 运行库，解压即用。
- **Android TV / 小米电视原生屏保**：[`android-tv/`](android-tv/README.zh-CN.md) 目录提供基于 Kotlin 的电视端原生 APK，1:1 还原翻页动画与防烧屏光波，内置遥控器友好设置页，同时支持标准 `DreamService`、小米电视无障碍屏保接管模式及可选的保持 ADB 开启功能。

## 安装与使用

### Windows（推荐 64 位，同时提供 32 位）

1. 前往 [Releases 页面](https://github.com/Skeaner/flipclock/releases) 下载对应架构的压缩包：
   - 64 位系统：`flipclock-vX.Y.Z-win-x64.zip`（绝大多数现代 Windows 电脑选这个）
   - 32 位系统：`flipclock-vX.Y.Z-win-x86.zip`
2. 将压缩包解压到固定目录（请保留目录内所有文件，不要单独把 `flipclock.scr` 移动到别处）。
3. 右键点击 `flipclock.scr` 选择 **安装** 即可在系统屏幕保护程序设置中启用；也可以直接双击 `flipclock.scr` 作为独立全屏时钟运行。

### Linux（x86_64）

前往 [Releases 页面](https://github.com/Skeaner/flipclock/releases) 下载 `flipclock-vX.Y.Z-linux-x86_64.tar.gz`，确保系统已安装 `SDL2` 和 `SDL2_ttf` 运行库，解压后执行：

```bash
./usr/bin/flipclock -f ./usr/share/fonts/flipclock.ttf
```

### Android TV / 小米电视

前往 [Releases 页面](https://github.com/Skeaner/flipclock/releases) 下载 `flipclock-vX.Y.Z-android-tv.apk`，安装及小米电视 ADB 启用第三方屏保的完整步骤请查看 [`android-tv/README.zh-CN.md`](android-tv/README.zh-CN.md)。

## 快捷键说明

手动双击运行（非系统屏保触发）时支持以下快捷键：

| 按键 | 功能 |
| :--- | :--- |
| `Esc` / `q` | 退出程序 |
| `t` | 切换 12 小时制（AM/PM）/ 24 小时制 |
| `s` | 显示 / 隐藏秒数卡片 |
| `d` | 显示 / 隐藏顶部日期与星期 |
| `w` | 立即预览 / 停止一次防烧屏丝绸光波 |
| `f` | 切换全屏 / 窗口模式 |

## 配置文件说明

- **Windows**：编辑 `flipclock.scr` 同目录下的 `flipclock.conf`。
- **Linux**：按顺序查找 `$XDG_CONFIG_HOME/flipclock.conf` -> `$HOME/.config/flipclock.conf` -> `/etc/flipclock.conf`（或构建时指定的 `sysconfdir`）。

> **提示**：如果你在 `date_format` 中写入中文字符（例如 `yyyy年MM月dd日 EEEE`），请务必使用 **UTF-8** 编码保存 `flipclock.conf`（Windows 10/11 记事本默认即为 UTF-8）。

### 配置项一览

| 配置项 | 默认值 | 说明 |
| :--- | :--- | :--- |
| `ampm` | `false` | 设为 `true` 启用 12 小时制并显示 AM/PM。 |
| `full` | `true` | 设为 `false` 默认窗口启动（作为 Windows 屏保启动时强制全屏）。 |
| `show_second` | `false` | 设为 `true` 显示秒数翻页卡片。 |
| `font` | `flipclock.ttf` | 自定义 `.ttf`/`.otf` 字体文件路径（时钟卡片与顶部日期共用）。 |
| `text_scale` | `1.0` | 翻页卡片内数字缩放比例（在卡片缩放基础上再次缩放）。 |
| `card_scale` | `1.0` | 翻页卡片整体缩放比例（会同步缩放数字）。 |
| `text_color` | `#d0d0d0ff` | 文字颜色，格式为 `#rrggbb` 或 `#rrggbbaa`。 |
| `box_color` | `#202020ff` | 翻页圆角卡片背景颜色。 |
| `background_color` | `#000000ff` | 屏幕背景颜色。 |
| `show_date` | `true` | 是否在时钟顶部显示日期与星期，设为 `false` 可关闭。 |
| `date_format` | `yyyy-MM-dd EE` | 顶部日期格式字符串（支持的占位符见下表）。 |
| `date_scale` | `1.0` | 顶部日期文字缩放比例。 |
| `date_lang` | `en` | 星期与月份语言：`en`（英文，默认）或 `zh`（中文）。 |
| `date_color` | *（默认跟随 `text_color`）* | 单独设置顶部日期颜色（`#rrggbb[aa]`）。 |
| `wave_interval` | `300` | 防烧屏丝绸光波触发间隔（单位：秒，默认 300 秒即每 5 分钟一次；设为 `0` 可关闭自动触发）。 |
| `wave_duration` | `8` | 每次丝绸光波扫屏持续时长（单位：秒，默认 `8` 秒，最小为 `2`）。 |

### 日期格式占位符

| 占位符 | 含义 | `date_lang = en`（默认） | `date_lang = zh` |
| :--- | :--- | :--- | :--- |
| `yyyy` / `yy` | 4 位 / 2 位年份 | `2026` / `26` | `2026` / `26` |
| `MMMM` / `MMM` | 完整 / 缩写月份 | `December` / `Dec` | `十二月` / `12月` |
| `MM` / `M` | 补零 / 不补零月份 | `12` / `05` / `5` | `12` / `05` / `5` |
| `dd` / `d` | 补零 / 不补零日期 | `22` / `03` / `3` | `22` / `03` / `3` |
| `EEEE` | 完整星期 | `Tuesday` | `星期二` |
| `E` / `EE` / `EEE` | 缩写星期 | `Tue` | `周二` |
| `'...'` | 原样输出字面量 | `'Week'` -> `Week` | `'第'` -> `第` |

常见配置示例：
- 英文简写（默认）：`date_format = yyyy-MM-dd EE` + `date_lang = en` -> `2026-12-22 Tue`
- 英文完整：`date_format = EEEE, MMMM d, yyyy` + `date_lang = en` -> `Tuesday, December 22, 2026`
- 中文日期与星期：`date_format = yyyy年MM月dd日 EEEE` + `date_lang = zh` -> `2026年12月22日 星期二`
- 中文简写：`date_format = yyyy-MM-dd EE` + `date_lang = zh` -> `2026-12-22 周二`

### 命令行参数

Linux/macOS 使用 `-` 前缀，Windows 使用 `/` 前缀（如 `flipclock.scr /w /3 /d "yyyy/MM/dd EEEE"`）：

- `-h`：显示帮助信息并退出。
- `-v`：显示版本号并退出。
- `-w`：窗口模式运行。
- `-3`：显示秒数卡片。
- `-t <12|24>`：指定 12 小时制或 24 小时制。
- `-f <font>`：指定自定义字体路径。
- `-d <format>`：指定顶部日期格式。
- `/s`、`/c`、`/p <HWND>`：Windows 屏幕保护程序标准参数。

## 从源码编译

### Linux

```bash
# 安装 C 编译器、meson、ninja、SDL2 与 SDL2_ttf 开发包
meson setup build --prefix=/usr --buildtype=release
meson compile -C build
./build/flipclock -f ./dists/flipclock.ttf
# 如需安装到系统目录：
sudo meson install -C build
```

Wayland 桌面环境下可设置环境变量 `SDL_VIDEODRIVER=wayland`。

### Windows（MSVC + vcpkg 静态编译）

1. 安装 Visual Studio 2022（勾选 C++ 桌面开发）、Python、Meson、Ninja、`pkgconf` 与 `vcpkg`。
2. 使用 `vcpkg` 安装静态依赖（64 位用 `x64-windows-static`，32 位用 `x86-windows-static`）：
   ```powershell
   vcpkg install sdl2:x64-windows-static sdl2-ttf:x64-windows-static
   ```
3. 打开 **x64 Native Tools Command Prompt for VS 2022**（32 位则打开 **x86** 版本），将 `PKG_CONFIG_PATH` 指向 `<vcpkg>/installed/x64-windows-static/lib/pkgconfig`，然后执行：
   ```powershell
   meson setup build --prefix=D:/flipclock-prefix --buildtype=release -Ddefault_library=static -Db_vscrt=mt
   meson compile -C build
   meson install -C build
   ```
4. 编译产物位于 `D:/flipclock-prefix/flipclock/` 目录下。

## 使用 GitHub Actions 一键打 Tag 发布

仓库内置了 [`.github/workflows/release.yml`](.github/workflows/release.yml) 自动化发布工作流：

1. 先在仓库 **Settings -> Secrets and variables -> Actions** 中配置 Android 签名密钥：
   - `ANDROID_SIGN_PASSWORD` *（必填）*：签名密码，CI 构建时会自动写入临时的 `android-tv/local.properties`（`sign.Password`），构建后立即清理。
   - `ANDROID_KEYSTORE_BASE64` *（可选）*：`sign.jks` 的 Base64 编码内容；若未配置，工作流会回退使用仓库内的 `android-tv/sign.jks`。
2. 在 GitHub 仓库顶部进入 **Actions** 页面，左侧选择 **Release**。
3. 点击 **Run workflow**，输入版本号（例如 `2.11.0` 或 `v2.11.0`），可按需勾选是否为预发布（Prerelease）。
4. 工作流会自动校验版本号，将输入的版本号写入 Android 的 `versionName` 并将 `versionCode` 自动 `+1`；随后并行构建 **Windows 64 位**、**Windows 32 位**、**Linux x86_64** 与 **Android TV 签名 APK** 四个发布包，**仅在全部构建与校验通过后**，自动将更新后的 `android-tv/app/build.gradle.kts` 提交回当前分支，在该新提交上打 `v<版本号>` 标签并发布 GitHub Release（附带 `SHA256SUMS.txt`）。

## 致谢与开源协议

- 原项目：[AlynxZhou/flipclock](https://github.com/AlynxZhou/flipclock)
- 内置字体：**MiSans Semibold**（[MiSans 字体知识产权许可协议](https://hyperos.mi.com/font/zh/)）
- 项目协议：[Apache-2.0](./LICENSE)
