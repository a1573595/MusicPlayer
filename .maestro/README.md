# End-to-end tests

[Maestro](https://docs.maestro.dev) flows for the installed app, and scripts for what a flow cannot do by itself: changing the window, the language or the files. `iosApp/iosAppUITests` covers the iOS edge gesture, the first launch, the language, the file picker, the info menu and the home screen widget.

Everything runs on this computer against an emulator or a simulator. The app has no server and no account.

## Before a run

- Maestro 2.14 or later, a Java runtime, and `adb` or Xcode. [FFmpeg](https://ffmpeg.org/) makes the songs.
- An emulator or simulator without other songs: the flows check both ends of the list.
- The app installed. On Android use the release build, because shrinking can break what the debug build does.

`assembleRelease` makes an unsigned APK, which Android refuses to install. Sign it with this computer's debug key, for local tests only: an APK signed this way cannot go to a store.

```sh
./gradlew :androidApp:assembleRelease
tools="$ANDROID_HOME/build-tools/37.0.0"
"$tools/zipalign" -P 16 -f 4 androidApp/build/outputs/apk/release/androidApp-release-unsigned.apk /tmp/e2e-release.apk
"$tools/apksigner" sign --ks ~/.android/debug.keystore --ks-pass pass:android /tmp/e2e-release.apk
adb -s <serial> install -r /tmp/e2e-release.apk
```

Then the songs:

```sh
.maestro/scripts/make-media.sh /tmp/e2e-media
# Android
.maestro/scripts/android-media.sh <serial> push /tmp/e2e-media
# iOS: open the app once first, so that the folder exists
cp /tmp/e2e-media/E2E_0* /tmp/e2e-media/E2E_NoTag.mp3 /tmp/e2e-media/E2E_Broken.mp3 "$(xcrun simctl get_app_container <udid> com.a1573595.musicplayer data)/Documents/"
```

`android-media.sh <serial> clean` removes the songs again.

## Flows

```sh
maestro --device <serial or udid> test --include-tags android --exclude-tags wide_only .maestro/flows   # Android phone
maestro --device <serial or udid> test --include-tags ios --exclude-tags wide_only .maestro/flows       # iPhone
maestro --device <serial or udid> test --include-tags wide .maestro/flows                          # tablet, iPad, open foldable
```

Every flow starts the app itself and needs no other flow before it. `permission` clears the app's data. The flows that rotate leave the device in portrait, and `theme_and_orientation` also leaves it in light mode, even when they fail: a device that was dark before is light afterwards.

| Flow | Runs on | Proves |
|---|---|---|
| `search_and_play` | both | Searching filters the list, a tapped song plays, the keyboard stays closed until the search bar is tapped |
| `player_controls` | both | Next, previous, both ends of the list, repeat, random, seeking, and the mini player showing the same song |
| `background_playback` | both | The third song plays after 30 seconds on the home screen and 30 with the screen off |
| `background_playback_landscape` | both, wide only | The same, starting in landscape |
| `rotation` | both | Rotating while a song plays keeps the song, its position and the search |
| `theme_and_orientation` | both | Every control is on the screen in light, dark, portrait and landscape; leaves pictures |
| `side_by_side` | both, wide only | List and player together, searching leaves the player alone |
| `permission` | Android | Refusing, the app's own dialog, the settings, and granting |
| `notification` | Android | The notification's buttons, its cancel, and a tap on it |
| `back_to_exit` | Android | Back leaves only when pressed twice within two seconds |
| `survives_recreation` | Android | Repeat, and a paused song after its notification was cancelled, survive a rotation |
| `double_tap` | Android | Two quick taps on the mini player or the back button act once |
| `widget` | Android, `--include-tags android_widget` | A song started in the app shows on the home screen widget, whose buttons and title work. Add the widget to the home screen by hand first |

## Scripts

Each one prints what passed, and its first lines say what it needs. Those with an output folder stop at the first failure and leave pictures and logs in it.

| Script | Proves |
|---|---|
| `android-upgrade.sh` | Installing over 1.4.0 keeps the permission and the launcher component, and asks for nothing new. Removes the app from the device first, with its data |
| `android-back-gesture.sh` | The system back gesture, held, given up and completed |
| `android-fold.sh` | Opening, half opening both ways and closing while a song plays |
| `android-split-screen.sh` | A tablet at a third, two thirds and all of the screen while a song plays |
| `android-language.sh` | Five languages: every Chinese shows Traditional Chinese, the others English |
| `android-process-death.sh` | The player comes back after the system ended the process |
| `android-library-changes.sh`, `ios-library-changes.sh` | New and deleted files while the app is open or in the background |
| `check-theme.sh` | The pictures of `theme_and_orientation` really are light and dark; run it on that flow's output |
| `check-strings.py` | Every text exists in both languages; needs no device |

## Rules for flows

- Elements are found by identifier. A text is only an expected value on an element found that way.
- A new flow must be seen failing first, with one expected value made wrong.
- No secrets, no retries, no optional steps.

These have no identifier of ours: the edge where a system gesture starts, the lock screen, the split-screen divider, the resize corner of an iPad window, and the icon in the launcher. The system's permission dialog and notifications are found by the system's own identifiers.

## Good to know

- On Android 7, `permissions: {all: allow}` grants nothing; `medialibrary: allow` does.
- `theme_and_orientation` only applies to Android 10 and later: Android 7 has no system dark mode, so the flow fails there.
- Maestro cannot see the app in an iPad window smaller than the screen. XCUITest can.
- "Device … is not connected" at the start of a run means that no step ran. It happens when several emulators run at once.
- `AudioHardening background playback would be muted` in logcat right after a force stop is normal. Anywhere else it is a defect.
