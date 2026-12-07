

# Motorola Music

### A refined, offline-first music player for Android

Built with **Kotlin**, **Jetpack Compose**, and **AndroidX Media3**.

[![Android](https://img.shields.io/badge/Android-API%2024%2B-3DDC84?logo=android&logoColor=white)](https://developer.android.com/)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.x-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](LICENSE)

**[Source code](https://github.com/sohaillanwar/Motorola-Music) · [Releases](https://github.com/sohaillanwar/Motorola-Music/releases) · [Report a bug](https://github.com/sohaillanwar/Motorola-Music/issues/new?template=bug_report.md)**


---

## About

Motorola Music is an Android music player designed around a clean interface and convenient control of music stored on your device. It combines a local music library with background playback, playback organization, and audio customization tools.

> This is an independent project. It is not affiliated with, endorsed by, or sponsored by Motorola Mobility LLC. The Motorola name and related marks belong to their respective owners.

## Screenshots

These screenshots show the Motorola Music app running on an Android device.

<div align="center">
  <table>
    <tr>
      <td align="center">
        <img src="docs/screenshots/WhatsApp%20Image%202026-12-06%20at%2018.50.12.jpeg" alt="Motorola Music library screen" width="260" />
        <br /><strong>Music Library</strong>
      </td>
      <td align="center">
        <img src="docs/screenshots/WhatsApp%20Image%202026-12-06%20at%2018.50.13%20(1).jpeg" alt="Motorola Music equalizer screen" width="260" />
        <br /><strong>Equalizer</strong>
      </td>
    </tr>
    <tr>
      <td align="center">
        <img src="docs/screenshots/WhatsApp%20Image%202026-12-06%20at%2018.50.13%20(2).jpeg" alt="Motorola Music settings screen" width="260" />
        <br /><strong>Settings</strong>
      </td>
      <td align="center">
        <img src="docs/screenshots/WhatsApp%20Image%202026-12-06%20at%2018.50.13.jpeg" alt="Motorola Music albums and artists screen" width="260" />
        <br /><strong>Albums & Artists</strong>
      </td>
    </tr>
  </table>
</div>

## Features

- **Local music library** — scan and browse tracks stored on the device with fast sorting (Recently Played, Recently Added, Name A–Z / Z–A, Duration shortest/longest).
- **Library organization** — browse tracks, albums, artists, and playlists with full Android Back button navigation across screens.
- **Playback experience** — background playback, Now Playing screen, queue, system media controls, and automatic restoration of your last song, queue, position, shuffle, and repeat mode on reopen.
- **Audio customization** — equalizer presets and frequency bands, bass boost, and virtualizer with automatic audio-session EQ fallback on devices with effect-session limits.
- **Listening tools** — audio visualizer, crossfade settings, and sleep timer.
- **Personalization** — light and dark appearance modes.
- **Library management** — remove tracks from the in-app library or request device deletion through Android's confirmation flow.

Feature availability may vary by Android version, device hardware, audio-effect support, and granted permissions.

## App information

| Property | Value |
|---|---|
| Application ID | `com.sohail.motorolamusic` |
| Project version | `1.0` (`versionCode 1`) |
| Minimum Android version | Android 7.0 (API 24) |
| Compile / target SDK | 37 / 37 |
| Main language | Kotlin |
| UI | Jetpack Compose + Material 3 |
| Playback engine | AndroidX Media3 / ExoPlayer |
| Build system | Gradle Kotlin DSL |

## Download and install

Check the **[GitHub Releases](https://github.com/sohaillanwar/Motorola-Music/releases)** page for a signed APK when a release is published.

1. Download the APK to your Android device.
2. Open the downloaded file.
3. If Android asks, allow installation from the app or browser used to open the APK.
4. Review the permission prompts and complete installation.

Only install APKs from sources you trust. Sideloaded applications may display an Android security warning.

## Build from source

### Requirements

- Android Studio with Android SDK support
- JDK compatible with the Android Gradle Plugin used by this project
- Android SDK Platform 37
- Git

### Clone the repository

```bash
git clone https://github.com/sohaillanwar/Motorola-Music.git
cd Motorola-Music
```

### Build a debug APK

**Windows PowerShell**

```powershell
.\gradlew.bat assembleDebug
```

**macOS / Linux**

```bash
./gradlew assembleDebug
```

The debug APK is normally generated at:

```
app/build/outputs/apk/debug/app-debug.apk
```

### Run tests

**Windows PowerShell**

```powershell
.\gradlew.bat test
```

**macOS / Linux**

```bash
./gradlew test
```

Instrumented tests can be run with `connectedAndroidTest` when an emulator or physical Android device is connected.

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
├── .github/
│   ├── ISSUE_TEMPLATE/
│   └── workflows/
├── build.gradle.kts
├── gradle.properties
├── gradlew
├── gradlew.bat
└── settings.gradle.kts
```

## Technology stack

- Kotlin
- Jetpack Compose and Material 3
- AndroidX Media3 (ExoPlayer and MediaSession)
- Kotlin Coroutines
- AndroidX Lifecycle and ViewModel
- Coil for Compose image loading
- Gradle Kotlin DSL and version catalogs

## Permissions and privacy

The app manifest declares permissions related to local audio access, notifications, foreground media playback, wake locks, and microphone access. Android may apply different permission behavior depending on OS version.

Motorola Music is intended for playback of local device audio. Review the source code and Android permission prompts to understand the behavior of the exact version you install. This README does not make a blanket claim about the behavior of third-party dependencies.

## Contributing

Bug reports, improvements, and pull requests are welcome. Please read [CONTRIBUTING.md](CONTRIBUTING.md) before contributing. Use the repository's issue templates to report bugs or suggest features.

## Security

Please report security concerns privately rather than posting exploitable details in public issues. See [SECURITY.md](SECURITY.md).

## License

The original project code is licensed under the **Apache License 2.0**. See [LICENSE](LICENSE) for the complete terms.

Third-party dependencies, assets, trademarks, and other bundled materials may be subject to separate licences or terms. The Apache license does not grant rights to third-party trademarks.

## Maintainer

**Sohail Anwar** · [GitHub profile](https://github.com/sohaillanwar)

---

If this project is useful to you, consider giving it a ⭐ on GitHub.

