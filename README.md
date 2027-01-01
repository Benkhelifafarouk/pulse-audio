# Pulse Audio

**Version:** `0.4.0` · **License:** MIT · **Package:** `com.pulseaudio.app`

Pulse Audio is a standalone, offline-first Android music player: a private, ad-free, account-free
home for the audio files you already own. It imports music into the app's private storage, keeps
it invisible to media scanners, Google Files, and gallery apps, and adds direct device audio
controls, folder grouping, and a home-screen playback widget.

> **No internet permission.** The app does not request `INTERNET`, contains no ads, no analytics,
> no telemetry, no account system, and no Google Drive integration. Everything works on-device.

---

## Feature set

### Private, isolated storage
- Import one or many files through the system **Storage Access Framework** picker
  (`MP3`, `M4A`, `OGG`, `FLAC`, `WAV`), or import an entire folder tree.
- **Subfolder grouping:** importing a folder tree records each file's relative subfolder
  (`folderPath`, Room migration 1→2). Tracks are grouped in the **Folders** tab, and a subfolder
  name becomes the album fallback when a file has no album tag.
- Every file is **copied** into `context.filesDir/music/` with a generated UUID filename; embedded
  artwork is extracted, downsampled (max 640 px, JPEG 88), and stored in
  `context.filesDir/artwork/`.
- Nothing is written to `MediaStore`, the shared `Music/` folder, or any public directory, so
  imported music never appears in media scanners or file browsers.
- Metadata (title, artist, album, duration, artwork) is read with `MediaMetadataRetriever`.
  Unreadable tags fall back to a cleaned-up filename, the localized "Unknown Artist" label, and a
  "Added Recently" smart bucket — malformed files never crash the import.
- **Duplicate detection** uses a SHA-256 fingerprint over normalized title + artist + duration +
  file size. When duplicates are found you choose per batch: **Skip** or **Keep anyway**.
- **Delete** removes both the database row and the private files (audio + artwork).

### Playback
- **Media3 ExoPlayer** running inside a `MediaSessionService`, with a media notification, lock
  screen / Bluetooth / headset controls, audio-focus handling, and "becoming noisy" auto-pause.
- Full-screen player with artwork-derived gradient background, seek bar, shuffle, repeat
  (off / one / all), queue management, and a **sleep timer** (5–60 minutes or end of current
  track; end-of-track fires on real track transitions, not on queue edits).
- **Mini-player** docked above the bottom navigation on every screen.
- **Audio Safety drawer:** the player keeps a compact **Audio Safety** chip and a bottom
  action-bar button that open the **Sound & safety** sheet on demand — device volume controls
  wired to `AudioManager` (`STREAM_MUSIC`), backend badge, five presets — **Day** (`0 dB`),
  **Headphone Comfort** (`-6 dB`), **Voice** (`-6 dB`, mid boost), **Night** (`-12 dB`), and
  **Stealth** (`-18 dB`) — plus estimated software ceiling/bass trim readouts, a one-tap
  **Night** quick toggle, and the honest limitation note. The mini-player has a quick volume
  button that opens the same controls in a sheet.
- **Visible sleep timer:** when armed, the player header shows a live countdown banner (or
  "Ends with track") with cancel; tapping it opens quick presets (5–60 min or end of track).
- **Home-screen widget** (4×3, resizable): artwork, title, artist, a single **Play/Pause**
  toggle, **Previous**, **Next**, and **Repeat** cycling, plus a quick **Night/Stealth** badge,
  a **sleep-timer** chip (tap to arm 15 minutes, tap again to cancel) and a **quick-trim**
  chip (cycles the current track `off → -6 dB → -12 dB`). Wired to the Media3 session; RTL
  aware for Arabic; chips use 34dp minimum height and generous padding; `previewLayout` and
  resize bounds give Android 12+ launchers a live picker preview (vendor launchers that ignore
  it fall back to a generated preview).
- **Audio safety** (`AudioSafetyController`) with a real fallback chain on every device:
  - **DynamicsProcessing** (API 28+) when the device provides it: input gain, 6-band pre-EQ,
    4-band multiband compressor, and limiter, driven by the selected preset.
  - **Fallback DSP** when it is missing or rejected: explicit session gain attenuation
    (`ExoPlayer.volume`), device `Equalizer` bands mapped from the preset's tonal intent
    (bass trim for Night/Stealth, softened highs for Headphone Comfort, mid boost for Voice),
    and `LoudnessEnhancer` where supported — all scoped to Pulse Audio's own playback session.
  - A status badge states which backend is running (`DynamicsProcessing active` /
    `Fallback DSP running`) and notes that software cannot guarantee sound won't leak from
    headphones or prevent noise fines.
- **Per-track gain trim** (`0 … -24 dB`, Room migration 2→3) multiplied with the session gain.
- Play counts and last-played timestamps are recorded once per actual track start.

### Library & discovery
- **Home:** time-of-day greeting, smart mix cards, playlist shelf, recently added preview, and
  an inviting empty state with import actions.
