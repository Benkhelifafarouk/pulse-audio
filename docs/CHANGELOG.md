# Changelog

## 0.3.0 — Real audio-safety fallback, redesigned widget & navigation-bar spacing

### Fixed
- **Dead sound profiles / modes on devices without `DynamicsProcessing`.** Safety is no longer a
  no-op switch: every profile is now honoured on every device.
  - **Fallback DSP chain**, scoped to Pulse Audio's own playback audio session:
    1. explicit session gain attenuation applied to `ExoPlayer.volume` (always active when
       safety is on, on every backend),
    2. device `Equalizer` bands mapped from the profile's tonal intent (bass trim on Night /
       Stealth, softened highs on Headphone Comfort, mid boost on Voice), clamped to the
       device's own range,
    3. `LoudnessEnhancer` where the device accepts it.
  - **Status badge** now tells the truth: `DynamicsProcessing active`, `Fallback DSP running`
    (with the session gain and which fallback effects attached), `Protection off`, or
    `Starts with playback` — in the Device Audio bar, the Sound sheet, and Settings.
  - Honest copy: software cannot guarantee that sound will not leak from headphones or prevent
    noise fines.
- **Text clipping** of `Headphone Comfort` / `DynamicsProcessing` labels in the sound sheet
  (two-line titles and wrapping status badge).
- **Mini-player / bottom navigation bar overlap.** The navigation-bar inset is now applied once
  by the shared bottom-bar container, and every bottom sheet (Device Audio, Sound, Queue, Sleep
  timer, track menu, playlist picker) pads for the system navigation bar, so playback controls
  never sit under the 3-button or gesture bar.

### Added
- **Voice** profile restored as a real preset (mid boost, softened sibilance) that works on both
  backends; legacy `flat` / `warm` / `bass` keys still map to the closest preset.
- **Per-track gain trim** (`tracks.gainDb`, Room migration `2 → 3`, no destructive migration):
  optional `0 … -24 dB` attenuation multiplied with the session gain by the playback service.
- **Quick Night toggle** pill in the Device Audio bar (one tap Day ⇄ Night safety).
- **Redesigned home-screen widget** (4×3, resizable): artwork, title, artist, a single
  Play/Pause toggle, Previous, Next, Repeat cycling, plus a quick **Night/Stealth** badge, a
  **sleep-timer** chip (tap to arm 15 minutes, tap again to cancel; shows remaining minutes or
  "End of track") and a **quick-trim** chip (cycles the current track `off → -6 dB → -12 dB`).
  The duplicate Play/Pause buttons and the Heart/Like button are gone. Wired to the Media3
  session (`MediaSessionService`), the audio-safety controller and the library; fully RTL-aware
  for Arabic, with English and German strings.
- Unit tests for the fallback mapping (session gain, band mapping, clamping), the new profile,
  and the widget snapshot mapping (51 total).

### Changed
- `AudioSafetyState` reports its `backend` (`NONE` / `DYNAMICS` / `FALLBACK`) and which
  fallback effects attached instead of a single `supported` flag; switches are always usable.
- `LICENSE` restored to the **MIT** license text.
- Version bumped to `0.3.0` (`versionCode 3`).

### Preserved
- In-app language picker (`en`, `ar` with RTL, `de`), private storage, duplicate handling,
  sleep timer, smart playlists, folders, device volume bar, and the MIT license.

## 0.2.0 — Device Audio Control, folders & widget

### Added
- **In-player Device Audio bar** on the full-screen player:
  - Direct **Device Volume** slider with Mute / `-` / `+` wired to `AudioManager`
    (`STREAM_MUSIC`), synced live with hardware volume buttons.
  - Safety toggle paired with the existing `DynamicsProcessing` chain and four presets:
    **Day** (`0 dB`), **Headphone Comfort** (`-6 dB`), **Night** (`-12 dB`), **Stealth**
    (`-18 dB`), showing estimated **software ceiling** and **bass trim**.
  - Concise note: Android controls only this device's media output (`STREAM_MUSIC`) and
    `DynamicsProcessing`; it cannot block other apps' OS-level overrides, sound leakage, or
    guarantee avoiding noise fines.
- **Mini-player quick volume button** opening the same Device Audio controls in a sheet.
- **Subfolder grouping on import:** SAF folder-tree imports store each file's relative
  `folderPath`; new **Folders** tab in Library; subfolder name becomes the album fallback when a
  file has no album tag. Room migration `1 → 2` added (no destructive migration).
- **Home-screen AppWidget** with Play, Pause, classic Play/Pause toggle, Previous, Next, and
  Repeat (off → all → one), showing the current track title and artist.
- New strings in English, Arabic (RTL), and German.
- Unit tests for device volume state, dB formatting, and the new safety presets (32 total).

### Changed
- Safety presets are now Day / Night / Stealth / Headphone Comfort (previously Balanced / Night /
  Voice / Warm / Deep bass). Legacy saved keys (`flat`, `voice`, `warm`, `bass`) map to the
  closest new preset on load.
- Version bumped to `0.2.0` (`versionCode 2`).

### Preserved
- In-app language picker (`en`, `ar` with RTL, `de`), private storage, duplicate handling,
  sleep timer, smart playlists, audio safety, and MIT license remain unchanged in behavior.

## 0.1.0-mvp — Phase 1
- Initial offline-first release: private SAF import, private storage, Media3 playback service,
  Home / Library / Search / Playlists / Settings, dynamic artwork accents, EN/AR/DE localization,
  Room schema v1, 23 unit tests.
