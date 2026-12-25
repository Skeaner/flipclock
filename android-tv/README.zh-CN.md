# FlipClock Android TV / 小米电视屏保

[English](README.md) | 简体中文

基于原生 Kotlin + Android `DreamService` + 无障碍接管服务 + `Canvas` 实现的 FlipClock 电视屏保，完整移植桌面版（C/SDL2）的翻页卡片物理动画、顶部日期与星期显示及周期性防烧屏光波动画。

## 特性

- **1:1 视觉与动画复刻**：300ms `cos` 折叠翻页动画、圆角卡片与中线分割、低功耗空闲模式（静止时零无效渲染，动画期 60 FPS）。
- **轻量零依赖**：直接使用系统默认粗体无衬线字体，不引入 `Leanback` / `Compose` 等重型框架，兼容 **Android 5.0 (API 21) ～ Android 15 (API 35)**，正式签名 APK 体积不足 100 KB。
- **双模式屏保与息屏自愈复活**：同时支持标准 Android TV `DreamService` 与**小米电视专属无障碍屏保接管模式**，内置参考 `aerial-tv` 的四层防掉线自愈架构（`NotificationListenerService` + `SyncAdapter` 息屏复活、`excludeFromRecents` 防误划、安全冒号追加不覆盖小爱同学），并支持可选的「无操作兜底自动启动」与「保持 ADB 调试开启」。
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

#### 方式 A：小米电视推荐方案（无障碍屏保接管 + 息屏自愈复活）

> 绝大多数国行小米电视（PatchWall / MIUI TV / 澎湃 OS TV）不仅关闭了原生 `DreamManagerService`，还会**在息屏待机时对第三方 App 执行 `force-stop`**（导致 Android 清空其无障碍配置）。本应用参考 `aerial-tv` 内置了四层防掉线自愈机制：
> - **请保持小米自带屏保为开启状态（不要禁用 `com.mitv.screensaver`）**，让电视继续按系统设置判断空闲时长与视频播放状态（看剧/投屏绝不误弹）；
> - **`NotificationListenerService`（`FlipClockRevivalListener`）+ `SyncAdapter`（`RevivalSyncService`）双保险复活**：不受小米息屏 `force-stop` 清除影响（同时兼容 `ro.config.low_ram=true` 禁用通知监听的低内存机型），唤醒或系统改动设置后自动以冒号 `:` **安全追加**回 `enabled_accessibility_services`，**完整保留小爱同学、K 歌服务和 `aerial-tv`**；
> - **`excludeFromRecents="true"`**：避免出现在最近任务卡片中被误划导致 `force-stop`。

在电脑终端执行以下 3 条一次性授权命令：

```bash
# 1. 允许 FlipClock 安全自愈无障碍列表（同时也是“保持 ADB 调试开启”所需权限）
adb shell pm grant io.github.skeaner.flipclock.tv android.permission.WRITE_SECURE_SETTINGS

# 2. 允许伴生通知监听服务在息屏 force-stop 后自动复活 FlipClock（不读取任何通知内容）
adb shell cmd notification allow_listener io.github.skeaner.flipclock.tv/.FlipClockRevivalListener

# 3. 加入系统省电/后台白名单
adb shell dumpsys deviceidle whitelist +io.github.skeaner.flipclock.tv
```

执行完上述 3 条命令后，**只需在电视上打开一次 FlipClock 翻页时钟**，应用就会自动把自己安全追加进 `enabled_accessibility_services`（绝不覆盖小爱同学）并注册 `SyncAdapter` 兜底账户：
- 可在 **「小米电视接管服务状态」** 一栏看到绿色的 **`已激活（含复活守护）· 确认键测试`**，直接按确认键即可立刻测试覆盖层效果与任意键唤醒；
- 如已禁用小米自带屏保，也可在设置页把 **「无操作兜底自动启动」** 设为 3 / 5 / 10 / 15 / 30 分钟；
- 如经常被小米电视待机自动关闭 ADB，可直接将设置页中的 **「保持 ADB 调试开启」** 设为开启（显示绿色 **`开启 · 已授权`** 后即生效，默认关闭以保障局域网安全）。

> **与 `aerial-tv` 桌面共存提示**：FlipClock 与 `aerial-tv` 均采用「保留已有服务 + 冒号追加」策略，不会互相覆盖，只需在 `aerial-tv` 内关闭其自带屏保即可完美共存。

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
- **临时关闭接管（不卸载应用）**：在 FlipClock 设置页把 **「自动接管小米自带屏保」**（以及按需关闭 **「保持 ADB 调试开启」**）设为关闭即可，复活守护将不再自动重新启用。

### 5. 卸载与还原步骤

如需彻底卸载 FlipClock 并清理所有 ADB 授权与系统配置（同时**不影响小爱同学、K 歌服务或 `aerial-tv`**），按顺序执行：

```bash
# 1. 取消伴生通知监听服务（息屏复活守护）授权
adb shell cmd notification disallow_listener io.github.skeaner.flipclock.tv/.FlipClockRevivalListener

# 2. 移出系统省电/后台白名单
adb shell dumpsys deviceidle whitelist -io.github.skeaner.flipclock.tv

# 3.（仅在使用过方式 B / DreamService 时执行）还原系统默认屏保组件
adb shell settings delete secure screensaver_components

# 4. 卸载 FlipClock
#    卸载会自动撤销 WRITE_SECURE_SETTINGS 授权、清理 RevivalSync 同步账户，
#    并由系统自动将 FlipClock 从 enabled_accessibility_services 中移除（保留小爱同学与其他服务）
adb uninstall io.github.skeaner.flipclock.tv
```

> **注意**：请**不要**直接执行 `adb shell settings delete secure enabled_accessibility_services`，否则会把小米电视自带的小爱同学（`com.xiaomi.voicecontrol`）或 `aerial-tv` 的无障碍服务一并清掉。

可选检查与善后：
```bash
# 确认列表中已无 FlipClock 且小爱同学等系统服务完好
adb shell settings get secure enabled_accessibility_services

# 若此前手动停用过小米自带屏保，可执行以下命令恢复：
adb shell pm enable com.mitv.screensaver
```
*(如后续不再需要调试，可在小米电视 **设置 -> 账号与安全** 中手动关闭 **ADB 调试**。)*
