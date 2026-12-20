# Phase 1 checklist (`v0.1.0-mvp`)

## Isolation, licensing & safety
- [x] Brand-new standalone repo `pulse-audio`, package `com.pulseaudio.app`.
- [x] No references to unrelated projects (`MemoryFlow`, `german-vocab-master`, `Dahabouk`).
- [x] 100% original code under MIT (`LICENSE`); nothing copied/translated/vendored from
      AGPL projects.
- [x] Zero Google Drive OAuth, zero ads, zero mandatory login/accounts, zero analytics/telemetry.
- [x] `CloudSyncRepository` and `AudioSafetyController` interfaces defined for future phases.
- [x] No `INTERNET` permission in the manifest.

## Tech stack & architecture
- [x] Kotlin + Jetpack Compose + Material 3, dark-first Spotify-inspired theme.
- [x] Dynamic accent colors from album art (toggleable).
- [x] Media3 ExoPlayer inside a `MediaSessionService`.
- [x] Room with explicit schema versioning; schema v1 exported to `app/schemas/`;
      no `fallbackToDestructiveMigration`; `PulseMigrations.ALL` ready for future migrations.
- [x] Coroutines, StateFlow, ViewModels.
- [x] Layer separation: `ui/`, `domain/`, `data/`, `audio/`, `core/`.

## Private storage
- [x] SAF multi-file picker and folder-tree picker.
- [x] Copy audio (`MP3`, `M4A`, `OGG`, `FLAC`, `WAV`) into `filesDir/music/`.
- [x] Extract embedded artwork into `filesDir/artwork/` (downsampled).
- [x] Nothing written to MediaStore or shared `Music/`; hidden from scanners/file browsers.
- [x] `MediaMetadataRetriever` extraction of title, artist, album, duration, artwork.
- [x] Fallback to clean filename as title, localized "Unknown Artist", "Added Recently" smart
      bucket; malformed files never crash import.
- [x] Clean delete of private audio, artwork, and DB row.
- [x] Duplicate fingerprint (normalized title + artist + duration + file size) with skip/keep.
- [x] Storage usage reporting in Settings.

## UI & localization
- [x] Spotify-inspired dark UI: Home, Library, Search, Player, Settings, Playlist detail,
      smart/group collections.
- [x] Mini-player on all screens, full-screen player with queue, sleep timer, sound profiles.
- [x] Full string parity across English (`en`), Arabic (`ar`, full RTL), German (`de`).
- [x] In-app language switcher (System / English / العربية / Deutsch).

## Verification
- [x] `:app:assembleDebug` — BUILD SUCCESSFUL (`app/build/outputs/apk/debug/app-debug.apk`).
- [x] `:app:testDebugUnitTest` — 23 tests, 0 failures.
- [x] `:app:lintDebug` — 0 errors (72 warnings, mostly dependency-update notices).
- [x] `:app:assembleRelease` — BUILD SUCCESSFUL with R8 minification and release lint vital
      (`app/build/outputs/apk/release/app-release-unsigned.apk`, ~4.2 MB).
- [ ] Manual on-device UI/audio test — not possible in this environment (no emulator/device);
      see "Known verification gaps" below.

## Known verification gaps
- No emulator or physical device was available: UI rendering, RTL layout in Arabic, SAF picker
  flows, notification controls, and `DynamicsProcessing` audio output were not exercised at
  runtime.
- Release APK is unsigned; configure a signing config before distribution.
