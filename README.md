*Read this in other languages: [English](README.md), [中文](README.zh-tw.md).*

# MusicPlayer
Music player example for Android and iOS, made with [Kotlin Multiplatform](https://kotlinlang.org/multiplatform/).

<a href='https://play.google.com/store/apps/details?id=com.a1573595.musicplayer'><img alt='Get it on Google Play' src='https://play.google.com/intl/en_us/badges/images/generic/en_badge_web_generic.png' height="100px"/></a>

### Screenshots
<div style="dispaly:flex">
    <img src="https://user-images.githubusercontent.com/25738593/171998333-94ab4c37-8747-4bad-a856-5b0faa45a918.jpg" width="24%">
    <img src="https://user-images.githubusercontent.com/25738593/171998337-959f343d-5fbd-465b-82ec-3b40b83373d9.jpg" width="24%">
    <img src="https://user-images.githubusercontent.com/25738593/171998342-61b342e0-e3b6-4d54-9b22-d71521be042c.jpg" width="24%">
    <img src="https://user-images.githubusercontent.com/25738593/171998362-0220679d-d87a-4261-a7c5-b7732dba64c0.jpg" width="24%">
</div>

Dark Mode.
<div style="dispaly:flex">
    <img src="https://user-images.githubusercontent.com/25738593/171998449-fdda845f-e543-40fd-8b55-422eb1c8c036.jpg" width="24%">
    <img src="https://user-images.githubusercontent.com/25738593/171998453-e6c20810-53c6-489c-9ed3-c34837f1a5bc.jpg" width="24%">
    <img src="https://user-images.githubusercontent.com/25738593/171998455-cff859b9-c65f-4767-886b-1e3f858502f2.jpg" width="24%">
    <img src="https://user-images.githubusercontent.com/25738593/171998458-d3f07941-96d6-4eb9-9458-d73e216aa8d9.jpg" width="24%">
</div>

### Supported devices
- Android 7.0 Nougat (API level 24) or higher: phones, tablets and foldables.
- iOS 18.0 or higher: iPhone (including iPhone Duo) and iPad.

### Prepare
Download [example media](https://ccrma.stanford.edu/~jos/pasp/Sound_Examples.html) to your device.

On iOS, add the files with the import button in the app. Songs of the Music app are listed too, unless they are protected or not downloaded.

### Build
You need:
- JDK 17 or higher.
- The Android SDK with `platforms;android-37.1`. The iOS app needs it too, because both apps are built from the same Gradle project.
- For the iOS app: a Mac with Apple silicon and Xcode (tested with 27.3).

Get the code and tell Gradle where the Android SDK is:
```sh
git clone https://github.com/a1573595/MusicPlayer.git
cd MusicPlayer
echo "sdk.dir=$HOME/Library/Android/sdk" > local.properties
```

Android, to `androidApp/build/outputs/apk/debug/androidApp-debug.apk`:
```sh
./gradlew :androidApp:assembleDebug
```

iOS simulator, to `iosApp/build/Build/Products/Debug-iphonesimulator/MusicPlayer.app`:
```sh
xcodebuild build -project iosApp/iosApp.xcodeproj -scheme iosApp \
  -destination 'generic/platform=iOS Simulator' -derivedDataPath iosApp/build
```

You can also open the folder in Android Studio, or `iosApp/iosApp.xcodeproj` in Xcode, and run the app from there. To run it on your own iPhone or iPad, set `DEVELOPMENT_TEAM` in `iosApp/Configuration/Config.xcconfig`.

### Test
Shared code, on the JVM and an iOS simulator:
```sh
./gradlew :shared:testAndroidHostTest :shared:iosSimulatorArm64Test
```

Android, with one emulator or device connected:
```sh
./gradlew :shared:connectedAndroidDeviceTest :androidApp:connectedDebugAndroidTest
```

iOS app. Replace the name and version with those of a simulator you have (`xcrun simctl list devices`), and put `TEST_RUNNER_EXPECT_LANG=zh` in front when its language is Chinese:
```sh
xcodebuild test -project iosApp/iosApp.xcodeproj -scheme iosApp \
  -destination 'platform=iOS Simulator,name=iPhone 16,OS=18.5' -derivedDataPath iosApp/build
```
`FirstLaunchUITests` needs an app without songs. `EdgeBackUITests` and `ImportPickerUITests` need songs, and are skipped without them. `.maestro/scripts/make-media.sh <folder>` makes some with [FFmpeg](https://ffmpeg.org/); copy them to the app's `Documents` folder.

Texts in both languages, with Python 3:
```sh
python3 .maestro/scripts/check-strings.py
```

### Used libraries
1. [Compose Multiplatform](https://www.jetbrains.com/compose-multiplatform/)
2. [Coroutine](https://github.com/Kotlin/kotlinx.coroutines)
3. [Navigation 3](https://developer.android.com/guide/navigation/navigation-3)
4. [WindowManager](https://developer.android.com/jetpack/androidx/releases/window)
5. [Timber](https://github.com/JakeWharton/timber)
6. [LeakCanary](https://square.github.io/leakcanary/)