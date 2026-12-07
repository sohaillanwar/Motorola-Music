# Changelog

All notable changes to **Motorola Music** are documented in this file.

## [2.0.2] - 2026-12-07

### Fixed
- **Release Startup Crash (R8)**: Removed experimental `packageScope` gradual R8 scoping (`androidx.**`, `kotlin.**`, `kotlinx.**`) and enabled full-app R8 optimization (`optimization { enable = true }`) in `app/build.gradle.kts`, fixing the `IllegalAccessError` crash on release APK launch (`kotlin.sequences` cross-package visibility mismatch).

## [2.0.1] - 2026-12-07

### Added
- **Android Auto Support**: Upgraded `PlaybackService` to `MediaLibraryService` with `automotive_app_desc.xml`, browsable media tree (All Songs, Albums grid, Artists, Playlists, Favorites), voice/search resolution (`onSearch`, `onGetSearchResult`, `onSetMediaItems`), and car-sized embedded artwork caching.
- **Room Database Cache**: Added `MusicDatabase`, `TrackEntity`, and `TrackDao` (via KSP) with debounced `ContentObserver` synchronization against `MediaStore`.
- **UI & Instrumentation Tests**: Added `MiniPlayerTest`, `QueueScreenTest`, and `PlaybackServiceBrowseTest`, plus expanded unit tests (`MusicRepositorySortTest`, `LyricsParserTest`, `PlaybackStateStoreTest`).
- **Android Auto Screenshots**: Added Desktop Head Unit (DHU) screenshots in `docs/screenshots/` and updated `README.md`.

### Changed
- **MVVM Architecture**: Moved `MainActivity` into `com.sohail.motorolamusic` and extracted `PlayerViewModel`, `LibraryViewModel`, `PlayerUiState`, `LibraryUiState`, `MusicNavGraph`, and `MiniPlayer`.
- **Crossfade Extraction**: Moved dual-`ExoPlayer` crossfade ramping out of `PlaybackService` into `audio/CrossfadeController.kt`.

## [2.0.0] - 2026-12-07

### Added
- **Favorites & Rich Track Actions**: Added persistent Favorites (`♥`) across Library, Now Playing, and Playlists, plus **Play Next**, **Add to Queue**, **Add to Playlist**, and **Add/Remove Favorites** in the song options menu.
- **Album, Artist & Folder Detail Views**: Added a **Folders** browser alongside Albums and Artists, plus dedicated collection detail screens with **Play All**, **Shuffle**, and per-track actions.
- **Interactive Queue & Playlists**: Added up/down reordering and **Save Queue as Playlist** in `QueueScreen`, plus playlist renaming, song reordering, and live search in *ADD SONGS* in `PlaylistScreen`.
- **Now Playing Enhancements**: Added playback speed control (`0.8x`–`1.5x`), Favorites toggle, and a **Track details** dialog, plus MiniPlayer progress indicator and horizontal swipe-to-skip gestures.
- **Custom Equalizer Presets**: Added saving and deleting user-defined EQ presets in `EqualizerScreen` and `AudioEffectsManager`.
- **Live Sleep Timer Badge**: Header `TIMER` button now displays the remaining countdown in real time while active.
- **Synced & Embedded Lyrics Support**: Added `LyricsRepository` and an integrated **Lyrics** view in `NowPlayingScreen` supporting synced `.lrc` auto-scrolling & tap-to-seek, sidecar `.lrc`/`.txt` files, embedded audio tag extraction (`ID3v2 SYLT/USLT`, `FLAC/OGG Vorbis`, `M4A ©lyr`), plus importing `.lrc` files and pasting/editing custom lyrics.
- **True AMOLED Dark Theme & Dynamic Accents**: Upgraded Settings into a dedicated screen with **System / AMOLED Dark / Crisp Light** modes, pure `#000000` AMOLED surfaces & launch window styling, **5 selectable Accent Color palettes** (Motorola Violet, Electric Cyan, Emerald Pulse, Crimson Rose, Solar Amber) with perceptual contrast, **Ambient Header Glow** toggle, **Keep Screen On** toggle, **Default Playback Speed**, **Minimum Track Duration** filter (`All`, `15s+`, `30s+`, `60s+`), **Restore Hidden Songs**, **Clear Recently Played History**, **Export/Import Backup (`.json`)**, and **System Bar Contrast** synchronization.
- **Developer & App Details**: Added a dedicated Developer & App Details card in Settings showcasing developer info (**Sohail Anwar**), version/build details, stack, license, and quick links to the repository, releases, and issue tracker.
- **Unit Tests & CI**: Added `MotorolaMusicUnitTest` covering library sorting, theme/accent resolution, synced LRC & ID3v2 lyrics parsing, and audio EQ fallback contour math, plus a GitHub Actions CI workflow.

### Changed
- Bumped application version to `2.0` (`versionCode = 2`).
- Routed top **Albums** and **Artists** tabs directly to their matching Explore sections and updated crossfade settings description.

---

## [1.0.0] - 2026-12-07

### Added
- **Library Sorting**: Sort tracks by *Recently Played*, *Recently Added*, *Name A–Z*, *Name Z–A*, *Duration (shortest first)*, and *Duration (longest first)* with persistent sort preference.
- **Playback State Persistence**: Automatically saves and restores the last playing song, full queue, playback position, shuffle mode, and repeat mode across app restarts via `PlaybackStateStore`.
- **Android Back Navigation**: Consistent `BackHandler` support across Now Playing, Queue, Equalizer, Visualizer, Playlists, Albums & Artists, and active library search.

### Fixed
- **Audio Session & Effects Resilience**: Fixed `BassBoost` and `Virtualizer` audio-session initialization, added lazy effect allocation/release, and implemented an automatic non-destructive EQ fallback so Bass Boost and Virtualizer work smoothly even when a device's `AudioPolicyManager` effect memory limit is reached.
- **Idle Playback Resume**: Prepared `Player.STATE_IDLE` media items automatically before playback when resuming a restored queue.

### Performance
- Cached equalizer band metadata in `AudioEffectsManager` to eliminate repeated Binder IPC calls during slider updates and recomposition.
- Offloaded queue and recently-played JSON serialization to dedicated background executors with queue-signature deduplication.
- Scoped `PlaybackService` monitor ticks and `NowPlayingScreen` progress polling to active playback.
- Memoized media item queues, filtered track/album/artist lists, `O(1)` playlist track lookups, and `QueueScreen` event filtering.

[2.0.2]: https://github.com/sohaillanwar/Motorola-Music/releases/tag/v2.0.2
[2.0.1]: https://github.com/sohaillanwar/Motorola-Music/releases/tag/v2.0.1
[2.0.0]: https://github.com/sohaillanwar/Motorola-Music/releases/tag/v2.0.0
[1.0.0]: https://github.com/sohaillanwar/Motorola-Music/releases/tag/v1.0.0
