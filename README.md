

# Motorola Music

### A refined, offline-first music player for Android

Built with **Kotlin**, **Jetpack Compose**, and **AndroidX Media3**.

[![Android](https://img.shields.io/badge/Android-API%2024%2B-3DDC84?logo=android&logoColor=white)](https://developer.android.com/)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.x-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)
[![Release](https://img.shields.io/github/v/release/sohaillanwar/Motorola-Music?color=B58CFF)](https://github.com/sohaillanwar/Motorola-Music/releases)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](LICENSE)

**[Source code](https://github.com/sohaillanwar/Motorola-Music) · [Releases](https://github.com/sohaillanwar/Motorola-Music/releases) · [Changelog](CHANGELOG.md) · [Report a bug](https://github.com/sohaillanwar/Motorola-Music/issues/new?template=bug_report.md)**


---

## About

Motorola Music is an Android music player designed around a clean interface and convenient control of music stored on your device. It combines a local music library with background playback, playback organization, and audio customization tools.

> This is an independent project. It is not affiliated with, endorsed by, or sponsored by Motorola Mobility LLC. The Motorola name and related marks belong to their respective owners.

## Screenshots

These screenshots show Motorola Music v2.0 running on an Android device and on Android Auto (Desktop Head Unit).

### Mobile

<div align="center">
  <table>
    <tr>
      <td align="center">
        <img src="docs/screenshots/WhatsApp%20Image%202026-12-07%20at%2013.20.58%20(1).jpeg" alt="Motorola Music Now Playing with Synced Lyrics" width="230" />
        <br /><strong>Now Playing · Synced Lyrics</strong>
      </td>
      <td align="center">
        <img src="docs/screenshots/WhatsApp%20Image%202026-12-07%20at%2013.20.58%20(2).jpeg" alt="Motorola Music Equalizer and Audio Effects" width="230" />
        <br /><strong>Equalizer · Audio Studio</strong>
      </td>
      <td align="center">
        <img src="docs/screenshots/WhatsApp%20Image%202026-12-07%20at%2013.20.57.jpeg" alt="Motorola Music Settings Themes and Accent Colors" width="230" />
        <br /><strong>Settings · Themes &amp; Accents</strong>
      </td>
    </tr>
  </table>
  <table>
    <tr>
      <td align="center">
        <img src="docs/screenshots/WhatsApp%20Image%202026-12-07%20at%2013.20.57%20(1).jpeg" alt="Motorola Music Settings Library Filters and Backup" width="230" />
        <br /><strong>Settings · Library &amp; Backup</strong>
      </td>
      <td align="center">
        <img src="docs/screenshots/WhatsApp%20Image%202026-12-07%20at%2013.20.58.jpeg" alt="Motorola Music Developer and App Details" width="230" />
        <br /><strong>Developer &amp; App Details</strong>
      </td>
    </tr>
  </table>
</div>

### Android Auto

<div align="center">
  <table>
    <tr>
      <td align="center">
        <img src="docs/screenshots/Screenshot%202026-12-07%20152640.png" alt="Motorola Music on Android Auto Now Playing" width="260" />
        <br /><strong>Android Auto · Now Playing</strong>
      </td>
      <td align="center">
        <img src="docs/screenshots/Screenshot%202026-12-07%20152651.png" alt="Motorola Music Android Auto Browse" width="260" />
        <br /><strong>Android Auto · Library Browse</strong>
      </td>
      <td align="center">
        <img src="docs/screenshots/Screenshot%202026-12-07%20152711.png" alt="Motorola Music Android Auto In-Car Playback" width="260" />
        <br /><strong>Android Auto · In-Car Playback</strong>
      </td>
    </tr>
  </table>
</div>

## Features

- **Local music library** — Room-backed `MediaStore` cache with debounced background sync, fast sorting (Recently Played, Recently Added, Name A–Z / Z–A, Duration shortest/longest), and swipe-enabled MiniPlayer controls.
- **Android Auto support** — `MediaLibraryService` integration with an in-car browse tree (**All Songs**, **Albums** grid, **Artists**, **Playlists**, **Favorites**), voice & text search, and car-sized embedded album artwork.
- **Library organization** — browse tracks, albums, artists, device folders, custom playlists, and Favorites (`♥`) with dedicated collection detail views and full Android Back navigation.
- **Playback experience** — background playback with dual-ExoPlayer crossfade (`CrossfadeController`), Now Playing screen with speed control (`0.8x`–`1.5x`), track details, and **Lyrics** viewer (synced `.lrc` tap-to-seek, embedded ID3/FLAC/OGG/M4A tags, sidecar `.lrc` lookup, and custom lyrics import/edit), interactive queue (reorder, Play Next, Add to Queue, Save as Playlist), system media controls, and automatic restoration of your last song, queue, position, shuffle, and repeat mode on reopen.
- **Audio customization** — equalizer presets (built-in and saved custom presets) and frequency bands, bass boost, and virtualizer with automatic audio-session EQ fallback on devices with effect-session limits.
- **Listening tools** — audio visualizer, crossfade settings, default playback speed, keep-screen-on toggle, and live sleep timer badge.
- **Personalization & Settings** — System, true `#000000` AMOLED Dark, and Crisp Light themes with 5 selectable accent color palettes across the entire UI, ambient header glow toggle, minimum track duration filters, hidden-song restore, history cleanup, playlist/favorites backup export & import, and a Developer & App Details section.
- **Library management** — remove tracks from the in-app library or request device deletion through Android's confirmation flow.

Feature availability may vary by Android version, device hardware, audio-effect support, and granted permissions.

## App information

| Property | Value |
|---|---|
| Application ID | `com.sohail.motorolamusic` |
| Project version | `2.0.2` (`versionCode 3`) |
| Minimum Android version | Android 7.0 (API 24) |
| Compile / target SDK | 37 / 37 |
| Main language | Kotlin |
| UI | Jetpack Compose + Material 3 |
| Playback engine | AndroidX Media3 / ExoPlayer |
| Build system | Gradle Kotlin DSL |

## Download and install

Download the latest signed release APK directly or browse all releases on GitHub:

- **[Direct Download: `motorola-music.apk`](https://github.com/sohaillanwar/Motorola-Music/releases/latest/download/motorola-music.apk)**
- **[All Motorola Music Releases](https://github.com/sohaillanwar/Motorola-Music/releases)**

1. Tap the direct download link above to download `motorola-music.apk` to your Android device.
2. Open the downloaded file.
3. If Android prompts, allow installation from the browser or file manager used to open the APK.
4. Review the permission prompts and complete installation.

### Release verification

| Checksum / Fingerprint | Value |
|---|---|
| Signing Certificate SHA-256 | `438e3d3a2bc5ebfab2fc7fd34bc88e9a7c40504ff7293e6d8b6872496c390efc` |
| APK SHA-256 | Listed on each [GitHub Release](https://github.com/sohaillanwar/Motorola-Music/releases) page |

Only install APKs downloaded from the official repository releases. Sideloaded applications may display a standard Android security prompt.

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

Instrumented tests (including Jetpack Compose UI tests and Android Auto `MediaBrowser` service tests) can be run with `connectedAndroidTest` when an emulator or physical Android device is connected.

## Project structure

```
.
├── app/
│   └── src/
│       ├── main/
│       │   ├── java/com/sohail/motorolamusic/
│       │   │   ├── audio/          # CrossfadeController
│       │   │   ├── data/local/     # Room TrackEntity, TrackDao, MusicDatabase
│       │   │   └── ui/             # components, navigation, state, viewmodel
│       │   ├── res/
│       │   │   └── xml/automotive_app_desc.xml
│       │   └── AndroidManifest.xml
│       ├── test/                   # Unit tests (sorting, lyrics, PlaybackStateStore)
│       └── androidTest/            # Compose UI & Android Auto MediaBrowser tests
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
- AndroidX Media3 (ExoPlayer, MediaSession, and MediaLibraryService for Android Auto)
- Room Database + KSP
- Kotlin Coroutines & StateFlow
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

