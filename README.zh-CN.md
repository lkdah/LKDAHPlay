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
- CarPlay 画面上有一块小的行驶浮层，显示车速、档位、油量、四轮胎压，以及开门、低胎压、低油量提醒。
- 360 在 R 档、转向灯或近距离雷达触发后，条件结束会回到刚才的 CarPlay 或本应用界面。工具箱里原有的唤醒开关还在。
- P 档开门时会做离车检查：车窗、天窗、引擎盖、后备箱、油箱盖、胎压和能读到的灯光。只提醒，不写车窗或门锁。
- 空调页增加了分区温度、内外循环、出风模式、自动空调、AC MAX 和主驾座椅通风。第三方写入尚未在车上确认。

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

## 在线更新

第一次装上带在线更新的版本后，以后可以在 GitHub 上传新安装包，再到车机 **设置 → 关于 → 检查更新**。车机需要能上网，例如连手机热点。

推荐做法：

1. 把 `mobile/build.gradle.kts` 里的 `versionCode` 加 1。车上用这个数字判断新旧。
2. 打出 APK，文件名用 `LKDAHPlay.apk`。签名必须和车上已装的包相同。
3. 打开仓库 [Releases](https://github.com/lkdah/LKDAHPlay/releases)，新建 Release。标签写成新的 `versionCode`，例如 `3`。
4. 上传 `LKDAHPlay.apk`。如果标签不是纯数字，再上传一份 `update.json`：

```json
{
  "versionCode": 3,
  "versionName": "0.1.2-cs11",
  "apkUrl": "https://github.com/lkdah/LKDAHPlay/releases/download/3/LKDAHPlay.apk",
  "notes": "这次改了什么"
}
```

也可以不建 Release，只把同样内容的 `update/latest.json` 提交到 `main`，并把 APK 放到 GitHub Release 或其它 GitHub 下载地址。应用只从 GitHub 下载，下载后仍要在系统安装界面确认。

## 来源

GPL-3.0。基于 [DiPlay](https://github.com/shihabal3amri/DiPlay)，CS11 / Android 4.4 适配参考了 [Jones119/LKplay](https://github.com/Jones119/LKplay)。上游声明保留在 `docs/THIRD_PARTY_NOTICES.md`。
