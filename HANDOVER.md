# APT Handover

## Project

- Android Studio project: `C:\Users\user\AndroidStudioProjects\APT`
- Application ID: `com.main.apt`
- App label: `Better Lock`
- Android range: API 24+ (`minSdk 24`), currently targeting API 36 (`targetSdk 36`)
- Current version: `1.0` / version code `1`
- Intended distribution: private APK / direct distribution
- UI: Jetpack Compose; lock keypad remains a native Android layout/activity
- Local modules: `com.better.lock` for the secondary lock and `com.aptv2.recording` for video recording
- SharedPreferences are the local settings store; there is no separate server backend.

## Main implementation locations

- `app/src/main/java/com/main/apt/ui/BetterLockApp.kt` — app navigation, recording/security screens, themes, PIN form validation, and gallery export UI
- `app/src/main/java/com/main/apt/ui/AppStyle.kt` — 7 classic and 3 elegant palettes, Dark/Light/Liquid Glass/Samsung B&W appearances, DM Sans typography
- `app/src/main/java/com/better/lock/LockActivity.kt` — lock keypad, PIN handling, theme application
- `app/src/main/java/com/better/lock/GlassAmbientView.kt` — moving Liquid Glass lights used behind the keypad
- `app/src/main/java/com/aptv2/recording/RecordingService.kt` — camera/microphone foreground recording service
- `app/src/main/java/com/aptv2/storage/RecordingStorage.kt` — private recording storage

## Recording and media retention

- New clips are kept in the app's private `files/recordings` directory by default. Android removes those private files if APT is uninstalled.
- The Camera screen has a save-latest shortcut; View Media has a Download action on each clip.
- Exported clips are copied to shared `Movies/APT` storage (MediaStore on Android 10+, public Movies directory on older Android). Those gallery copies remain on the device after uninstall unless the user deletes them.
- Camera/microphone capture is started from a visible screen and uses an ongoing foreground notification.

## Crash fix

Android crash history on the Xiaomi `24090RA29I` (API 36) showed two `LockActivity` inflation crashes. Android could not construct the XML-declared `GlassAmbientView` because it lacked the `(Context, AttributeSet)` constructor. The view now has an XML-compatible overloaded constructor. The project built successfully and the updated APK was installed on the device. Directly launching the private, non-exported `LockActivity` from the ADB shell was denied, so the keypad still needs a normal in-app smoke check after this fix.

## Build

From the project root in PowerShell:

```powershell
$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
.\gradlew.bat :app:assembleDebug --no-daemon
```

Debug APK: `app\build\outputs\apk\debug\app-debug.apk`

## Production checklist

1. **Resolve the lock watcher foreground-service type before release.** `LockWatcherService` is declared as `dataSync`, although it continuously monitors device unlock state. For apps targeting API 35+, Android limits `dataSync` foreground services to 6 hours per 24 hours. A continuously running watcher can therefore stop working later in the day. Direct APK distribution does not remove this Android platform limit. Choose a compliant monitoring design/service type that preserves the required lock behavior.
2. Add a production signing configuration using a secured release keystore. No release signing config is currently present; keep keystore secrets out of source control.
3. Confirm the store name, icon, privacy policy, Data safety form, camera/microphone disclosures, and any full-screen notification / device-admin declarations.
4. Set the final `versionCode` and `versionName` when cutting the first release; increment `versionCode` for every later update.
5. Run device smoke checks for lock enable/disable and keypad, recording with foreground notification, export of multiple clips, deletion, Android 24–28 legacy gallery permission, and current Android behavior.
6. `:app:lintRelease` completed successfully. The report contains 82 warnings, including unused resources, hardcoded UI strings, dependency/tooling updates, and API/SDK cautions; review and triage them before a production cut. No automated test suite or signed release artifact has been produced as part of this handover.
