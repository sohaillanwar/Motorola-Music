# Changelog

All notable changes to **Motorola Music** are documented in this file.

## [1.0.0] - 2026-12-07

### Added
- **Library Sorting**: Sort tracks by *Recently Played*, *Recently Added*, *Name A–Z*, *Name Z–A*, *Duration (shortest first)*, and *Duration (longest first)* with persistent sort preference.
- **Playback State Persistence**: Automatically saves and restores the last playing song, full queue, playback position, shuffle mode, and repeat mode across app restarts via `PlaybackStateStore`.
- **Android Back Navigation**: Consistent `BackHandler` support across Now Playing, Queue, Equalizer, Visualizer, Playlists, Albums & Artists, and active library search.

### Fixed
- **Audio Session & Effects Resilience**: Fixed `BassBoost` and `Virtualizer` audio-session initialization, added lazy effect allocation/release, and implemented an automatic non-destructive EQ fallback so Bass Boost and Virtualizer work smoothly even when a device's `AudioPolicyManager` effect memory limit is reached.
- **Idle Playback Resume**: Prepared `Player.STATE_IDLE` media items automatically before playback when resuming a restored queue.

### Performance
- **Fast UI & Playback Responsiveness**:
  - Cached equalizer band metadata in `AudioEffectsManager` to eliminate repeated Binder IPC calls during slider updates and recomposition.
  - Offloaded queue and recently-played JSON serialization to dedicated background executors with queue-signature deduplication.
  - Scoped `PlaybackService` monitor ticks and `NowPlayingScreen` progress polling to active playback.
  - Memoized media item queues, filtered track/album/artist lists, `O(1)` playlist track lookups, and `QueueScreen` event filtering.

### Core App Features
- Offline local music scanner and Media3 / ExoPlayer background playback service with lock-screen and Bluetooth media controls.
- Playlists, Albums & Artists explorer, Play Queue, 5+ band Equalizer with presets, Bass Boost, Virtualizer, Audio Visualizer, Crossfade settings, Sleep Timer, and AMOLED Dark / Light themes.

[1.0.0]: https://github.com/sohaillanwar/Motorola-Music/releases/tag/v1.0.0
