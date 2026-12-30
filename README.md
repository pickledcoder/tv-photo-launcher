# TV Photo & Calendar Launcher

An open-source, ad-free Android TV / Google TV launcher built with Kotlin and Jetpack Compose for TV. Replaces promotional home-screen ads with your own photo slideshow, a clean app row, and a synced multi-member Google Calendar agenda.

## Features
- **Ad-free `HOME` launcher** for Android TV / Google TV
- **Photo Slideshow Background:** Reads local images from `/sdcard/Pictures/` (MediaStore) and supports importing photos from Google Photos via the **Google Photos Picker API** (QR code flow)
- **Synced Family Google Calendar:** OAuth 2.0 Device Flow (QR code + short code) with multi-calendar selection, color-coded family events, and periodic WorkManager sync
- **Clean App Row & All Apps Drawer:** D-pad friendly favorites row with long-press Pin/Unpin and optional sideloaded app support
- **Prebuilt APK & Play Store Ready:** GitHub Actions builds both sideloadable `.apk` releases and `.aab` Play Store bundles

## Google OAuth Setup (for Calendar & Google Photos Picker)

### For Your Own Releases
1. In [Google Cloud Console](https://console.cloud.google.com/), create a project and enable **Google Calendar API** and **Google Photos Picker API**.
2. Create an OAuth 2.0 Client ID of type **TVs and Limited Input devices**.
3. Add the client ID as a GitHub repository secret named `GOOGLE_CLIENT_ID`.
4. GitHub Actions will automatically use it for release builds.

### For Local Development
1. Create a client ID as above (or reuse the one from your releases).
2. Add to `local.properties` (not committed to Git):
   ```properties
   GOOGLE_CLIENT_ID=your-client-id.apps.googleusercontent.com
   ```
3. Build locally: `./gradlew assembleDebug`

### For Forks and Contributions
- If you're forking this repo to build your own releases:
  1. Create your own OAuth 2.0 Client ID in Google Cloud Console (TVs and Limited Input devices type)
  2. Add it to your fork's GitHub repository secret as `GOOGLE_CLIENT_ID`, or
  3. Use `local.properties` for local builds (see above)
- **Note:** No client secret is needed or used. This app is a public OAuth client.

## Building Locally & Prebuilding APK

### Prerequisites
- JDK 17
- Android SDK (API 35)

```bash
./gradlew ktlintCheck testDebugUnitTest lintDebug
./gradlew assembleDebug
# Or build a release APK (configure keystore.properties for signing):
./gradlew assembleRelease
```

## Installing via ADB (No Play Store Required)
```bash
adb connect <TV_IP>:5555
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

To push photos directly to your TV's slideshow:
```bash
adb push ~/Pictures/tv-photos/. /sdcard/Pictures/
```

## Setting as the Default Home Screen

On Google TV (Android 12+), the stock Google TV launcher (`com.google.android.apps.tv.launcherx`) and its fallback handler (`com.google.android.tungsten.setupwraith`) take priority over third-party launchers. To make **TV Photo Launcher** your default Home screen:

1. On your TV, enable **Developer options** (**Settings → System → About → tap Android TV OS build 7 times**) and turn on **ADB debugging**.
2. Connect from your computer and accept the **Allow ADB debugging** prompt on the TV:
   ```bash
   adb connect <TV_IP>:5555
   ```
3. Disable the stock Google TV launcher and fallback handler for user `0`:
   ```bash
   adb shell pm disable-user --user 0 com.google.android.apps.tv.launcherx
   adb shell pm disable-user --user 0 com.google.android.tungsten.setupwraith
   ```
   *(If you previously installed another third-party launcher such as Projectivy, disable or uninstall it as well so TV Photo Launcher is the only active `HOME` handler.)*
4. Verify that TV Photo Launcher resolves as the default `HOME` activity and launch it:
   ```bash
   adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME
   adb shell am start -a android.intent.action.MAIN -c android.intent.category.HOME
   ```

### Reverting to the Stock Google TV Launcher
You can re-enable the stock launcher at any time:
```bash
adb shell pm enable com.google.android.apps.tv.launcherx
adb shell pm enable com.google.android.tungsten.setupwraith
```

## License
[MIT](LICENSE)
