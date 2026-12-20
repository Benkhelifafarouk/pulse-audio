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
  `HEADPHONE_COMFORT`, each with `softwareCeilingDb` and `bassTrimDb` estimated trims) and
  `AudioSafetyState`.
- Playback: `PlayerState`, `RepeatMode` (mirrors Media3 constants), `SleepTimerMode`,
  `SleepTimerState`.

### `data/`
- **Room** (`data/local/`):
  - `tracks` — unique `fileName`, indexed `fingerprint` and `dateAdded`; stores metadata,
    private file references, `folderPath` (relative SAF subfolder), favorite flag, `playCount`,
    `lastPlayedAt`, `missingMetadata`.
  - `playlists`, `playlist_tracks` — composite PK, `ON DELETE CASCADE` foreign keys, indices.
  - `PulseDatabase` version 2, `exportSchema = true` → `app/schemas/.../1.json` and `2.json`.
  - `PulseMigrations.ALL` contains `MIGRATION_1_2` (`ALTER TABLE tracks ADD COLUMN folderPath TEXT`);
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
  `DefaultAudioSink`), then attaches `AudioSafetyController` to the same id. Records a play once
  per queue item when playback starts; stops itself on task removal if not actively playing.
- `PlaybackConnection` — UI-side singleton owning the `MediaController` (`SessionToken`),
  exposing `StateFlow<PlayerState>` and a `SharedFlow` of playback errors. Handles connect /
  release with the service lifecycle and polls position while playing.
- `SleepTimerController` — `DURATION` and `END_OF_TRACK` modes; end-of-track triggers only on
  genuine transitions (`AUTO`, `REPEAT`, `SEEK`), ignoring `PLAYLIST_CHANGED`.
- `Media3AudioSafetyController` — `DynamicsProcessing` (API 28+) with pre-EQ, 4-band
  multi-band compressor, limiter, and input gain; reads/writes the selected profile through
  `SettingsRepository`; `supported = false` fallback on API 26–27 or any failure. Presets:
  Day (0 dB ceiling), Headphone Comfort (-6 dB), Night (-12 dB), Stealth (-18 dB).
- `DeviceVolumeController` (`audio/volume/`) — direct `AudioManager` bridge for `STREAM_MUSIC`
  (`setVolumeIndex`, `stepUp`, `stepDown`, `toggleMute`, `refresh`). A system broadcast receiver
  (`VOLUME_CHANGED_ACTION`, `STREAM_MUTE_CHANGED_ACTION`) plus a `Settings.System` content
  observer keep its `StateFlow<DeviceVolumeState>` in sync with hardware volume buttons. It only
  affects this device's media stream; it cannot block other apps or prevent sound leakage.

### `widget/`
- `PulseWidgetProvider` — home-screen `AppWidgetProvider` rendering track title/artist and six
  controls: Play, Pause, Play/Pause toggle, Previous, Next, Repeat (off → all → one). State is
  pushed from the `AppContainer` observer via `updateAll(snapshot)`; `WidgetSnapshot` excludes
  position so the playback ticker does not redraw the widget.
- `WidgetActionReceiver` — forwards widget taps to `PlaybackConnection`. Transport calls are
  queued there until the `MediaController` connects, so a tap on a cold process is not lost.

### `ui/`
- `PulseApp` — root composable: `NavHost`, global snackbar, notification-permission request,
  playback-error handling, global track menu / playlist picker / dialogs, and the bottom bar
  containing the mini-player.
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
