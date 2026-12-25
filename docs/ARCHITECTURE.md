# Architecture

Pulse Audio is a single-module Android app (`:app`) with a strict layer separation so later
phases can be added by swapping implementations instead of rewriting features.

## Layers

```
ui/          Compose screens, components, theme, ViewModels  ──┐
audio/       PlaybackService, PlaybackConnection, safety, timer ─┤ depends on domain
data/        Room, SAF import, storage, metadata, settings       ─┤ implements domain
domain/      Pure models + repository & controller interfaces   ──┘ no Android UI deps
core/        Constants, text utils, localization
```

### `core/`
- `AppConstants` — folder names, DB name, notification IDs, artwork limits, supported extensions.
- `TextUtils` — filename → clean title (strips leading track numbers and separators), extension
  parsing, normalization for fingerprinting, duration/bytes formatting.
- `localization/AppLanguage` — `SYSTEM / ENGLISH / ARABIC / GERMAN`, persisted in
  `SharedPreferences("pulse_language")` and applied in `PulseApplication.onCreate` through
  `AppCompatDelegate.setApplicationLocales(...)` before any Activity is created.

### `domain/`
Framework-free contracts and models:
- Models: `Track`, `Playlist`, `PlaylistSummary`, `SmartPlaylist` (+ `SmartPlaylistResolver`).
- Repositories: `MusicRepository` (import, delete, favorites, play recording),
  `PlaylistRepository`, `SettingsRepository` (`AppSettings`), `CloudSyncRepository`
  (`CloudSyncStatus`, `CloudSyncState`, `CloudSyncResult`).
- Audio: `AudioSafetyController` + `AudioProfile` (`NIGHT` default, `DAY`, `STEALTH`,
  `HEADPHONE_COMFORT`, `VOICE`, each with `softwareCeilingDb` and `bassTrimDb` estimated trims,
  a computed `fallbackSessionGainDb` / `fallbackVolume` and a 3-band `fallbackEqGainsDb`),
  `AudioSafetyBackend` (`NONE` / `DYNAMICS` / `FALLBACK`), `AudioSafetyState` (reports the
  attached backend, which fallback effects are ready, and the explicit `sessionGainDb`), and
  `FallbackDspMapping` (pure session-gain / band-mapping / clamping helpers).
- Playback: `PlayerState`, `RepeatMode` (mirrors Media3 constants), `SleepTimerMode`,
  `SleepTimerState`.

### `data/`
- **Room** (`data/local/`):
  - `tracks` — unique `fileName`, indexed `fingerprint` and `dateAdded`; stores metadata,
    private file references, `folderPath` (relative SAF subfolder), favorite flag, `playCount`,
    `lastPlayedAt`, `missingMetadata`, `gainDb` (optional per-track trim, 0 … -24 dB).
  - `playlists`, `playlist_tracks` — composite PK, `ON DELETE CASCADE` foreign keys, indices.
  - `PulseDatabase` version 3, `exportSchema = true` → `app/schemas/.../1.json`, `2.json`, `3.json`.
  - `PulseMigrations.ALL` contains `MIGRATION_1_2` (`ALTER TABLE tracks ADD COLUMN folderPath TEXT`)
    and `MIGRATION_2_3` (`ALTER TABLE tracks ADD COLUMN gainDb REAL NOT NULL DEFAULT 0.0`);
    `fallbackToDestructiveMigration()` is deliberately **not** used. Every schema change requires
    a `Migration` added there.
- **Private storage** (`PrivateStorageManager`): resolves paths safely (path-traversal guard),
  generates UUID file names, exposes `Uri.fromFile` for playback and artwork, reports total usage.
- **Metadata** (`MediaMetadataExtractor`): `MediaMetadataRetriever` with `runCatching`-style
  guarding; returns `extractionFailed` so callers can fall back gracefully.
- **Fingerprint** (`TrackFingerprint`): SHA-256 of
  `normalizedTitle|normalizedArtist|durationMs|fileSizeBytes`.
- **Import pipeline** (`OfflineMusicRepository`):
  1. Resolve display name and size via `ContentResolver` (`OpenableColumns` /
     `openAssetFileDescriptor`).
  2. Determine extension from name or MIME; ignore unsupported files.
  3. Extract metadata (or derive fallback title from filename).
  4. Compute fingerprint and check `DuplicatePolicy` (`ASK` reports candidates, `SKIP` drops,
     `KEEP` imports anyway).
  5. Copy to `filesDir/music/<uuid>.<ext>.part` then rename; re-check fingerprint if the actual
     size differed from the hint.
  6. Decode and downsample embedded artwork to `filesDir/artwork/<uuid>.jpg` (max 640 px, JPEG 88).
  7. Insert `TrackEntity` and return an `ImportReport`.
  `importTree` walks a SAF tree with `DocumentFile` (capped at 5000 documents), tracks each
  directory's relative path and stores it as `folderPath`; a subfolder name is used as the
  album fallback when the file has no album tag. It feeds the same pipeline.
- **Settings** (`DataStoreSettingsRepository`): `audioProfile`, `audioSafetyEnabled`,
  `dynamicAccentEnabled`.
- **Sync** (`NoOpCloudSyncRepository`): `isAvailable() = false`, status `DISABLED`,
  `syncNow()` returns `CloudSyncResult.Disabled`. No network code exists in Phase 1.

