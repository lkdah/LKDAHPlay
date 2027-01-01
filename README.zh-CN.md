# LKDAHPlay

LKDAHPlay 是给 2019 款领克 03 CS11 车机用的 CarPlay 接收端。

这台车机是亿咖通 GKUI，系统 Android 4.4.3（API 19），Dalvik，32 位 ARMv7。本仓库按这台车机适配：`minSdk 19`、`targetSdk 19`、只打包 `armeabi-v7a`，并打开 core library desugaring 和 multidex。

公开源码不包含 Apple 配件认证文件。源码构建出的安装包可以装上车机并打开。要完成 CarPlay 认证，需要在构建时通过 `DIPLAY_AUTH_ASSETS_DIR` 提供本地认证文件。

## 这台车机上已经核对过的事实

- 屏幕 1280×720，密度 160。应用可用区域大约是 1280×650。
- 方向盘媒体键是 `KEYCODE_MEDIA_PLAY_PAUSE`、`KEYCODE_MEDIA_PREVIOUS`、`KEYCODE_MEDIA_NEXT`。
- 仪表卡片走 `com.ecarx.xui.adaptapi.diminteraction.DimInteraction`。
- 媒体中心类在 `/system/app/XSFMediaCenter.apk`。
- 这套固件没有 `com.ecarx.xui.adaptapi.car.Car`。工具箱在本应用内提供按键改写、360 唤醒、驾驶模式、ESC 和转向力。车况和控车只走车上的真实接口。

## 构建

需要 JDK 21、Android SDK platform 37、build-tools 36、NDK 25.2.9519653、CMake 3.22.1。

```powershell
$env:JAVA_HOME='C:\dev\android\jdk-21'
$env:ANDROID_HOME='C:\dev\android\sdk'
.\gradlew.bat :mobile:assembleDebug
```

调试包路径：`mobile\build\outputs\apk\debug\mobile-debug.apk`。

要打出能完成 CarPlay 认证的车机测试包：

```powershell
$env:DIPLAY_AUTH_ASSETS_DIR='C:\path\to\auth-assets'
.\gradlew.bat :mobile:assembleStandaloneDebug
```

`DIPLAY_AUTH_ASSETS_DIR` 目录里要有 `offline-mfi\identity.pk8` 和 `offline-mfi\certificate.p7b`。这两个文件不要提交到仓库。

## 测试

```powershell
.\gradlew.bat :shared:testDebugUnitTest :common:testDebugUnitTest :mobile:lintDebug
```

## 安装

CS11 可以安装第三方 APK。把安装包拷到 FAT32 格式的 U 盘，在车机上安装。测试时请停车。

包名：`com.lkdah.lkdahplay`。

## 来源

GPL-3.0。基于 [DiPlay](https://github.com/shihabal3amri/DiPlay)，CS11 / Android 4.4 适配参考了 [Jones119/LKplay](https://github.com/Jones119/LKplay)。上游声明保留在 `docs/THIRD_PARTY_NOTICES.md`。
