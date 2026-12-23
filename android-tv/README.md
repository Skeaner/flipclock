# FlipClock Android TV / 小米电视屏保

基于原生 Kotlin + Android `DreamService` + `Canvas` 实现的 FlipClock 电视屏保，完整移植桌面版（C/SDL2）的翻页卡片物理动画、顶部日期与星期显示及周期性防烧屏光波动画。

## 特性

- **1:1 视觉与动画复刻**：300ms `cos` 折叠翻页动画、圆角卡片与中线分割、低功耗空闲模式（静止时零无效渲染，动画期 60 FPS）。
- **轻量零依赖**：直接使用系统默认粗体无衬线字体，不引入 `Leanback` / `Compose` 等重型框架，兼容 **Android 5.0 (API 21) ～ Android 15 (API 35)**，APK 体积小巧。
- **防烧屏丝带光波**：完整移植桌面端 `320×180` 叠加混合（`ADD`）单色扭曲光波，支持自定义触发间隔与持续时长。
- **遥控器友好设置页**：打开 App 即可用电视遥控器方向键调整 12/24 小时制、显示秒数、顶部日期语言与格式、4 套暗色/护眼/复古配色主题、缩放比例与光波参数，右侧实时联动预览。

## 使用 Android Studio 打包 APK

1. 使用 **Android Studio** 直接打开本目录：`android-tv/`。
2. 等待 Gradle 同步完成（工程已配置 `Gradle 9.1.0` + `AGP 9.0.1` + `compileSdk 35`）。
3. 打包安装版 APK：
   - **测试包**：菜单栏选择 `Build -> Build App Bundle(s) / APK(s) -> Build APK(s)`，输出位于 `app/build/outputs/apk/debug/app-debug.apk`。
   - **正式签名包**：菜单栏选择 `Build -> Generate App Bundles or APKs -> Generate APKs`（已启用代码混淆与资源压缩）。
4. 或在终端执行：
   ```powershell
   .\gradlew.bat assembleDebug
   ```

## 小米电视安装与启用第三方屏保步骤

> 小米电视（PatchWall / MIUI TV / 澎湃 OS TV）在系统设置界面中隐藏了原生第三方屏保入口，安装 APK 后需通过 **ADB** 指定系统屏保组件。

### 1. 开启小米电视 ADB 调试
1. 打开小米电视 **设置 -> 关于**，用遥控器连续点击 **产品型号** 多次，直到提示“已处于开发者模式”。
2. 返回进入 **账号与安全**，开启 **ADB 调试** 与 **安装未知来源的应用**。
3. 在 **设置 -> 网络信息** 中查看电视的局域网 IP（例如 `192.168.1.100`）。

### 2. 连接电视并安装 APK
```bash
adb connect 192.168.1.100:5555
adb install app/build/outputs/apk/debug/app-debug.apk
```
*(首次连接请在电视屏幕弹窗上用遥控器选择“一律允许”)*

### 3. 设置 FlipClock 为系统屏保
```bash
# 启用系统屏保开关
adb shell settings put secure screensaver_enabled 1
adb shell settings put secure screensaver_activate_on_sleep 1

# 指定 FlipClock 的 DreamService 组件
adb shell settings put secure screensaver_components io.github.skeaner.flipclock.tv/.FlipClockDreamService

# 验证是否写入成功
adb shell settings get secure screensaver_components
```
*(若部分新机型提示权限或未生效，可在 `put` 后加上 `--user 0`，即 `adb shell settings put --user 0 secure ...`)*

### 4. 立即触发测试
```bash
adb shell am start -n com.android.systemui/.Somnambulator
```
屏保运行期间按遥控器**任意按键**即可唤醒退出；在电视应用列表中打开 **FlipClock 翻页时钟** 图标可随时修改设置或进行全屏预览。

### 5. 小米电视常见问题排查
- **被自带“小米画报/艺术画报”抢占**：先在电视设置中关闭自带画报/屏保；若仍被强行拉起，可先通过 `adb shell pm list packages | findstr screen` 查找自带屏保包名（常见如 `com.mitv.screensaver`）再按需停用，切勿误停用桌面包。
- **修改等待进入屏保的时间**（例如 5 分钟 = `300000` 毫秒）：
  ```bash
  adb shell settings put system screen_off_timeout 300000
  ```
- **恢复默认**：在电视设置中重新选择系统自带屏保，或使用 `adb shell settings delete secure screensaver_components`。