### `audio/`
- `PlaybackService : MediaSessionService` — owns `ExoPlayer` and `MediaSession`. Creates a custom
  audio session id (`AudioManager.generateAudioSessionId()`), passes it to
  `SessionRenderersFactory` (a `DefaultRenderersFactory` subclass that sets the session id on
  `DefaultAudioSink`), then attaches `AudioSafetyController` to the same id. Applies the
  effective volume `ExoPlayer.volume = safety.sessionVolume × track.gainVolume` from a combined
  observer over the safety state and the library. Records a play once per queue item when
  playback starts; stops itself on task removal if not actively playing.
- `PlaybackConnection` — UI-side singleton owning the `MediaController` (`SessionToken`),
  exposing `StateFlow<PlayerState>` and a `SharedFlow` of playback errors. Handles connect /
  release with the service lifecycle and polls position while playing.
- `SleepTimerController` — `DURATION` and `END_OF_TRACK` modes; end-of-track triggers only on
  genuine transitions (`AUTO`, `REPEAT`, `SEEK`), ignoring `PLAYLIST_CHANGED`.
- `Media3AudioSafetyController` — real fallback chain scoped to the playback session.
  Preferred backend: `DynamicsProcessing` (API 28+) with input gain, 6-band pre-EQ, 4-band
  multi-band compressor, limiter. When it is unavailable or rejected, **Fallback DSP** attaches:
  explicit session gain (always computed and applied to `ExoPlayer.volume`), `Equalizer` bands
  mapped by `FallbackDspMapping.bandLevelMb` (clamped to the device's millibel range), and
  `LoudnessEnhancer` where accepted. Reads/writes the selected profile through
  `SettingsRepository`. Presets: Day (0 dB ceiling), Headphone Comfort (-6 dB), Voice (-6 dB),
  Night (-12 dB), Stealth (-18 dB).
- `DeviceVolumeController` (`audio/volume/`) — direct `AudioManager` bridge for `STREAM_MUSIC`
  (`setVolumeIndex`, `stepUp`, `stepDown`, `toggleMute`, `refresh`). A system broadcast receiver
  (`VOLUME_CHANGED_ACTION`, `STREAM_MUTE_CHANGED_ACTION`) plus a `Settings.System` content
  observer keep its `StateFlow<DeviceVolumeState>` in sync with hardware volume buttons. It only
  affects this device's media stream; it cannot block other apps or prevent sound leakage.

### `widget/`
- `PulseWidgetProvider` — home-screen `AppWidgetProvider` (4×3) rendering artwork (decoded
  from the private artwork file, downsampled to 256 px), title, artist, a single Play/Pause
  toggle, Previous, Next, Repeat (off → all → one), a quick Night/Stealth badge, a sleep-timer
  chip and a quick-trim chip. State is pushed from the `AppContainer` observer (playback +
  library + safety + sleep timer) via `updateAll(snapshot)`. `WidgetSnapshot` /
  `WidgetSnapshotFactory` exclude playback position and reduce the timer to whole minutes so
  the tickers do not redraw the widget. The layout is RTL-aware (start/end attributes only).
- `WidgetActionReceiver` — forwards transport taps to `PlaybackConnection` (queued there until
  the `MediaController` connects, so a tap on a cold process is not lost); the Night badge calls
  `PlaybackConnection.toggleQuickNightSafety()`, the timer chip arms 15 minutes or cancels, and
  the trim chip cycles `0 → -6 → -12 → 0 dB` through `MusicRepository.setTrackGain`.

### `ui/`
- `PulseApp` — root composable: `NavHost`, global snackbar, notification-permission request,
  playback-error handling, global track menu / playlist picker / dialogs, and the bottom bar
  containing the mini-player. The bottom bar applies `navigationBarsPadding()` once on its
  container; every bottom sheet pads for the navigation bar itself.
- Routes: `home`, `library?tab=`, `search`, `player`, `settings`, `playlist/{id}`,
  `smart/{bucketKey}`, `group/{groupType}/{groupName}`.
- Theme: dark-first Material 3 color scheme seeded with an accent derived from the current
  track's artwork (Palette), with deterministic fallback accents when artwork is missing or
  dynamic accent is disabled. `asReadableAccent()` / `contentColorFor()` keep contrast readable.
- Composition locals: `LocalSnackbar`, `LocalTrackActions`, `LocalCreatePlaylist`,
  `LocalDynamicAccentEnabled`.
- ViewModels use `viewModelFactory { initializer { ... } }` with dependencies from `AppContainer`.

## Dependency injection

Manual construction in `AppContainer` (created once by `PulseApplication`). Future phases swap
implementations there:

| Interface | Phase 1 | Future |
| --- | --- | --- |
| `CloudSyncRepository` | `NoOpCloudSyncRepository` | Drive-backed implementation (v0.2.0) |
| `AudioSafetyController` | `Media3AudioSafetyController` | Alternative effect backends if needed |

## Data flow (playback)

```
UI (TrackRow / PlayerScreen)
  └─ PlaybackConnection.setQueue(tracks, startIndex) ── MediaController ──▶ PlaybackService
                                                                              └─ ExoPlayer
  ◀── StateFlow<PlayerState> (track, isPlaying, position, repeat, shuffle, queue)
```

## Privacy / security decisions

- Manifest requests no `INTERNET` and no storage permissions; SAF grants are transient and
  never persisted.
- `allowBackup="false"`, `dataExtractionRules` excludes every domain, `usesCleartextTraffic="false"`.
- All user media lives under `filesDir/music` and `filesDir/artwork`; deletion is explicit.
- Room migrations are manual only — user libraries are never wiped by a schema bump.