- **Library:** Songs / Albums / Artists / Folders / Playlists tabs, inline search filter, and
  import menu.
- **Smart playlists:** Recently Added, Favorites, Most Played, Recently Played, and Needs
  Attention (tracks with missing metadata or no artwork).
- **Playlists:** create, rename, delete, add/remove tracks from any track menu.
- **Search:** instant search across titles, artists, and albums.
- **Favorites:** one-tap heart from any track row or the player.

### Design & localization
- Jetpack Compose + Material 3 with **four selectable themes** — **Dark Emerald** (default),
  **Midnight Neon** (glass/neon glow), **Warm Amber**, and **Slate Minimal** — switchable live
  from Settings → Appearance or the player's palette button, plus **dynamic accent colors**
  extracted from the current track's artwork (can be disabled in Settings). All palettes are
  original code.
- Full string parity in **English**, **Arabic** (complete RTL layout), and **German**.
  Language can be switched in-app (System / English / العربية / Deutsch) and applies immediately.

---

## Tech stack

| Area | Choice |
| --- | --- |
| Language | Kotlin 2.0.21 |
| UI | Jetpack Compose (BOM 2024.09.03), Material 3, Navigation Compose |
| Playback | AndroidX Media3 1.4.1 (ExoPlayer + `MediaSessionService`) |
| Persistence | Room 2.6.1 (schema exported to `app/schemas/`), DataStore Preferences |
| Images | Coil 2.7.0, AndroidX Palette |
| Async | Coroutines 1.9.0, StateFlow, ViewModel |
| Build | AGP 8.5.2, Gradle 8.7, JDK 17, KSP |
| SDK | `compileSdk` / `targetSdk` 34, `minSdk` 26 |

## Architecture at a glance

```
app/src/main/java/com/pulseaudio/app/
├── core/        constants, text utilities, localization
├── domain/      pure models + repository / safety / sync interfaces
├── data/        Room database, SAF import pipeline, metadata, private storage, settings
├── audio/       PlaybackService, PlaybackConnection, SleepTimer, AudioSafetyController
└── ui/          theme, components, navigation, screens, ViewModels
```

- **Manual dependency injection** via `AppContainer` on `PulseApplication` (no DI framework).
- **Room schema is versioned and exported**; `PulseDatabase` never calls
  `fallbackToDestructiveMigration()`. Future versions must add explicit migrations to
  `PulseMigrations.ALL`.
- **Extension points already in place** for later phases:
  - `CloudSyncRepository` — Phase 1 ships `NoOpCloudSyncRepository` (status `DISABLED`).
  - `AudioSafetyController` — `Media3AudioSafetyController` (DynamicsProcessing + Fallback DSP).

See [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) for module details and data flow, and
[`docs/ROADMAP.md`](docs/ROADMAP.md) for planned `v0.2.0`+ work.

## Privacy by design

- `AndroidManifest.xml` requests only: `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`,
  `POST_NOTIFICATIONS`, `WAKE_LOCK`. No `INTERNET`, no storage permissions.
- `allowBackup="false"`, `dataExtractionRules` excludes all data from cloud backup and device
  transfer, `usesCleartextTraffic="false"`.
- All imported media lives in the app's private internal storage and is removed with the app.

## Building

### Requirements
- JDK 17
- Android SDK Platform 34 and Build-Tools 34.0.0
- Gradle wrapper included (`./gradlew`)

Create `local.properties` with your SDK path if it is not set via `ANDROID_HOME`:

```properties
sdk.dir=/path/to/Android/Sdk
```

### Commands

```bash
# Debug APK
./gradlew :app:assembleDebug
# -> app/build/outputs/apk/debug/app-debug.apk

# Unit tests (51 tests)
./gradlew :app:testDebugUnitTest

# Android Lint (0 errors; warnings are mostly dependency-update notices)
./gradlew :app:lintDebug

# Release APK (unsigned; R8 minification enabled)
./gradlew :app:assembleRelease
```

Install the debug build on a connected device:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

> **Widget picker fallback note:** `previewLayout` is honoured by Android 12+ and most modern
> launchers. Some vendor launchers ignore it and render their own generated preview (or require
> a raster `previewImage`); the widget still installs and works normally there — only the
> picker thumbnail is plainer.
>
> Release builds are minified and unsigned by default; configure your own signing config before
> distributing.

## Project layout

```
pulse-audio/
├── app/
│   ├── schemas/                 exported Room schemas (v1, v2, v3)
│   └── src/
│       ├── main/java/...        app source (core/domain/data/audio/ui/widget)
│       ├── main/res/            values, values-ar, values-de, drawable, layout, xml
│       └── test/java/...        51 JVM unit tests
├── docs/                        architecture, roadmap, checklist
├── gradle/libs.versions.toml    version catalog
├── LICENSE                      MIT
└── README.md
```

## License

MIT — see [LICENSE](LICENSE). This project is 100% original code. It does not copy, translate,
or vendor source from any AGPL-licensed project; any third-party UX inspiration is conceptual
only.
