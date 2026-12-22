*其他語言版本: [English](README.md), [中文](README.zh-tw.md).*

# MusicPlayer
以 [Kotlin Multiplatform](https://kotlinlang.org/multiplatform/) 開發的 Android 與 iOS 音樂播放器範例。

<a href='https://play.google.com/store/apps/details?id=com.a1573595.musicplayer'><img alt='Get it on Google Play' src='https://play.google.com/intl/en_us/badges/images/generic/en_badge_web_generic.png' height="100px"/></a>

### 螢幕截圖
<div style="dispaly:flex">
    <img src="https://user-images.githubusercontent.com/25738593/171998333-94ab4c37-8747-4bad-a856-5b0faa45a918.jpg" width="24%">
    <img src="https://user-images.githubusercontent.com/25738593/171998337-959f343d-5fbd-465b-82ec-3b40b83373d9.jpg" width="24%">
    <img src="https://user-images.githubusercontent.com/25738593/171998342-61b342e0-e3b6-4d54-9b22-d71521be042c.jpg" width="24%">
    <img src="https://user-images.githubusercontent.com/25738593/171998362-0220679d-d87a-4261-a7c5-b7732dba64c0.jpg" width="24%">
</div>

暗黑模式。
<div style="dispaly:flex">
    <img src="https://user-images.githubusercontent.com/25738593/171998449-fdda845f-e543-40fd-8b55-422eb1c8c036.jpg" width="24%">
    <img src="https://user-images.githubusercontent.com/25738593/171998453-e6c20810-53c6-489c-9ed3-c34837f1a5bc.jpg" width="24%">
    <img src="https://user-images.githubusercontent.com/25738593/171998455-cff859b9-c65f-4767-886b-1e3f858502f2.jpg" width="24%">
    <img src="https://user-images.githubusercontent.com/25738593/171998458-d3f07941-96d6-4eb9-9458-d73e216aa8d9.jpg" width="24%">
</div>

### 支援的裝置
- Android 7.0 Nougat（API level 24）以上：手機、平板、折疊機。
- iOS 18.0 以上：iPhone（含 iPhone Duo）、iPad。

### 前置準備
下載 [範例音樂](https://ccrma.stanford.edu/~jos/pasp/Sound_Examples.html)至您的裝置中。

iOS 請用 app 裡的匯入按鈕加入檔案。「音樂」App 的歌也會列出，但受保護或尚未下載的除外。

### 建置
需要：
- JDK 17 以上。
- Android SDK，並安裝 `platforms;android-37.1`。兩個 app 出自同一個 Gradle 專案，所以建置 iOS app 也需要它。
- iOS app 另需 Apple 晶片的 Mac 與 Xcode（以 27.3 測試過）。

取得程式碼，並告訴 Gradle Android SDK 的位置：
```sh
git clone https://github.com/a1573595/MusicPlayer.git
cd MusicPlayer
echo "sdk.dir=$HOME/Library/Android/sdk" > local.properties
```

Android，產出 `androidApp/build/outputs/apk/debug/androidApp-debug.apk`：
```sh
./gradlew :androidApp:assembleDebug
```

iOS 模擬器，產出 `iosApp/build/Build/Products/Debug-iphonesimulator/MusicPlayer.app`：
```sh
xcodebuild build -project iosApp/iosApp.xcodeproj -scheme iosApp \
  -destination 'generic/platform=iOS Simulator' -derivedDataPath iosApp/build
```

也可以用 Android Studio 開啟整個資料夾，或用 Xcode 開啟 `iosApp/iosApp.xcodeproj`，直接執行 app。要在自己的 iPhone 或 iPad 上執行，請在 `iosApp/Configuration/Config.xcconfig` 填入 `DEVELOPMENT_TEAM`。

### 測試
共用程式碼，在 JVM 與 iOS 模擬器上執行：
```sh
./gradlew :shared:testAndroidHostTest :shared:iosSimulatorArm64Test
```

Android，需要連接一台模擬器或裝置：
```sh
./gradlew :shared:connectedAndroidDeviceTest :androidApp:connectedDebugAndroidTest
```

iOS app，請把名稱與版本換成您有的模擬器（用 `xcrun simctl list devices` 查）。模擬器的語言是中文時，在最前面加上 `TEST_RUNNER_EXPECT_LANG=zh`：
```sh
xcodebuild test -project iosApp/iosApp.xcodeproj -scheme iosApp \
  -destination 'platform=iOS Simulator,name=iPhone 16,OS=18.5' -derivedDataPath iosApp/build
```
`FirstLaunchUITests` 需要沒有歌曲的 app。`EdgeBackUITests` 與 `ImportPickerUITests` 需要歌曲，沒有時會略過。`.maestro/scripts/make-media.sh <資料夾>` 會用 [FFmpeg](https://ffmpeg.org/) 產生測試歌曲，再複製到 app 的 `Documents` 資料夾。

檢查文字是否兩種語言都有，需要 Python 3：
```sh
python3 .maestro/scripts/check-strings.py
```

### 使用函式庫
1. [Compose Multiplatform](https://www.jetbrains.com/compose-multiplatform/)
2. [Coroutine](https://github.com/Kotlin/kotlinx.coroutines)
3. [Navigation 3](https://developer.android.com/guide/navigation/navigation-3)
4. [WindowManager](https://developer.android.com/jetpack/androidx/releases/window)
5. [Timber](https://github.com/JakeWharton/timber)
6. [LeakCanary](https://square.github.io/leakcanary/)