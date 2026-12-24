# FlipClock Android TV / 小米电视屏保

[English](README.md) | 简体中文

基于原生 Kotlin + Android `DreamService` + 无障碍接管服务 + `Canvas` 实现的 FlipClock 电视屏保，完整移植桌面版（C/SDL2）的翻页卡片物理动画、顶部日期与星期显示及周期性防烧屏光波动画。

## 特性

- **1:1 视觉与动画复刻**：300ms `cos` 折叠翻页动画、圆角卡片与中线分割、低功耗空闲模式（静止时零无效渲染，动画期 60 FPS）。
- **轻量零依赖**：直接使用系统默认粗体无衬线字体，不引入 `Leanback` / `Compose` 等重型框架，兼容 **Android 5.0 (API 21) ～ Android 15 (API 35)**，正式签名 APK 体积不足 100 KB。
- **双模式屏保支持**：同时支持标准 Android TV `DreamService` 与**小米电视专属无障碍屏保接管模式**（解决国行小米电视屏蔽原生屏保接口的问题），并支持可选的「无操作兜底自动启动」与「保持 ADB 调试开启」。
- **防烧屏丝带光波**：完整移植桌面端 `320×180` 叠加混合（`ADD`）单色扭曲光波，支持自定义触发间隔与持续时长。
- **遥控器友好设置页**：打开 App 即可用电视遥控器方向键调整 12/24 小时制、显示秒数、顶部日期语言与格式、4 套暗色/护眼/复古配色主题、缩放比例与光波参数，右侧实时联动预览并内嵌可滚动 ADB 命令指引。

## 获取 APK

### 方式一：直接下载 GitHub Releases 签名包（推荐）

