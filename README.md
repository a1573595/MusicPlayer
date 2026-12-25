*Read this in other languages: [English](README.md), [中文](README.zh-tw.md).*

# MusicPlayer
Music player example for Android and iOS, made with [Kotlin Multiplatform](https://kotlinlang.org/multiplatform/).

### Screenshots
#### Phone
Android in light mode, iPhone in dark mode.
<div>
    <img src="docs/screenshots/en/phone-android-list.webp" alt="Song list on an Android phone" width="23.72%">
    <img src="docs/screenshots/en/phone-android-player.webp" alt="Player on an Android phone" width="23.72%">
    <img src="docs/screenshots/en/phone-iphone-list.webp" alt="Song list on an iPhone in dark mode" width="24.28%">
    <img src="docs/screenshots/en/phone-iphone-player.webp" alt="Player on an iPhone in dark mode" width="24.28%">
</div>
<img src="docs/screenshots/en/phone-android-landscape.webp" alt="Player on an Android phone in landscape, with the disc on the left and the controls on the right" width="98%">

#### Tablet
The list and the player side by side, on an Android tablet and an iPad, which is shown in portrait and landscape.
<div>
    <img src="docs/screenshots/en/tablet-android-landscape.webp" alt="Song list and player on an Android tablet in landscape" width="68.09%">
    <img src="docs/screenshots/en/tablet-ipad-portrait.webp" alt="Song list and player on an iPad in portrait and dark mode" width="29.31%">
</div>
<img src="docs/screenshots/en/tablet-ipad-landscape.webp" alt="Song list and player on an iPad in landscape and dark mode" width="98%">

#### Foldable
Closed and open, on an Android foldable and an iPhone Duo, which is also shown in portrait.
<div>
    <img src="docs/screenshots/en/foldable-android-closed.webp" alt="Player on a closed Android foldable" width="30.77%">
    <img src="docs/screenshots/en/foldable-android-open.webp" alt="Song list and player on an open Android foldable" width="66.63%">
</div>
<div>
    <img src="docs/screenshots/en/foldable-iphone-duo-closed.webp" alt="Player on a closed iPhone Duo in dark mode" width="23.66%">
    <img src="docs/screenshots/en/foldable-iphone-duo-open.webp" alt="Song list and player on an open iPhone Duo in dark mode" width="48.92%">
    <img src="docs/screenshots/en/foldable-iphone-duo-portrait.webp" alt="Song list and player on an open iPhone Duo in portrait and dark mode" width="24.22%">
</div>

#### Home screen widget
<div>
    <img src="docs/screenshots/en/widget-android.webp" alt="Widget with the song and its buttons on an Android home screen" width="45.32%">
    <img src="docs/screenshots/en/widget-iphone.webp" alt="Widget with the song and its buttons on an iPhone home screen" width="29.68%">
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

You can also open the folder in Android Studio, or `iosApp/iosApp.xcodeproj` in Xcode, and run the app from there. To run it on your own iPhone or iPad, set `DEVELOPMENT_TEAM` in `iosApp/Configuration/Config.xcconfig`. If your Apple account is not the one of this project's owner, also change `APP_BUNDLE_ID` in the same file and the App Group name `group.com.a1573595.musicplayer` in `iosApp/iosApp/iosApp.entitlements`, `iosApp/MusicWidget/MusicWidget.entitlements` and `iosApp/WidgetShared/WidgetState.swift`.

### Test
Shared code, on the JVM and an iOS simulator:
```sh
./gradlew :shared:testAndroidHostTest :shared:iosSimulatorArm64Test
```

Android, with one emulator or device connected: a phone in portrait or a closed foldable. `SongListActivityTest` fails on a tablet or an open foldable, where the list and the player are side by side and there is no mini player. **These tests unmount the storage and change the screen size for a moment, so use an emulator and not the phone you use every day.** Remove the app from the device first: Android 7 does not let Gradle install over it, and the build still succeeds without running a single test.
```sh
./gradlew :shared:connectedAndroidDeviceTest :androidApp:connectedDebugAndroidTest
```

iOS app, on a simulator without the app or without songs in it. **These tests delete the songs that were imported into the app, so do not run them on an iPhone or iPad with your own songs.** Replace the name and version with those of a simulator you have (`xcrun simctl list devices`), and put `TEST_RUNNER_EXPECT_LANG=zh` in front when its language is Chinese:
```sh
xcodebuild test -project iosApp/iosApp.xcodeproj -scheme iosApp \
  -destination 'platform=iOS Simulator,name=iPhone 16,OS=18.5' -derivedDataPath iosApp/build \
  -skip-testing:iosAppUITests/WidgetUITests
```
`EdgeBackUITests`, `ImportPickerUITests` and `WidgetUITests` need songs, and `iosAppTests` deletes them, so run these three afterwards. `WidgetUITests` fails instead of being skipped unless the app has at least two songs, the home screen does not have the app's widget yet, and the simulator's language is English or Traditional Chinese. Boot the simulator again, make some songs with [FFmpeg](https://ffmpeg.org/) and copy them into the app:
```sh
xcrun simctl bootstatus 'iPhone 16' -b
.maestro/scripts/make-media.sh build/media
cp build/media/E2E_0* build/media/E2E_NoTag.mp3 \
  "$(xcrun simctl get_app_container 'iPhone 16' com.a1573595.musicplayer data)/Documents/"
xcodebuild test -project iosApp/iosApp.xcodeproj -scheme iosApp \
  -destination 'platform=iOS Simulator,name=iPhone 16,OS=18.5' -derivedDataPath iosApp/build \
  -only-testing:iosAppUITests/EdgeBackUITests -only-testing:iosAppUITests/ImportPickerUITests \
  -only-testing:iosAppUITests/WidgetUITests
```

End to end, on both platforms, with Maestro: see [.maestro/README.md](.maestro/README.md).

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