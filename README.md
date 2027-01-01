# LKDAHPlay

LKDAHPlay is a CarPlay receiver for the 2019 Lynk & Co 03 CS11 head unit.

That unit is ECARX/GKUI, Android 4.4.3 (API 19), Dalvik, 32-bit ARMv7. This tree is the CS11 port: `minSdk 19`, `targetSdk 19`, `armeabi-v7a`, core library desugaring and multidex.

The public source tree does not include Apple accessory identity files. A source build installs and opens on the head unit. Completing CarPlay authentication needs a local identity supplied through `DIPLAY_AUTH_ASSETS_DIR`.

## Head unit facts used by this port

- Screen: 1280×720, density 160. The usable app area is about 1280×650.
- Steering-wheel media keys arrive as `KEYCODE_MEDIA_PLAY_PAUSE`, `KEYCODE_MEDIA_PREVIOUS` and `KEYCODE_MEDIA_NEXT`.
- Cluster cards use `com.ecarx.xui.adaptapi.diminteraction.DimInteraction`.
- Media-center classes live in `/system/app/XSFMediaCenter.apk`.
- This firmware has no `com.ecarx.xui.adaptapi.car.Car`. The vehicle page reads HVAC, tyre pressure, speed, fuel, mileage, doors and locks, and can try HVAC writes. Windows and locks stay read-only. The toolbox can remap steering-wheel keys inside this app.

## Build

JDK 21, Android SDK platform 37, build-tools 36, NDK 25.2.9519653, CMake 3.22.1.

```powershell
$env:JAVA_HOME='C:\dev\android\jdk-21'
$env:ANDROID_HOME='C:\dev\android\sdk'
.\gradlew.bat :mobile:assembleDebug
```

The debug APK is `mobile\build\outputs\apk\debug\mobile-debug.apk`.

For a car-test APK that can finish CarPlay authentication:

```powershell
$env:DIPLAY_AUTH_ASSETS_DIR='C:\path\to\auth-assets'
.\gradlew.bat :mobile:assembleStandaloneDebug
```

`DIPLAY_AUTH_ASSETS_DIR` must contain `offline-mfi\identity.pk8` and `offline-mfi\certificate.p7b`. Do not commit those files.

## Tests

```powershell
.\gradlew.bat :shared:testDebugUnitTest :common:testDebugUnitTest :mobile:lintDebug
```

## Install

The CS11 accepts third-party APKs. Copy the APK to a FAT32 USB stick and install it on the head unit. Park the car before testing.

Package name: `com.lkdah.lkdahplay`.

## Credits

GPL-3.0. Based on [DiPlay](https://github.com/shihabal3amri/DiPlay) and the CS11 Android 4.4 port in [Jones119/LKplay](https://github.com/Jones119/LKplay). Keep the upstream notices in `docs/THIRD_PARTY_NOTICES.md`.
