# Calculator (App Hider)

Hybrid Android app: HTML/CSS/JS UI in a locked-down WebView, Java for native work (Keystore, Room, app discovery, biometrics, optional Home launcher). Min Android 8.0 (API 26), target 34.

## Use
1. First launch: create a 4–8 digit PIN.
2. In the calculator, type your PIN and press **=** to open the private area (hold **=** for fingerprint, if enabled in Settings).
3. Manage tab: choose apps. Private tab: launch them. Settings: change PIN, fingerprint, lock.
4. Optional: Settings > Choose Home app > select "Calculator Home". Private apps are then left out of that home screen.

## Build
- Android Studio: open this folder, sync, Run. (Studio creates the Gradle wrapper.)
- CLI with Gradle 8.7 + JDK 17 + Android SDK 34: `gradle assembleDebug` -> `app/build/outputs/apk/debug/`
- GitHub: push and run the "Build APK" workflow; the debug APK is uploaded as an artifact.
- Release: copy `keystore.properties.example` to `keystore.properties`, point it at your keystore, run `gradle assembleRelease`.

## Security
- PIN: PBKDF2-SHA256 hash (random salt), encrypted by a non-exportable Android Keystore AES-GCM key. No plaintext PIN.
- 5 wrong PIN attempts start a lockout (30 s doubling up to 15 min). While locked out the calculator behaves normally.
- WebView: no file/content access, network loads blocked, navigation limited to bundled assets, CSP, one bridge object. Private-library bridge calls refuse unless the session is unlocked.
- FLAG_SECURE (no screenshots/recents preview), auto-lock whenever the app leaves the foreground, backups disabled, no INTERNET permission, no QUERY_ALL_PACKAGES (uses a LAUNCHER `<queries>` entry).

## Known limitations
- Android has no API for a normal app to hide other apps system-wide. "Hidden" means hidden inside this app's optional launcher. Apps stay visible in system Settings, notifications, Play Store and other launchers.
- Manufacturer Hide Apps features (Samsung, Xiaomi, Huawei, ...) have no public API; the app links to system settings only.
- The Home launcher is a simple grid (no widgets, folders or wallpaper picker).
- Calculation history is stored unencrypted in the app's private Room database.
- Launching an app leaves this app, which auto-locks it.
