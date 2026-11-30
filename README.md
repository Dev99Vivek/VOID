# ZENITH — Focus & App Blocker (Android)

A minimal, local-first Android focus app for personal use on devices such as the Samsung Galaxy A15.

## Included in this MVP

- 25, 50 and 90-minute focus sessions.
- A foreground notification while a focus session is running.
- User-selected installed-app blocking during an active focus session.
- A blocker screen that redirects away from selected apps.
- A local daily focus total and session count.
- Optional screen-time overview using Android Usage Access.
- No account, analytics SDK, ads SDK, AI service or network permission in this build.

## Important limitations

- This is an original app inspired by common focus-app patterns; it does not copy existing app's branding or assets.
- Blocking requires the user to enable **ZENITH App Blocking** in Android Accessibility settings. The service reads the foreground app/package event only; it does not retrieve screen text or page content.
- Screen-time reporting requires the user to grant **Usage Access** to ZENITH.
- Android does not let an ordinary third-party app make blocking impossible to bypass. A user can still disable its Accessibility permission, force-stop or uninstall the app, restart the device, or use another profile/device. The app does not claim tamper-proof kiosk enforcement.
- Reels/Shorts-only blocking, website filtering, multiplayer focus rooms, cloud sync, audio focus sounds and advanced parental controls are not included in this MVP.
- This build does not include the earlier AI/voice-assistant idea; the requested app is a study-planner focus/productivity app.
- The APK is unsigned with a personal release key; the debug APK is intended for testing/sideloading only.

## Build requirements

- Android Studio with Android SDK Platform 35 and Build Tools 35.0.0, or
- Java 17 plus an internet connection for Gradle and Android Gradle Plugin downloads.

This project uses Android Gradle Plugin 8.7.3 and Gradle 8.9. The Gradle launcher scripts in this project download Gradle 8.9 into the local Gradle cache when it is not already present.

## Build with Android Studio

1. Extract the project ZIP.
2. Open Android Studio → **Open** → select the extracted `ZENITH` folder (the folder containing `settings.gradle`).
3. Allow Gradle sync and install Android SDK Platform 35 if Android Studio asks.
4. Select **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
5. The debug APK will be at `app/build/outputs/apk/debug/app-debug.apk`.
6. Transfer that APK to the Samsung Galaxy A15, open it, and allow installation from that source when Android asks.

## Build from a terminal

From the project root:

```bash
./gradlew assembleDebug
```

On Windows:

```bat
gradlew.bat assembleDebug
```

The resulting APK is `app/build/outputs/apk/debug/app-debug.apk`.

## Build using GitHub Actions (useful from a phone)

1. Create a new GitHub repository and upload the contents of this project folder.
2. Make sure the `.github/workflows/android.yml` file is included.
3. Open the repository's **Actions** tab.
4. Select **Build ZENITH Android APK** and tap **Run workflow** (or push to the `main` branch).
5. When the workflow succeeds, open its run page and download the `ZENITH-debug-apk` artifact.
6. Extract the downloaded artifact ZIP; it contains `app-debug.apk`.

## First-run setup on Samsung Galaxy A15

1. Open ZENITH.
2. Tap **Choose distracting apps** and select apps such as Instagram, YouTube or games.
3. Return to the dashboard and tap **Enable app-blocking permission**.
4. In Android Settings, open **Installed apps → ZENITH App Blocking** (wording can differ by One UI version) and enable it.
5. Return to ZENITH. Grant Usage Access using **Open Usage Access settings** if you want screen-time insights.
6. Choose 25, 50 or 90 minutes and start a focus session.

The app compiles against Android SDK 35 and targets Android 14 (API 34) for compatibility with current Samsung devices.

The first build is an MVP. Verify the Accessibility blocker and Usage Access report on the actual phone before relying on them for a long study session.
