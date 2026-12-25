*其他語言版本: [English](README.md), [中文](README.zh-tw.md).*

# MusicPlayer
以 [Kotlin Multiplatform](https://kotlinlang.org/multiplatform/) 開發的 Android 與 iOS 音樂播放器範例。

### 螢幕截圖
#### 手機
Android 為淺色模式，iPhone 為暗黑模式。
<div>
    <img src="docs/screenshots/zh-tw/phone-android-list.webp" alt="Android 手機的歌曲清單" width="23.72%">
    <img src="docs/screenshots/zh-tw/phone-android-player.webp" alt="Android 手機的播放畫面" width="23.72%">
    <img src="docs/screenshots/zh-tw/phone-iphone-list.webp" alt="iPhone 暗黑模式的歌曲清單" width="24.28%">
    <img src="docs/screenshots/zh-tw/phone-iphone-player.webp" alt="iPhone 暗黑模式的播放畫面" width="24.28%">
</div>
<img src="docs/screenshots/zh-tw/phone-android-landscape.webp" alt="Android 手機橫向的播放畫面，唱片在左、按鍵在右" width="98%">

#### 平板
歌曲清單與播放畫面左右並排，分別是 Android 平板，以及 iPad 的直向與橫向。
<div>
    <img src="docs/screenshots/zh-tw/tablet-android-landscape.webp" alt="Android 平板橫向，並排顯示歌曲清單與播放畫面" width="68.09%">
    <img src="docs/screenshots/zh-tw/tablet-ipad-portrait.webp" alt="iPad 直向的暗黑模式，並排顯示歌曲清單與播放畫面" width="29.31%">
</div>
<img src="docs/screenshots/zh-tw/tablet-ipad-landscape.webp" alt="iPad 橫向的暗黑模式，並排顯示歌曲清單與播放畫面" width="98%">

#### 折疊機
闔上與打開，分別是 Android 折疊機與 iPhone Duo；iPhone Duo 另附打開後的直向畫面。
<div>
    <img src="docs/screenshots/zh-tw/foldable-android-closed.webp" alt="Android 折疊機闔上時的播放畫面" width="30.77%">
    <img src="docs/screenshots/zh-tw/foldable-android-open.webp" alt="Android 折疊機打開時，並排顯示歌曲清單與播放畫面" width="66.63%">
</div>
<div>
    <img src="docs/screenshots/zh-tw/foldable-iphone-duo-closed.webp" alt="iPhone Duo 闔上時暗黑模式的播放畫面" width="23.66%">
    <img src="docs/screenshots/zh-tw/foldable-iphone-duo-open.webp" alt="iPhone Duo 打開時的暗黑模式，並排顯示歌曲清單與播放畫面" width="48.92%">
    <img src="docs/screenshots/zh-tw/foldable-iphone-duo-portrait.webp" alt="iPhone Duo 打開並轉成直向時的暗黑模式，並排顯示歌曲清單與播放畫面" width="24.22%">
</div>

#### 主畫面小工具
<div>
    <img src="docs/screenshots/zh-tw/widget-android.webp" alt="Android 主畫面上的小工具，有歌名與播放按鍵" width="45.32%">
    <img src="docs/screenshots/zh-tw/widget-iphone.webp" alt="iPhone 主畫面上的小工具，有歌名與播放按鍵" width="29.68%">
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

也可以用 Android Studio 開啟整個資料夾，或用 Xcode 開啟 `iosApp/iosApp.xcodeproj`，直接執行 app。要在自己的 iPhone 或 iPad 上執行，請在 `iosApp/Configuration/Config.xcconfig` 填入 `DEVELOPMENT_TEAM`。如果您的 Apple 帳號不是這個專案擁有者的，還要改同一個檔案裡的 `APP_BUNDLE_ID`，以及 `iosApp/iosApp/iosApp.entitlements`、`iosApp/MusicWidget/MusicWidget.entitlements`、`iosApp/WidgetShared/WidgetState.swift` 裡的 App Group 名稱 `group.com.a1573595.musicplayer`。

### 測試
共用程式碼，在 JVM 與 iOS 模擬器上執行：
```sh
./gradlew :shared:testAndroidHostTest :shared:iosSimulatorArm64Test
```

Android，需要連接一台模擬器或裝置：直向的手機，或闔上的折疊機。平板與打開的折疊機會左右並排顯示清單與播放畫面，沒有迷你播放器，`SongListActivityTest` 會失敗。**這些測試會暫時卸載儲存空間並改變螢幕尺寸，請用模擬器執行，不要用日常使用的手機。** 請先從裝置移除這個 app：Android 7 不允許 Gradle 直接覆蓋安裝，這時一項測試都沒有執行，建置仍會顯示成功。
```sh
./gradlew :shared:connectedAndroidDeviceTest :androidApp:connectedDebugAndroidTest
```

iOS app，請在沒有安裝這個 app、或 app 裡沒有歌曲的模擬器上執行。**這些測試會刪除已匯入 app 的歌曲，請勿在有自己歌曲的 iPhone 或 iPad 上執行。** 請把名稱與版本換成您有的模擬器（用 `xcrun simctl list devices` 查）。模擬器的語言是中文時，在最前面加上 `TEST_RUNNER_EXPECT_LANG=zh`：
```sh
xcodebuild test -project iosApp/iosApp.xcodeproj -scheme iosApp \
  -destination 'platform=iOS Simulator,name=iPhone 16,OS=18.5' -derivedDataPath iosApp/build \
  -skip-testing:iosAppUITests/WidgetUITests
```
`EdgeBackUITests`、`ImportPickerUITests` 與 `WidgetUITests` 需要歌曲，而 `iosAppTests` 會刪除歌曲，所以這三組請之後單獨執行。`WidgetUITests` 還需要 app 裡至少有兩首歌、主畫面上還沒有這個 app 的小工具，而且模擬器的語言是英文或繁體中文，否則會失敗，而不是略過。請重新啟動模擬器，用 [FFmpeg](https://ffmpeg.org/) 產生歌曲，複製到 app 裡再測試：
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

兩平台的端對端測試使用 Maestro，說明在 [.maestro/README.md](.maestro/README.md)（英文）。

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