前往仓库 [Releases 页面](https://github.com/Skeaner/flipclock/releases) 下载 `flipclock-vX.Y.Z-android-tv.apk` 即可直接安装。

### 方式二：使用 Android Studio 或命令行本地打包

1. 使用 **Android Studio** 直接打开本目录：`android-tv/`。
2. 在 `android-tv/local.properties` 中配置签名密码（不会提交到 Git）：
   ```properties
   sign.Password=你的签名密码
   ```
3. 等待 Gradle 同步完成（工程已配置 `Gradle 9.1.0` + `AGP 9.0.1` + `compileSdk 35`）。
4. 打包安装版 APK：
   - **正式签名包**：菜单栏选择 `Build -> Generate App Bundles or APKs -> Generate APKs`（已启用代码混淆与资源压缩），输出位于 `app/build/outputs/apk/release/app-release.apk`。
   - 或在终端执行：
     ```powershell
     .\gradlew.bat assembleRelease
     ```

## GitHub Actions 自动签名发布配置

根目录的 [`.github/workflows/release.yml`](../.github/workflows/release.yml) 会在发版时自动同步编译并发布 `flipclock-vX.Y.Z-android-tv.apk`：

1. 在 GitHub 仓库进入 **Settings -> Secrets and variables -> Actions**，新增：
   - `ANDROID_SIGN_PASSWORD`（必填）：`sign.jks` 的 keystore / key 密码。构建时会临时生成 `android-tv/local.properties` 供 Gradle 读取，完成后自动删除。
   - `ANDROID_KEYSTORE_BASE64`（可选，推荐用于公开仓库）：将 `sign.jks` 转为 Base64 存入 Secret（PowerShell：`[Convert]::ToBase64String([IO.File]::ReadAllBytes("sign.jks"))`）。若配置了该 Secret，可将 `sign.jks` 从 Git 仓库移除并在 `.gitignore` 中忽略；未配置时则默认使用仓库内的 `android-tv/sign.jks`。
2. 触发 **Release** 工作流并输入版本号（例如 `2.11.0`）后，CI 会自动：
   - 将 `versionName` 写入输入的版本号，并将 `versionCode` 在当前值基础上自动 `+1`；
   - 运行单元测试、编译正式签名 APK 并使用 `apksigner` 校验签名；
   - 仅当所有平台构建均无错误时，自动提交更新后的 `android-tv/app/build.gradle.kts` 至当前分支，并在该新提交上打 `v<版本号>` Tag 后将 `flipclock-v<版本号>-android-tv.apk` 与 Windows / Linux 发布包一并上传至 GitHub Release。

## 小米电视安装与启用第三方屏保步骤

> 小米电视（PatchWall / MIUI TV / 澎湃 OS TV）在系统设置界面中隐藏了原生第三方屏保入口，安装 APK 后需通过 **ADB** 启用。

### 1. 开启小米电视 ADB 调试
1. 打开小米电视 **设置 -> 关于**，用遥控器连续点击 **产品型号** 多次，直到提示“已处于开发者模式”。
2. 返回进入 **账号与安全**，开启 **ADB 调试** 与 **安装未知来源的应用**。
3. 在 **设置 -> 网络信息** 中查看电视的局域网 IP（例如 `192.168.1.100`）。

### 2. 连接电视并安装 APK
```bash
adb connect 192.168.1.100:5555
adb install -r flipclock-vX.Y.Z-android-tv.apk
```
*(若为本地编译的 Release 包，路径为 `app/build/outputs/apk/release/app-release.apk`；后续升级请使用 `-r` 覆盖安装，无需重配无障碍服务与已授权限。首次连接请在电视屏幕弹窗上用遥控器选择“一律允许”)*

### 3. 启用 FlipClock 屏保

#### 方式 A：小米电视推荐方案（无障碍屏保接管，解决原生 `DreamService` 被屏蔽问题）

> 绝大多数国行小米电视（PatchWall / MIUI TV / 澎湃 OS TV）在系统底层关闭了 Android 原生 `DreamManagerService`，导致 `screensaver_components` 写入后也不会自动触发。请使用本 App 内置的 **小米电视无障碍屏保接管模式**：
> - **请保持小米自带屏保为开启状态（不要禁用 `com.mitv.screensaver`）**，让电视继续按系统设置判断空闲时长与视频播放状态（看剧/投屏绝不误弹）；
> - 当小米电视到点弹出自带屏保时，FlipClock 会在瞬间以全屏覆盖层接管显示；按遥控器任意键立即退出并同步关闭底层自带屏保。

在电脑终端执行以下命令即可启用：

```bash
# 1. 启用 FlipClock 无障碍屏保接管服务（若电视已有其他无障碍服务，请用冒号 : 拼接保留）
adb shell settings put secure enabled_accessibility_services io.github.skeaner.flipclock.tv/.FlipClockAccessibilityService
adb shell settings put secure accessibility_enabled 1

# 2. 加入系统省电/后台白名单，防止小米电视后台清理
adb shell dumpsys deviceidle whitelist +io.github.skeaner.flipclock.tv

# 3.（可选）若需开启“保持 ADB 调试开启”功能，额外执行一次授权
adb shell pm grant io.github.skeaner.flipclock.tv android.permission.WRITE_SECURE_SETTINGS
```

启用后，打开电视上的 **FlipClock 翻页时钟** 应用：
- 可在 **「小米电视接管服务状态」** 一栏看到绿色的 **`已激活 · 按确认键测试`**，直接按遥控器确认键即可立刻测试覆盖层效果与任意键唤醒；
- 如已禁用小米自带屏保，也可在设置页把 **「无操作兜底自动启动」** 设为 3 / 5 / 10 / 15 / 30 分钟；
- 如经常被小米电视待机自动关闭 ADB，可在执行上述第 3 条授权后，将设置页中的 **「保持 ADB 调试开启」** 设为开启（显示绿色 **`开启 · 已授权`** 后即生效，默认关闭以保障局域网安全）。

> **与 `aerial-tv` 等第三方桌面共存提示**：若电视同时使用同样依赖无障碍服务的第三方桌面（如 `aerial-tv`），请先查看现有值 `adb shell settings get secure enabled_accessibility_services`，再用冒号 `:` 将两个服务拼接后写入，切勿直接覆盖；并在第三方桌面内关闭其自带屏保。

#### 方式 B：原生 Android TV / 开放系统电视盒子（标准 `DreamService`）

如果你的设备支持标准 Android `DreamService`（如 Google TV、当贝盒子或海外版小米电视）：

```bash
# 启用系统屏保开关
adb shell settings put secure screensaver_enabled 1
adb shell settings put secure screensaver_activate_on_sleep 1

# 指定 FlipClock 的 DreamService 组件
adb shell settings put secure screensaver_components io.github.skeaner.flipclock.tv/.FlipClockDreamService

# 立即触发原生屏保测试
adb shell am start -n com.android.systemui/.Somnambulator
```
*(若部分机型提示权限或未生效，可在 `put` 后加上 `--user 0`，即 `adb shell settings put --user 0 secure ...`)*

### 4. 常见问题排查
- **修改小米电视等待进入屏保的时间**：直接在小米电视系统设置 → 通用/屏保设置中调整“进入屏保时间”即可（方式 A 会自动跟随电视设定）。
- **搭配第三方桌面（如 `aerial-tv` / 当贝桌面 / Projectivy / 简净桌面）**：`PreviewActivity` 已导出，支持直接启动全屏时钟；附加布尔参数 `screensaver_mode=true` 时支持按任意键退出。
- **关闭/恢复小米无障碍接管**：
  ```bash
  adb shell settings delete secure enabled_accessibility_services
  ```
