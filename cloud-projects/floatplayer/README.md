# Float Player

Native Android floating video player (Kotlin, Media3 ExoPlayer, Material 3, black + red theme).
Min Android 8.0 (API 26), target Android 14 (API 34).

## Features
- Floating video window above other apps (overlay service). Drag anywhere, resize with the corner handle,
  double-tap to cycle sizes, edge snapping, remembers last position and size.
- Mini player (minimize button): small window with quick play/pause and close. Tap it to restore.
- Expand button hands the video back to the full-screen player at the same position.
- Picture-in-Picture with a play/pause action. Auto PiP when leaving a playing video (can be turned off).
- Full-screen player: play/pause, +-10 s, seek bar, double-tap left/right to seek, swipe the left half for
  brightness and the right half for volume, speed 0.5x-2x, mute, fullscreen/landscape, rotation lock,
  resolution info, embedded subtitle tracks, error screen with retry, automatic retry on network errors.
- Video library from MediaStore (internal storage and SD card): All videos, Folders, Recent, Favorites,
  search, sort by name/date/duration, thumbnails, file details.
- Sources: local library, file picker, network URL (http, https, rtsp; HLS and DASH supported),
  Android Share menu and "Open with" for videos and links.
- Settings: default window size, default speed, auto-hide controls, remember position, background playback,
  floating behaviour, theme (pure black or charcoal), clear history.
- Splash, onboarding, permission setup screens. No accounts, no API keys, nothing is uploaded.

## Permissions
- Video access (READ_MEDIA_VIDEO on Android 13+, READ_EXTERNAL_STORAGE below): library only.
- Display over other apps (SYSTEM_ALERT_WINDOW): requested only when a floating window is started.
- Notifications (Android 13+): optional, shows playback controls for the floating window.
- Foreground service (media playback) keeps playback alive while you use other apps.

## Build the APK on your phone with GitHub (no PC needed)
1. Create a new GitHub repository (private or public).
2. Upload ALL files from this zip to the repository root (extract first). The folder `.github/workflows`
   must be included. If your file manager hides `.github`, create the file
   `.github/workflows/build-apk.yml` in GitHub (Add file > Create new file) and paste the content of
   `workflow-build-apk.yml`.
3. Open the repository, go to **Actions**. The "Build APK" workflow starts on every push to `main`
   (or tap **Run workflow**).
4. When it finishes (about 5-8 minutes), download:
   - **Releases** page: `app-debug.apk` and `app-release.apk` (easiest on a phone), or
   - the **FloatPlayer-APKs** artifact on the workflow run.
5. Install the APK. Allow "Install unknown apps" for your browser when asked.

### Release signing
By default CI generates a signing key on every run, so each build has a different signature. To keep a
stable signature for updates, add repository secrets: `KEYSTORE_BASE64` (base64 of your .jks),
`KEYSTORE_PASSWORD`, `KEY_ALIAS`. The key password must equal the keystore password.

## Build locally
Open the folder in Android Studio (Koala or newer, JDK 17) and run, or use Gradle 8.7:
`gradle assembleDebug assembleRelease`.
Outputs: `app/build/outputs/apk/debug/` and `app/build/outputs/apk/release/`.

## Project layout
- `PlayerActivity.kt` full-screen player, gestures, PiP
- `FloatingPlayerService.kt` overlay window, mini player, notification, MediaSession
- `data/` MediaStore repository and local storage (history, favorites, positions, settings)
- `ui/` Compose screens (Home, Library, Favorites, Settings, Permissions, Intro)

## Notes
- History, favorites and settings are stored locally in SharedPreferences (JSON).
- Subtitles: embedded text tracks are listed where the video has them.
- DRM-protected streams are not supported and no other app's protection is bypassed.
- Test floating behaviour on real devices: some manufacturers (MIUI, ColorOS, OneUI) have extra
  "display pop-up window" or battery-optimisation switches under App info.
