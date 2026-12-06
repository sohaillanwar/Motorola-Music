# Motorola Music

A modern Android music player built with **Kotlin**, **Jetpack Compose**, and **AndroidX Media3**. Motorola Music focuses on a clean listening experience with local-library playback, background controls, and audio customization.

<p align="center">
  <strong>Motorola Music</strong><br/>
  A local music player for Android
</p>

## Overview

| Detail | Value |
|---|---|
| Application ID | `com.sohail.motorolamusic` |
| Current project version | `1.0` (versionCode `1`) |
| Minimum Android version | Android 7.0 (API 24) |
| Target SDK | API 37 |
| Language | Kotlin |
| UI toolkit | Jetpack Compose |
| Playback | AndroidX Media3 |

## Features

- Scan and browse music stored on the device
- Background audio playback
- Media notification, lock-screen, and system media controls
- Now Playing screen and playback queue
- Playlists, albums, and artists
- Equalizer and audio effects, including bass boost and virtualizer
- Audio visualizer
- Crossfade settings
- Sleep timer
- Light and dark themes
- Remove tracks from the in-app library or request device deletion through Android's confirmation flow

> Feature availability can depend on the Android version, device hardware, audio effects supported by the device, and granted permissions.

## Screenshots

Screenshots will be added here as the UI captures are prepared. No mock screenshots are used in this repository.

## Download and install

Download the signed APK from the project's [GitHub Releases](https://github.com/sohaillanwar/Motorola-Music/releases) page when a release is available.

1. Download the APK to your Android device.
2. Open the downloaded APK.
3. If Android prompts you, allow installation from the app or browser used to open the file.
4. Review the requested permissions and install.

Only install APKs from a release source you trust. Android may show a warning because the app is installed outside Google Play.

## Build from source

### Requirements

- Android Studio with a compatible Android SDK
- JDK 11 or a compatible JDK supported by your installed Android Gradle Plugin
- Android SDK Platform 37 (as configured in this project)
- Git

### Clone

```bash
git clone https://github.com/sohaillanwar/Motorola-Music.git
cd Motorola-Music
```

### Build a debug APK

On Windows PowerShell:

```powershell
.\gradlew.bat assembleDebug
```

On macOS or Linux:

```bash
./gradlew assembleDebug
```

The debug APK is normally generated at:

```
app/build/outputs/apk/debug/app-debug.apk
```

### Run tests

Windows:

```powershell
.\gradlew.bat test
.\gradlew.bat connectedAndroidTest
```

macOS or Linux:

```bash
./gradlew test
./gradlew connectedAndroidTest
```

Instrumented tests require a connected Android device or emulator.

## Project structure

```
.
├── app/
│   └── src/
│       ├── main/
│       │   ├── java/com/sohail/motorolamusic/
│       │   ├── res/
│       │   └── AndroidManifest.xml
│       ├── test/
│       └── androidTest/
├── gradle/
│   ├── libs.versions.toml
│   └── wrapper/
├── build.gradle.kts
├── gradle.properties
├── gradlew
├── gradlew.bat
└── settings.gradle.kts
```

## Main technologies

- Kotlin
- Jetpack Compose and Material 3
- AndroidX Media3 (ExoPlayer and MediaSession)
- Kotlin Coroutines
- AndroidX Lifecycle and ViewModel
- Coil for Compose image loading
- Gradle Kotlin DSL and version catalogs

## Permissions

Depending on Android version and enabled features, the app requests permissions for:
- Reading local audio files
- Posting playback notifications
- Running media playback as a foreground service
- Wake lock during playback
- Microphone access for audio visualization/effects where required by the implementation

Android permission names and behavior vary by OS version. Review each permission prompt on your device.

## Privacy

Motorola Music is designed as a local music player. This repository does not document any account system or cloud music service. Review the source code and Android permission prompts to understand the behavior of the version you install. Do not assume that third-party libraries have the same privacy policy as this project.

## Contributing

Contributions, bug reports, and feature suggestions are welcome. Please read [CONTRIBUTING.md](CONTRIBUTING.md) before opening a pull request. Use the issue templates when reporting a bug or proposing a feature.

## Security

Please do not publish exploitable security issues in public issues. Follow [SECURITY.md](SECURITY.md) for responsible reporting guidance.

## License

This project is licensed under the **Apache License 2.0**. See [LICENSE](LICENSE) for the full license text.

The license applies to this project's original code. Third-party libraries, assets, trademarks, and other bundled materials remain subject to their respective licenses and terms.

## Author

**Sohail Anwar**  
GitHub: [@sohaillanwar](https://github.com/sohaillanwar)

---

If you find the project useful, consider giving the repository a star.
